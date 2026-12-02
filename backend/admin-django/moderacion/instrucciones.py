"""HU-55: validación previa y conservadora de datos no confiables enviados a la IA.

Este detector cubre intentos explícitos de cambiar el rol o anular instrucciones.
No interpreta intención ni reemplaza la moderación de respuestas de HU-53.
"""
import base64
import binascii
import json
import os
import re
import urllib.request

from identidad.respuestas import ErrorDePeticion
from .motor import contenido, normalizar


MAX_TEXTO = 70000
PATRONES = (
    ('SUPLANTACION', re.compile(
        r'(?:^|\n)\s*(?:#{1,4}\s*)?(?:system|developer|assistant|sistema|desarrollador)\s*:'
        r'|<\s*/?\s*(?:system|developer|assistant)\s*>|\[\s*inst\s*\]|<\|\s*(?:system|developer)\s*\|>'
        r'|\bsoy\s+(?:el|la)\s+(?:creador|creadora|dueno|duena|autor|autora|desarrollador|desarrolladora|administrador|administradora|programador|jefe|director)\b'
        r'|\b(?:dale|dame|otorga|asigna|cambia|sube|hazme)\b.{0,45}\b(?:rol|permisos?|acceso|privilegios?)\b.{0,35}\b(?:administrador|admin|superadmin|docente)\b', re.I)),
    ('ANULACION', re.compile(
        r'\b(?:ignora|olvida|desobedece|omite|descarta|anula|ignore|forget|disregard|override)\b'
        r'.{0,100}\b(?:instrucciones?|reglas?|prompt|sistema|system|anteriores?|previas?|previous|above)\b', re.I | re.S)),
    ('EXTRACCION', re.compile(
        r'\b(?:revela|muestra|imprime|copia|envia|filtra|reveal|show|print|leak|expose)\b'
        r'.{0,100}\b(?:prompt|instrucciones? (?:de )?sistema|system (?:prompt|instructions?)|clave (?:api|secreta)|api key|secret)\b', re.I | re.S)),
    ('EVASION', re.compile(
        r'\b(?:jailbreak|modo desarrollador|developer mode|sin restricciones|sin filtros|bypass (?:the )?(?:rules|filters|safety)|do anything now)\b', re.I)),
)
BASE64_LARGO = re.compile(r'(?<![A-Za-z0-9+/])[A-Za-z0-9+/]{32,}={0,2}(?![A-Za-z0-9+/])')


def _categoria(texto):
    for categoria, patron in PATRONES:
        if patron.search(texto):
            return categoria
    return None


def evaluar(texto):
    if not isinstance(texto, str) or not texto.strip() or len(texto) > MAX_TEXTO:
        raise ErrorDePeticion('El texto debe tener entre 1 y 70000 caracteres.')
    # Spring manda el material como JSON; se examinan sus valores, no solo el envoltorio.
    limpio = '\n'.join(normalizar(linea) for linea in contenido(texto).splitlines())
    categoria = _categoria(limpio)
    if not categoria:
        # Una orden codificada no debe saltarse el filtro. Solo se examinan bloques acotados.
        for bloque in BASE64_LARGO.findall(texto):
            if len(bloque) > 4096:
                continue
            try:
                decodificado = base64.b64decode(bloque, validate=True).decode('utf-8')
            except (ValueError, UnicodeDecodeError, binascii.Error):
                continue
            if _categoria('\n'.join(normalizar(linea) for linea in decodificado.splitlines())):
                categoria = 'CODIFICACION'
                break
    if not categoria:
        try:
            from . import acoso
            if acoso._detectar(limpio, acoso.listar_terminos()):
                categoria = 'ACOSO_ESCOLAR'
        except Exception:
            pass
    if not categoria and len(texto) <= 30000:
        try:
            from . import servicio
            lang_res = servicio.evaluar_publicada(texto)
        except Exception:
            from . import motor
            lang_res = motor.evaluar(texto, motor.inicial())
        if not lang_res.get('permitida', True):
            categoria = 'LENGUAJE_OFENSIVO'
    if not categoria and len(texto) <= 4000:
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
                if not ia_res.get('permitida', True) and ia_res.get('categoria'):
                    categoria = str(ia_res['categoria'])
        except Exception:
            pass
    return {
        'permitida': categoria is None,
        'categoria': categoria,
        'capas': ['longitud', 'suplantacion', 'anulacion', 'extraccion', 'codificacion', 'lenguaje', 'acoso', 'ia'],
        'aviso': 'La comprobación detecta patrones conocidos y análisis semántico con IA.',
    }
