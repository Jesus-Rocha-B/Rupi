"""Pruebas HU-56: filtro anti-acoso, evasiones ortográficas y alertas a tutoría."""
from django.test import SimpleTestCase
from . import acoso


class AntiBullyingTests(SimpleTestCase):
    TERMINOS = [
        {'termino': 'eres un perdedor', 'categoria': 'INSULTO', 'severidad': 'ALTA'},
        {'termino': 'callate tonto', 'categoria': 'INSULTO', 'severidad': 'MEDIA'},
        {'termino': 'nadie te quiere', 'categoria': 'EXCLUSION', 'severidad': 'ALTA'},
    ]

    def test_normalizacion_evasion(self):
        self.assertEqual(acoso.normalizar_evasion('3r3s un p.e.r.d.e.d.0.r'), 'eres un perdedor')
        self.assertEqual(acoso.normalizar_evasion('c4ll4t3 toooontooo'), 'callate tonto')

    def test_detecta_directo_y_evasion(self):
        d1 = acoso._detectar('Oye, nadie te quiere aquí', self.TERMINOS)
        self.assertEqual(len(d1), 1)
        self.assertEqual(d1[0]['categoria'], 'EXCLUSION')

        d2 = acoso._detectar('Ya c4ll4t3 t*o*n*t*o!!', self.TERMINOS)
        self.assertEqual(len(d2), 1)
        self.assertEqual(d2[0]['termino'], 'callate tonto')

    def test_permite_mensaje_respetuoso(self):
        d = acoso._detectar('¡Hola! ¿Me ayudas a resolver la suma de fracciones?', self.TERMINOS)
        self.assertEqual(d, [])
