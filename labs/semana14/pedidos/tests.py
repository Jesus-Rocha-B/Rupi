from unittest.mock import patch
from decimal import Decimal
from django.test import TestCase
from django.db.models.deletion import ProtectedError
from rest_framework.test import APIClient
from catalogo.models import Categoria,Producto
from .models import Cliente,Pedido,Pago,DetallePedido

class PedidoTests(TestCase):
    def setUp(self):
        self.api=APIClient(); self.c=Categoria.objects.create(nombre='Bebidas')
        self.p=Producto.objects.create(nombre='Café',precio='6.50',stock=5,categoria=self.c)
        self.cliente=Cliente.objects.create(nombre='Cliente de prueba')
    def compra(self,cantidad,**extra):
        return self.api.post('/api/pedidos/',{'cliente':self.cliente.pk,'lineas':[{'producto':self.p.pk,'cantidad':cantidad}],**extra},format='json')
    def test_precio_servidor_pago_e_idempotencia(self):
        r=self.compra(2,total='0.01'); self.assertEqual(r.status_code,201)
        self.assertEqual(Decimal(r.data['total']),Decimal('13.00'))
        self.p.refresh_from_db();self.assertEqual(self.p.stock,3)
        url=f'/api/pedidos/{r.data["id"]}/pago-simulado/'
        self.assertEqual(self.api.post(url).status_code,201)
        self.assertEqual(self.api.post(url).status_code,200)
        self.assertEqual(Pago.objects.count(),1)
    def test_stock_insuficiente_sin_cambios(self):
        self.assertEqual(self.compra(6).status_code,400)
        self.p.refresh_from_db();self.assertEqual(self.p.stock,5)
        self.assertEqual(Pedido.objects.count(),0)
    def test_rollback_si_falla_detalle(self):
        with patch('pedidos.api_views.DetallePedido.objects.create',side_effect=RuntimeError('fallo')):
            with self.assertRaises(RuntimeError):self.compra(1)
        self.p.refresh_from_db();self.assertEqual(self.p.stock,5)
        self.assertEqual(Pedido.objects.count(),0)
    def test_cantidad_invalida_y_precio(self):
        for cantidad in [0,-1,'abc']:self.assertEqual(self.compra(cantidad).status_code,400)
        self.assertEqual(self.api.post('/api/productos/',{'nombre':'Mal','precio':'0','stock':1,'categoria':self.c.pk},format='json').status_code,400)
    def test_protect(self):
        with self.assertRaises(ProtectedError):self.c.delete()
    def test_stock_compartido_entre_lineas(self):
        r=self.api.post('/api/pedidos/',{'cliente':self.cliente.pk,'lineas':[{'producto':self.p.pk,'cantidad':3}]*2},format='json')
        self.assertEqual(r.status_code,400)
        self.assertEqual(DetallePedido.objects.count(),0)
