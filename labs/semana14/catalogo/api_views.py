from django.db.models.deletion import ProtectedError
from rest_framework import viewsets,filters
from rest_framework.exceptions import ValidationError
from .models import Producto
from .serializers import ProductoSerializer
class ProductoViewSet(viewsets.ModelViewSet):
    queryset=Producto.objects.select_related('categoria').order_by('id')
    serializer_class=ProductoSerializer
    filter_backends=[filters.SearchFilter]
    search_fields=['nombre','categoria__nombre']
    def perform_destroy(self, instance):
        try: instance.delete()
        except ProtectedError: raise ValidationError('El producto tiene pedidos y no se puede borrar.')
