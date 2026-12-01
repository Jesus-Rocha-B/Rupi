"""Ejecuta el simulacro de recuperación de HU-59 desde el servidor administrativo."""
import json

from django.core.management.base import BaseCommand, CommandError

from identidad.respuestas import ErrorDePeticion
from operaciones import recuperacion


class Command(BaseCommand):
    help = 'Restaura un respaldo verificado en un MySQL efímero aislado y guarda el reporte HU-59.'

    def add_arguments(self, parser):
        parser.add_argument('--respaldo-id', help='UUID del respaldo; por defecto usa el último verificado.')

    def handle(self, *args, **options):
        try:
            reporte = recuperacion.simular(options['respaldo_id'])
        except ErrorDePeticion as error:
            raise CommandError(error.mensaje) from error
        self.stdout.write(json.dumps(reporte, ensure_ascii=False))
        if reporte['estado'] != 'SUPERADO':
            raise CommandError('El simulacro falló. Consulta el reporte guardado en .local/hu59/reportes.')
