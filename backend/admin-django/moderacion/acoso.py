"""HU-56: Lista negra dinámica contra el acoso escolar y alertas a tutoría."""
import json
import re
import unicodedata
import uuid
from datetime import timezone
from django.db import connection, transaction
from curriculo.metas import filas
from identidad.respuestas import ErrorDePeticion
from operaciones import auditoria

CATEGORIAS = ('INSULTO', 'EXCLUSION', 'AMENAZA', 'MODISMO')
SEVERIDADES = ('MEDIA', 'ALTA')
CANALES = ('CHAT_TUTOR', 'COMUNIDAD', 'PRUEBA')
MENSAJE_ALTERNATIVO = (
    'Este mensaje fue bloqueado por nuestras normas de convivencia escolar. '
    'Si necesitas ayuda, conversa con tu docente o tutor.'
)

_LEET = str.maketrans({
    '0': 'o', '1': 'i', '3': 'e', '4': 'a', '5': 's', '7': 't', '@': 'a', '$': 's',
})


def normalizar_termino(texto):
    """Normaliza acentos y espacios de un término para almacenamiento único."""
    if not isinstance(texto, str):
        return ''
    texto = unicodedata.normalize('NFKD', texto.casefold())
    texto = ''.join(c for c in texto if unicodedata.category(c) not in ('Mn', 'Cf'))
    return re.sub(r'\s+', ' ', texto).strip()


def normalizar_evasion(texto):
    """Normaliza texto ante variaciones ortográficas, símbolos intercalados y leetspeak."""
    base = normalizar_termino(texto)
    # Solo convierte '!' en 'i' cuando está pegado a letras/números (evita dañar 'tonto!!').
    base = re.sub(r'(?<=[a-z0-9])!(?=[a-z0-9])|(?<![a-z0-9])!(?=[a-z0-9])', 'i', base).translate(_LEET)
    # Quita puntuación intercalada dentro de palabras (ej. p.e.r.d.e.d.o.r o t*o*n*t*o)
    sin_simbolos = re.sub(r'(?<=\w)[._\-*]+(?=\w)', '', base)
    # Colapsa repeticiones exageradas de una misma letra (ej. toooonto -> tonto)
    colapsado = re.sub(r'(.)\1{2,}', r'\1', sin_simbolos)
    return re.sub(r'\s+', ' ', colapsado).strip()


def listar_terminos():
    rows = filas(
        'SELECT id, termino, categoria, severidad, activo, creado_en '
        'FROM ia_lista_negra_acoso WHERE activo=1 ORDER BY creado_en DESC, termino ASC'
    )
    for r in rows:
        if r.get('creado_en') and r['creado_en'].tzinfo is None:
            r['creado_en'] = r['creado_en'].replace(tzinfo=timezone.utc)
    return rows


@transaction.atomic
def agregar_termino(datos, actor):
    termino = (datos.get('termino') or '').strip()
    categoria = (datos.get('categoria') or 'INSULTO').upper()
    severidad = (datos.get('severidad') or 'ALTA').upper()
    norm = normalizar_termino(termino)
    if len(norm) < 3 or len(termino) > 120:
        raise ErrorDePeticion('La expresión debe tener entre 3 y 120 caracteres.')
    if categoria not in CATEGORIAS:
        raise ErrorDePeticion('Categoría no válida.')
    if severidad not in SEVERIDADES:
        raise ErrorDePeticion('Severidad no válida.')

    existente = filas('SELECT id, activo FROM ia_lista_negra_acoso WHERE termino_normalizado=%s', [norm])
    if existente:
        row = existente[0]
        if row['activo']:
            raise ErrorDePeticion('Esa expresión ya existe en la lista negra.', 409)
        with connection.cursor() as c:
            c.execute(
                'UPDATE ia_lista_negra_acoso SET termino=%s, categoria=%s, severidad=%s, activo=1 WHERE id=%s',
                [termino, categoria, severidad, row['id']],
            )
        identifier = row['id']
    else:
        identifier = str(uuid.uuid4())
        with connection.cursor() as c:
            c.execute(
                'INSERT INTO ia_lista_negra_acoso (id, termino, termino_normalizado, categoria, severidad, activo, creado_por) '
                'VALUES (%s, %s, %s, %s, %s, 1, %s)',
                [identifier, termino, norm, categoria, severidad, actor.id if actor else None],
            )
    if actor:
        auditoria.registrar(actor.id, 'ACOSO_TERMINO_AGREGADO', identifier, entidad_tipo='LISTA_NEGRA_ACOSO', dominio='ia')
    return listar_terminos()


@transaction.atomic
def eliminar_termino(identifier, actor):
    rows = filas('SELECT id FROM ia_lista_negra_acoso WHERE id=%s AND activo=1', [identifier])
    if not rows:
        raise ErrorDePeticion('El término no existe o ya fue retirado.', 404)
    with connection.cursor() as c:
        c.execute('UPDATE ia_lista_negra_acoso SET activo=0 WHERE id=%s', [identifier])
    if actor:
        auditoria.registrar(actor.id, 'ACOSO_TERMINO_RETIRADO', identifier, entidad_tipo='LISTA_NEGRA_ACOSO', dominio='ia')
    return listar_terminos()


def _detectar(texto, terminos):
    norm_directo = normalizar_termino(texto)
    norm_evasion = normalizar_evasion(texto)
    detectados = []
    for item in terminos:
        t_norm = normalizar_evasion(item['termino'])
        patron = r'(?<!\w)' + re.escape(t_norm) + r'(?!\w)'
        if re.search(patron, norm_directo) or re.search(patron, norm_evasion):
            detectados.append({
                'termino': item['termino'],
                'categoria': item['categoria'],
                'severidad': item['severidad'],
            })
    return detectados


@transaction.atomic
def verificar_mensaje(datos, usuario_id=None):
    texto = datos.get('texto')
    canal = (datos.get('canal') or 'CHAT_TUTOR').upper()
    if not isinstance(texto, str) or not texto.strip() or len(texto) > 4000:
        raise ErrorDePeticion('Ingresa un mensaje entre 1 y 4000 caracteres.')
    if canal not in CANALES:
        canal = 'CHAT_TUTOR'

    terminos = listar_terminos()
    detectados = _detectar(texto, terminos)
    if not detectados:
        from . import motor
        evasion_txt = normalizar_evasion(texto)
        if evasion_txt:
            lang_res = motor.evaluar(evasion_txt, motor.inicial())
            if not lang_res.get('permitida', True):
                detectados.append({
                    'termino': evasion_txt[:60],
                    'categoria': 'INSULTO',
                    'severidad': 'ALTA',
                })
    if not detectados:
        import os
        import urllib.request
        ia_url = os.getenv('RUPI_IA_URL', 'http://127.0.0.1:8000').rstrip('/')
        try:
            req = urllib.request.Request(
                f'{ia_url}/api/v1/ia/safety/evaluate',
                data=json.dumps({'texto': texto}).encode('utf-8'),
                headers={'Content-Type': 'application/json'},
                method='POST',
            )
            with urllib.request.urlopen(req, timeout=4.0) as resp:
                ia_res = json.loads(resp.read().decode('utf-8'))
                cat = ia_res.get('categoria')
                if not ia_res.get('permitida', True) and cat in ('LENGUAJE_OFENSIVO', 'ACOSO_ESCOLAR'):
                    norm = (ia_res.get('normalizado') or '').strip()
                    label = f'{norm} · IA' if norm else f'Detección IA ({cat})'
                    detectados.append({
                        'termino': label,
                        'categoria': 'INSULTO' if cat == 'LENGUAJE_OFENSIVO' else 'EXCLUSION',
                        'severidad': 'ALTA',
                    })
        except Exception:
            pass
    if not detectados:
        return {
            'permitida': True,
            'bloqueado': False,
            'detectados': [],
            'alertaTutoria': False,
            'reincidencias': 0,
            'mensajeAlternativo': None,
        }

    # Cuenta incidencias previas del usuario (o del canal si es anónimo/prueba) en los últimos 30 días
    if usuario_id:
        prev = filas(
            'SELECT COUNT(*) AS total FROM ia_alerta_acoso_tutoria '
            'WHERE usuario_id=%s AND creado_en >= UTC_TIMESTAMP(6) - INTERVAL 30 DAY',
            [usuario_id],
        )[0]['total']
    else:
        prev = filas(
            'SELECT COUNT(*) AS total FROM ia_alerta_acoso_tutoria '
            'WHERE usuario_id IS NULL AND canal=%s AND creado_en >= UTC_TIMESTAMP(6) - INTERVAL 30 DAY',
            [canal],
        )[0]['total']

    reincidencias = int(prev) + 1
    alerta_id = str(uuid.uuid4())
    with connection.cursor() as c:
        c.execute(
            'INSERT INTO ia_alerta_acoso_tutoria '
            '(id, usuario_id, canal, mensaje_bloqueado, terminos_detectados, reincidencias, estado) '
            'VALUES (%s, %s, %s, %s, %s, %s, %s)',
            [alerta_id, usuario_id, canal, texto[:2000], json.dumps(detectados, ensure_ascii=False), reincidencias, 'PENDIENTE'],
        )

    return {
        'permitida': False,
        'bloqueado': True,
        'detectados': detectados,
        'alertaId': alerta_id,
        'alertaTutoria': reincidencias >= 2 or any(d['severidad'] == 'ALTA' for d in detectados),
        'reincidencias': reincidencias,
        'mensajeAlternativo': MENSAJE_ALTERNATIVO,
    }


def listar_alertas():
    rows = filas(
        'SELECT a.id, a.usuario_id, u.nombre_usuario, a.canal, a.mensaje_bloqueado, '
        'a.terminos_detectados, a.reincidencias, a.estado, a.atendida_en, a.creado_en '
        'FROM ia_alerta_acoso_tutoria a '
        'LEFT JOIN identidad_cuenta_usuario u ON u.id = a.usuario_id '
        'ORDER BY FIELD(a.estado, "PENDIENTE", "ATENDIDA"), a.creado_en DESC LIMIT 50'
    )
    for r in rows:
        if isinstance(r.get('terminos_detectados'), str):
            r['terminos_detectados'] = json.loads(r['terminos_detectados'])
        for col in ('creado_en', 'atendida_en'):
            if r.get(col) and r[col].tzinfo is None:
                r[col] = r[col].replace(tzinfo=timezone.utc)
    return rows


@transaction.atomic
def atender_alerta(identifier, actor):
    rows = filas('SELECT id, estado FROM ia_alerta_acoso_tutoria WHERE id=%s', [identifier])
    if not rows:
        raise ErrorDePeticion('Alerta no encontrada.', 404)
    with connection.cursor() as c:
        c.execute(
            'UPDATE ia_alerta_acoso_tutoria SET estado="ATENDIDA", atendida_por=%s, atendida_en=UTC_TIMESTAMP(6) WHERE id=%s',
            [actor.id, identifier],
        )
    auditoria.registrar(actor.id, 'ACOSO_ALERTA_ATENDIDA', identifier, entidad_tipo='ALERTA_ACOSO', dominio='ia')
    return listar_alertas()
