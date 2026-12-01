import hmac
from django.conf import settings
from django.db import DatabaseError
from identidad.respuestas import api, leer_json, json_ok, json_error
from identidad.sesion import requiere_permiso
from . import acoso, motor, servicio, interacciones, instrucciones


@api({'GET', 'PUT'})
@requiere_permiso('moderacion.ver')
def reglas(request):
    if request.method == 'GET':
        try: numero = int(request.GET.get('numero', '1'))
        except ValueError: return json_error('Selecciona un borrador válido.', 400)
        return json_ok(servicio.consultar(numero))
    if not request.administrador.puede('moderacion.gestionar'): return json_error('Tu rol solo puede consultar las reglas.', 403)
    return json_ok(servicio.guardar(leer_json(request), request.administrador))


@api({'POST'})
@requiere_permiso('moderacion.ver')
def evaluar(request):
    data = leer_json(request)
    r = servicio.borrador(data.get('numero', 1)); servicio.comprobar_revision(r, data)
    return json_ok(motor.evaluar(data.get('texto'), servicio.decode(r['configuracion'])))


@api({'POST'})
@requiere_permiso('moderacion.gestionar')
def probar(request):
    return json_ok(servicio.probar(leer_json(request)))


@api({'POST'})
@requiere_permiso('moderacion.gestionar')
def publicar(request):
    return json_ok(servicio.publicar(leer_json(request), request.administrador))


@api({'POST'}, exigir_origen=False)
def interna(request):
    expected = settings.RUPI_MONITOR_TOKEN
    received = request.headers.get('X-Rupi-Monitor-Token', '')
    if not expected or not hmac.compare_digest(expected.encode(), received.encode()): return json_error('No autorizado.', 401)
    try: return json_ok(interacciones.registrar(leer_json(request, max_bytes=150_000)))
    except DatabaseError: return json_error('La evaluación no está disponible. No mostrar la respuesta.', 503)


@api({'POST'})
@requiere_permiso('moderacion.ver')
def probar_instrucciones(request):
    decision = instrucciones.evaluar(leer_json(request, max_bytes=300_000).get('texto'))
    return privado(decision)


@api({'POST'}, exigir_origen=False)
def validar_instrucciones(request):
    expected = settings.RUPI_MONITOR_TOKEN
    received = request.headers.get('X-Rupi-Monitor-Token', '')
    if not expected or not hmac.compare_digest(expected.encode(), received.encode()): return json_error('No autorizado.', 401)
    decision = instrucciones.evaluar(leer_json(request, max_bytes=300_000).get('texto'))
    return privado(decision)


@api({'GET'})
@requiere_permiso('interacciones.ver')
def historial(request):
    return privado(interacciones.listar(request.GET, request.administrador))


@api({'GET', 'POST'})
@requiere_permiso('interacciones.ver')
def interaccion(request, identifier):
    if request.method == 'POST':
        if not request.administrador.puede('interacciones.revisar'): return json_error('No tienes permiso de revisión.',403)
        return privado(interacciones.revisar(str(identifier), request.administrador))
    return privado(interacciones.detalle(str(identifier), request.administrador))


def privado(datos):
    response = json_ok(datos)
    response['Cache-Control'] = 'private, no-store'
    return response


@api({'GET', 'POST'})
@requiere_permiso('moderacion.ver')
def acoso_terminos(request):
    if request.method == 'GET':
        return privado({'terminos': acoso.listar_terminos()})
    if not request.administrador.puede('moderacion.gestionar'):
        return json_error('Tu rol solo puede consultar la lista negra.', 403)
    return privado({'terminos': acoso.agregar_termino(leer_json(request), request.administrador)})


@api({'DELETE'})
@requiere_permiso('moderacion.gestionar')
def acoso_termino_detalle(request, identifier):
    return privado({'terminos': acoso.eliminar_termino(str(identifier), request.administrador)})


@api({'POST'})
@requiere_permiso('moderacion.ver')
def acoso_verificar(request):
    data = leer_json(request, max_bytes=16_000)
    return privado(acoso.verificar_mensaje(data, usuario_id=data.get('usuarioId')))


@api({'POST'}, exigir_origen=False)
def acoso_verificar_interno(request):
    expected = settings.RUPI_MONITOR_TOKEN
    received = request.headers.get('X-Rupi-Monitor-Token', '')
    if not expected or not hmac.compare_digest(expected.encode(), received.encode()):
        return json_error('No autorizado.', 401)
    data = leer_json(request, max_bytes=16_000)
    return privado(acoso.verificar_mensaje(data, usuario_id=data.get('usuarioId')))


@api({'GET'})
@requiere_permiso('moderacion.ver')
def acoso_alertas(request):
    return privado({'alertas': acoso.listar_alertas()})


@api({'POST'})
@requiere_permiso('moderacion.gestionar')
def acoso_atender(request, identifier):
    return privado({'alertas': acoso.atender_alerta(str(identifier), request.administrador)})
