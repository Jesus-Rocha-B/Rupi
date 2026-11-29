from django.urls import path,include
from rest_framework.routers import DefaultRouter
from catalogo.api_views import ProductoViewSet
from pedidos.api_views import crear_pedido, simular_pago
router=DefaultRouter()
router.register('productos',ProductoViewSet)
urlpatterns=[path('api/',include(router.urls)),path('api/pedidos/',crear_pedido),path('api/pedidos/<int:pk>/pago-simulado/',simular_pago)]
