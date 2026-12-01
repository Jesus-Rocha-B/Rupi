"""HU-59: aislamiento y reportes sin tocar la base principal durante las pruebas unitarias."""
import gzip
import hashlib
import json
import tempfile
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import patch

from django.test import RequestFactory, SimpleTestCase

from . import recuperacion, vistas


class RecuperacionTest(SimpleTestCase):
    def test_tamper_fails_before_starting_mysql_and_saves_report(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            archive = root / 'rupi_respaldo_20261201_010101_1234abcd.sql.gz'
            with gzip.open(archive, 'wb') as output:
                output.write(b'SELECT 1;')
            original = hashlib.sha256(archive.read_bytes()).digest()
            archive.write_bytes(archive.read_bytes() + b'alterado')
            backup = SimpleNamespace(id='backup-fixture', estado='VERIFICADO',
                almacenamiento_externo='CARPETA_SEGURA', ubicacion_referencia=str(archive),
                checksum_sha256=original, iniciado_en=recuperacion.dj_timezone.now())
            with patch('operaciones.recuperacion.Respaldo.objects') as objects, \
                 patch('operaciones.recuperacion.raiz_trabajo', return_value=root), \
                 patch('operaciones.recuperacion.InstanciaAislada') as mysql:
                objects.filter.return_value.first.return_value = backup
                result = recuperacion.simular('backup-fixture')
                mysql.assert_not_called()
                self.assertEqual(result['estado'], 'FALLIDO')
                self.assertFalse(result['checksumVerificado'])
                self.assertEqual(recuperacion.reportes()[0]['id'], result['id'])
                self.assertFalse((root / ('run_' + result['id'])).exists())

    def test_solo_admin_puede_ejecutar_simulacro(self):
        req = RequestFactory().post('/api/admin/v1/respaldos/simulacros',
            data=json.dumps({'respaldoId':'fixture'}), content_type='application/json',
            HTTP_ORIGIN='http://localhost:5173')
        req.administrador = SimpleNamespace(id='soporte',puede=lambda permiso: permiso == 'respaldos.ver')
        with patch('operaciones.vistas.recuperacion.simular') as run:
            response = vistas.simulacros_recuperacion(req)
            self.assertEqual(response.status_code,403)
            run.assert_not_called()
