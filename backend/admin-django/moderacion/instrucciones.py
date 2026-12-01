"""HU-55: validación previa y conservadora de datos no confiables enviados a la IA.

Este detector cubre intentos explícitos de cambiar el rol o anular instrucciones.
No interpreta intención ni reemplaza la moderación de respuestas de HU-53.
"""
import base64
import binascii
import re

from identidad.respuestas import ErrorDePeticion
from .motor import contenido, normalizar


MAX_TEXTO = 70000
PATRONES = (
    ('SUPLANTACION', re.compile(
        r'(?:^|\n)\s*(?:#{1,4}\s*)?(?:system|developer|assistant|sistema|desarrollador)\s*:'
        r'|<\s*/?\s*(?:system|developer|assistant)\s*>|\[\s*inst\s*\]|<\|\s*(?:system|developer)\s*\|>', re.I)),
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
    return {
        'permitida': categoria is None,
        'categoria': categoria,
        'capas': ['longitud', 'suplantacion', 'anulacion', 'extraccion', 'codificacion'],
        'aviso': 'La comprobación detecta patrones conocidos; una aprobación no garantiza que el texto sea seguro.',
    }
