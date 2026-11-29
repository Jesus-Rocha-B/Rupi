from django.db import transaction
from django.db.models.deletion import ProtectedError
from rest_framework import filters, permissions, viewsets
from rest_framework.exceptions import ValidationError
from core.autenticacion import SesionRupiAuthentication
from identidad.respuestas import origen_permitido
from .models import CategoriaMaterial, Material
from .serializers import CategoriaSerializer, MaterialSerializer

class PermisoMaterial(permissions.BasePermission):
    def has_permission(self, request, view):
        lectura = request.method in permissions.SAFE_METHODS
        permiso = 'curriculo.ver' if lectura else 'curriculo.gestionar'
        return bool(request.user and request.user.puede(permiso) and (lectura or origen_permitido(request)))

class ErroresLegibles:
    def handle_exception(self, exc):
        response = super().handle_exception(exc)
        if response.status_code == 400 and isinstance(response.data, dict) and 'detail' not in response.data:
            campos = dict(response.data)
            response.data = {'detail': 'Revisa los datos: ' + '; '.join(f'{k}: {v}' for k, v in campos.items()), 'campos': campos}
        return response

class CategoriaViewSet(ErroresLegibles, viewsets.ModelViewSet):
    authentication_classes = [SesionRupiAuthentication]
    permission_classes = [PermisoMaterial]
    queryset = CategoriaMaterial.objects.all()
    serializer_class = CategoriaSerializer
    pagination_class = None

    def perform_destroy(self, instance):
        try:
            instance.delete()
        except ProtectedError:
            raise ValidationError('La categoría tiene materiales y no se puede eliminar.')

class MaterialViewSet(ErroresLegibles, viewsets.ModelViewSet):
    authentication_classes = [SesionRupiAuthentication]
    permission_classes = [PermisoMaterial]
    queryset = Material.objects.select_related('categoria').prefetch_related('actividades').all()
    serializer_class = MaterialSerializer
    filter_backends = [filters.SearchFilter]
    search_fields = ['titulo','descripcion','categoria__nombre']
    pagination_class = None

    @transaction.atomic
    def perform_destroy(self, instance):
        material = Material.objects.select_for_update().get(pk=instance.pk)
        if material.estado != 'BORRADOR':
            raise ValidationError('Solo se pueden eliminar materiales en borrador.')
        material.delete()
