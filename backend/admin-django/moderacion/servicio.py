import json
import uuid
from datetime import timezone
from django.db import connection, transaction
from identidad.respuestas import ErrorDePeticion
from operaciones import auditoria
from curriculo.metas import filas
from . import motor

ID = 'a0530000-0000-4000-8000-000000000001'


def decode(value):
    return json.loads(value) if isinstance(value, str) else value


def registro(lock=False):
    rows = filas('SELECT * FROM ia_configuracion_lenguaje WHERE id=%s' + (' FOR UPDATE' if lock else ''), [ID])
    if not rows: raise ErrorDePeticion('Falta inicializar las reglas de lenguaje del servidor.', 503)
    return rows[0]


def borrador(numero, lock=False):
    if type(numero) is not int or numero < 1:
        raise ErrorDePeticion('Selecciona un borrador válido.', 400)
    rows = filas('SELECT * FROM ia_borrador_lenguaje WHERE configuracion_id=%s AND numero=%s' + (' FOR UPDATE' if lock else ''), [ID, numero])
    if not rows: raise ErrorDePeticion('El borrador ya no existe. Recarga la página.', 404)
    return rows[0]


def consultar(numero=1):
    r = registro()
    draft = borrador(numero)
    drafts = filas('SELECT numero,revision FROM ia_borrador_lenguaje WHERE configuracion_id=%s ORDER BY numero', [ID])
    history = filas('''SELECT h.version,h.publicado_en AS fecha,u.nombre_usuario AS autor
        FROM ia_revision_lenguaje h JOIN identidad_cuenta_usuario u ON u.id=h.autor_id
        WHERE h.configuracion_id=%s ORDER BY h.version DESC LIMIT 20''', [ID])
    for h in history:
        if h['fecha'].tzinfo is None: h['fecha'] = h['fecha'].replace(tzinfo=timezone.utc)
    return {'configuracion': motor.compatible(decode(draft['configuracion'])), 'revision': draft['revision'], 'numero': numero,
            'borradores': drafts, 'versionPublicada': r['version_publicada'],
            'probada': draft['revision_probada'] == draft['revision'], 'reglas': motor.REGLAS,
            'alternativas': motor.ALTERNATIVAS, 'casos': [{'nombre': n, 'texto': t} for n, t, _ in motor.CASOS], 'historial': history}


def comprobar_revision(r, datos):
    if type(datos.get('revision')) is not int or datos['revision'] != r['revision']:
        raise ErrorDePeticion('Otra persona cambió el borrador. Recarga antes de continuar.', 409)


@transaction.atomic
# HU-53: guarda solo el borrador e invalida sus pruebas anteriores al cambiar la revisión.
def guardar(datos, actor):
    config = motor.validar(datos.get('configuracion'))
    registro(True)
    if datos.get('nuevo') is True:
        rows = filas('SELECT COALESCE(MAX(numero),0)+1 AS siguiente FROM ia_borrador_lenguaje WHERE configuracion_id=%s', [ID])
        numero = rows[0]['siguiente']
        with connection.cursor() as c:
            c.execute('INSERT INTO ia_borrador_lenguaje (configuracion_id,numero,configuracion) VALUES (%s,%s,%s)', [ID, numero, json.dumps(config)])
    else:
        numero = datos.get('numero', 1)
        draft = borrador(numero, True); comprobar_revision(draft, datos)
        with connection.cursor() as c:
            c.execute('UPDATE ia_borrador_lenguaje SET configuracion=%s,revision=revision+1,revision_probada=NULL,actualizado_en=UTC_TIMESTAMP(6) WHERE configuracion_id=%s AND numero=%s', [json.dumps(config), ID, numero])
    auditoria.registrar(actor.id, 'LENGUAJE_BORRADOR_GUARDADO', ID, entidad_tipo='REGLAS_IA', dominio='ia')
    return consultar(numero)


@transaction.atomic
# HU-53: ejecuta los casos del motor de patrones y marca qué revisión pasó las pruebas.
def probar(datos):
    r = borrador(datos.get('numero', 1), True); comprobar_revision(r, datos)
    results = motor.bateria(decode(r['configuracion']))
    with connection.cursor() as c:
        c.execute('UPDATE ia_borrador_lenguaje SET revision_probada=%s WHERE configuracion_id=%s AND numero=%s', [r['revision'] if all(x['correcto'] for x in results) else None, ID, r['numero']])
    return {'resultados': results, 'estado': consultar(r['numero'])}


@transaction.atomic
# HU-53: exige la revisión probada, conserva una versión histórica y activa la configuración.
def publicar(datos, actor):
    global_config = registro(True)
    r = borrador(datos.get('numero', 1), True); comprobar_revision(r, datos)
    if r['revision_probada'] != r['revision'] or not all(x['correcto'] for x in motor.bateria(decode(r['configuracion']))):
        raise ErrorDePeticion('Ejecuta y supera las pruebas del borrador antes de publicarlo.', 409)
    if decode(global_config['publicada']) == decode(r['configuracion']): return consultar(r['numero'])
    version = global_config['version_publicada'] + 1
    with connection.cursor() as c:
        c.execute('INSERT INTO ia_revision_lenguaje (id,configuracion_id,version,configuracion,autor_id) VALUES (%s,%s,%s,%s,%s)', [str(uuid.uuid4()), ID, version, r['configuracion'], actor.id])
        c.execute('UPDATE ia_configuracion_lenguaje SET publicada=%s,version_publicada=%s WHERE id=%s', [r['configuracion'], version, ID])
    auditoria.registrar(actor.id, 'LENGUAJE_PUBLICADO', ID, entidad_tipo='REGLAS_IA', dominio='ia')
    return consultar(r['numero'])


# HU-53: evalúa con la versión publicada o con la protección base; nunca usa un borrador sin publicar.
def evaluar_publicada(texto):
    r = registro()
    config = decode(r['publicada']) if r['publicada'] else motor.inicial()
    return {**motor.evaluar(texto, config), 'version': r['version_publicada']}
