from rest_framework.routers import DefaultRouter
from .api_views import CategoriaViewSet, MaterialViewSet

router = DefaultRouter(trailing_slash=False)
router.register('curriculo/categorias-material', CategoriaViewSet)
router.register('curriculo/materiales', MaterialViewSet)
urlpatterns = router.urls
