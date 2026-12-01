from django.urls import path
from . import vistas

urlpatterns = [path('moderacion/interacciones', vistas.historial), path('moderacion/interacciones/<uuid:identifier>', vistas.interaccion), path('moderacion/reglas', vistas.reglas), path('moderacion/evaluar', vistas.evaluar),
    path('moderacion/probar', vistas.probar), path('moderacion/publicar', vistas.publicar),
    path('moderacion/validar-instrucciones', vistas.probar_instrucciones),
    path('moderacion/acoso/terminos', vistas.acoso_terminos),
    path('moderacion/acoso/terminos/<uuid:identifier>', vistas.acoso_termino_detalle),
    path('moderacion/acoso/verificar', vistas.acoso_verificar),
    path('moderacion/acoso/alertas', vistas.acoso_alertas),
    path('moderacion/acoso/alertas/<uuid:identifier>/atender', vistas.acoso_atender)]
