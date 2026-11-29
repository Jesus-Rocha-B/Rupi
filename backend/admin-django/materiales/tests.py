from types import SimpleNamespace
from unittest.mock import patch
from django.db.models.deletion import ProtectedError
from django.test import TestCase
from rest_framework.test import APIClient
from .models import CategoriaMaterial, Material, ActividadMaterial

class MaterialTests(TestCase):
    def setUp(self):
        self.client = APIClient()
        self.actor = SimpleNamespace(puede=lambda permiso: True)
        self.client.force_authenticate(user=self.actor)
        self.client.credentials(HTTP_ORIGIN='http://localhost:5173')
        self.categoria = CategoriaMaterial.objects.create(nombre='Matemática')
        self.payload = {'categoria':str(self.categoria.id),'titulo':'Contamos semillas','descripcion':'Contar objetos del entorno cercano.', 'actividades':[{'orden':1,'consigna':'Cuenta diez semillas y agrúpalas de dos en dos.'}]}
        self.url = '/curriculo/materiales'

    def test_crud_busqueda_y_detalle(self):
        r = self.client.post(self.url, self.payload, format='json'); self.assertEqual(r.status_code,201)
        detail = self.url + '/' + r.data['id']
        self.assertEqual(self.client.get(detail).data['actividades'][0]['orden'],1)
        self.assertEqual(len(self.client.get(self.url, {'search':'semillas'}).data),1)
        self.assertEqual(len(self.client.get(self.url, {'search':'inexistente'}).data),0)
        self.assertEqual(self.client.patch(detail, {'titulo':'Contamos piedras'}, format='json').status_code,200)
        self.assertEqual(self.client.put(detail,self.payload,format='json').status_code,200)
        self.assertEqual(self.client.delete(detail).status_code,204)
        self.assertEqual(ActividadMaterial.objects.count(),0)
        self.assertEqual(self.client.get(detail).status_code,404)

    def test_validacion_y_protect(self):
        self.assertEqual(self.client.post(self.url,{**self.payload,'titulo':'x'},format='json').status_code,400)
        self.assertEqual(Material.objects.count(),0)
        self.client.post(self.url,self.payload,format='json')
        with self.assertRaises(ProtectedError): self.categoria.delete()

    def test_rechaza_detalle_duplicado_y_vacio(self):
        for rows in [[], self.payload['actividades']*2]:
            self.assertEqual(self.client.post(self.url,{**self.payload,'actividades':rows},format='json').status_code,400)
        self.assertEqual(Material.objects.count(),0)

    def test_rollback_cabecera_si_falla_detalle(self):
        from .serializers import MaterialSerializer
        s=MaterialSerializer(data=self.payload); self.assertTrue(s.is_valid())
        with patch('materiales.serializers.ActividadMaterial.objects.bulk_create',side_effect=RuntimeError('fallo de prueba')):
            with self.assertRaises(RuntimeError): s.save()
        self.assertEqual(Material.objects.count(),0)

    def test_publicado_no_modificable_ni_eliminable(self):
        r=self.client.post(self.url,{**self.payload,'estado':'PUBLICADO'},format='json')
        u=self.url+'/'+r.data['id']
        self.assertEqual(self.client.delete(u).status_code,400)
        self.assertEqual(self.client.patch(u,{'titulo':'Otro título'},format='json').status_code,400)

    def test_permisos_sesion_y_origen(self):
        self.client = APIClient()
        self.assertEqual(self.client.get(self.url).status_code,401)
        self.client.force_authenticate(user=SimpleNamespace(puede=lambda p:p=='curriculo.ver'))
        self.assertEqual(self.client.get(self.url).status_code,200)
        self.assertEqual(self.client.post(self.url,self.payload,format='json').status_code,403)
        self.client.force_authenticate(user=self.actor)
        self.client.credentials(HTTP_ORIGIN='https://otro.ejemplo')
        self.assertEqual(self.client.post(self.url,self.payload,format='json').status_code,403)
