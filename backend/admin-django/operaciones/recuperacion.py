"""HU-59: restaurar una copia HU-57 en un MySQL efímero sin conexión TCP.

Los comandos mysql de este módulo solo usan una tubería local con nombre y un datadir
nuevo. Nunca reciben la URL ni las credenciales de la base principal.
"""
import gzip
import json
import logging
import os
import re
import shlex
import shutil
import subprocess
import time
import urllib.parse
import urllib.request
import uuid
from pathlib import Path

from django.conf import settings
from django.utils import timezone as dj_timezone

from identidad.respuestas import ErrorDePeticion
from . import respaldos
from .models import Respaldo


log = logging.getLogger(__name__)
ARCHIVO_SEGURO = re.compile(r'^rupi_respaldo_[0-9]{8}_[0-9]{6}_[0-9a-f]{8}\.sql\.gz(?:\.enc)?$')
TABLAS_CLAVE = ('identidad_cuenta_usuario', 'aprendizaje_version_ruta', 'aprendizaje_nodo_ruta',
                'evaluacion_respuesta', 'operaciones_respaldo')
MAX_DESCOMPRIMIDO = 8 * 1024 ** 3
MAX_ARCHIVO_REMOTO = 2 * 1024 ** 3


def raiz_trabajo():
    root = (respaldos._repo_root() / '.local' / 'hu59').resolve()
    root.mkdir(parents=True, exist_ok=True)
    return root


def _binarios():
    configurado = getattr(settings, 'RUPI_HU59_MYSQL_BIN_DIR', '').strip()
    candidatos = ([Path(configurado)] if configurado else []) + [
        Path('C:/Program Files/MySQL/MySQL Server 8.4/bin'),
        Path('/usr/bin'), Path('/usr/local/mysql/bin'),
    ]
    for carpeta in candidatos:
        nombres = tuple(carpeta / nombre for nombre in ('mysqld.exe', 'mysql.exe', 'mysqladmin.exe'))
        if all(p.is_file() for p in nombres):
            return nombres
        nombres = tuple(carpeta / nombre for nombre in ('mysqld', 'mysql', 'mysqladmin'))
        if all(p.is_file() for p in nombres):
            return nombres
    raise RuntimeError('Configura RUPI_HU59_MYSQL_BIN_DIR con mysqld, mysql y mysqladmin.')


def _identificador(nombre):
    return '`' + nombre.replace('`', '``') + '`'


class InstanciaAislada:
    def __init__(self, carpeta):
        self.carpeta = carpeta
        self.datadir = carpeta / 'mysql-data'
        self.tuberia = 'rupi_hu59_' + uuid.uuid4().hex[:16]
        self.mysqld, self.mysql, self.mysqladmin = _binarios()
        self.proceso = None
        self.log_file = None

    def __enter__(self):
        self.datadir.mkdir()
        base = str(self.mysqld.parent.parent)
        inicializar = subprocess.run([str(self.mysqld), '--no-defaults', f'--basedir={base}',
            f'--datadir={self.datadir}', '--initialize-insecure',
            f'--log-error={self.carpeta / "init.log"}'], capture_output=True, timeout=120)
        if inicializar.returncode:
            raise RuntimeError('No se pudo inicializar MySQL de prueba. Revisa el log local del simulacro.')
        self.log_file = (self.carpeta / 'server.log').open('wb')
        self.proceso = subprocess.Popen([str(self.mysqld), '--no-defaults', f'--basedir={base}',
            f'--datadir={self.datadir}', '--skip-networking', '--enable-named-pipe',
            f'--socket={self.tuberia}', '--mysqlx=OFF', '--skip-log-bin',
            f'--pid-file={self.carpeta / "server.pid"}'],
            stdout=self.log_file, stderr=subprocess.STDOUT)
        try:
            for _ in range(80):
                if self.proceso.poll() is not None:
                    raise RuntimeError('La instancia MySQL de prueba terminó antes de estar lista.')
                try:
                    resultado = self.sql('SELECT @@skip_networking, @@datadir', timeout=4).strip().split('\t')
                    if len(resultado) == 2 and resultado[0] == '1' and Path(resultado[1]).resolve() == self.datadir.resolve():
                        return self
                except (RuntimeError, subprocess.TimeoutExpired):
                    pass
                time.sleep(.5)
            raise RuntimeError('La instancia MySQL de prueba no quedó lista con red desactivada.')
        except Exception:
            self.__exit__(None, None, None)
            raise

    def _cliente(self, base=None):
        comando = [str(self.mysql), '--no-defaults', '--protocol=PIPE', f'--socket={self.tuberia}',
                   '--user=root', '--batch', '--skip-column-names']
        if base:
            comando.append(f'--database={base}')
        return comando

    def sql(self, texto, base=None, timeout=60):
        resultado = subprocess.run(self._cliente(base) + ['--execute', texto],
            capture_output=True, timeout=timeout)
        if resultado.returncode:
            raise RuntimeError('MySQL de prueba rechazó una comprobación.')
        return resultado.stdout.decode('utf-8', 'replace')

    def restaurar(self, archivo, cifrado=False):
        """Envía el SQL descomprimido por stdin; no deja una copia en claro en disco."""
        log_err = (self.carpeta / 'import-error.log').open('wb')
        proceso = subprocess.Popen(self._cliente('rupi_hu59') + ['--binary-mode'],
                                  stdin=subprocess.PIPE, stdout=subprocess.DEVNULL, stderr=log_err)
        descifrador = None
        total = 0
        try:
            if cifrado:
                clave = getattr(settings, 'RUPI_BACKUP_ENCRYPTION_KEY', '').strip()
                openssl = shutil.which('openssl')
                if not clave or not openssl:
                    raise RuntimeError('El respaldo cifrado requiere OpenSSL y RUPI_BACKUP_ENCRYPTION_KEY.')
                env = os.environ.copy(); env['RUPI_OPENSSL_PASS'] = clave
                descifrador = subprocess.Popen([openssl, 'enc', '-d', '-aes-256-cbc', '-pbkdf2',
                    '-in', str(archivo), '-pass', 'env:RUPI_OPENSSL_PASS'],
                    stdout=subprocess.PIPE, stderr=log_err, env=env)
                fuente = gzip.GzipFile(fileobj=descifrador.stdout)
            else:
                fuente = gzip.open(archivo, 'rb')
            with fuente:
                while bloque := fuente.read(65_536):
                    total += len(bloque)
                    if total > MAX_DESCOMPRIMIDO:
                        raise RuntimeError('El SQL descomprimido supera el límite de 8 GiB.')
                    proceso.stdin.write(bloque)
            proceso.stdin.close()
            if proceso.wait(timeout=300) != 0:
                raise RuntimeError('La restauración SQL falló en MySQL de prueba.')
            if descifrador and descifrador.wait(timeout=30) != 0:
                raise RuntimeError('No se pudo descifrar el respaldo.')
            return total
        finally:
            if proceso.poll() is None:
                proceso.kill(); proceso.wait(timeout=10)
            if descifrador and descifrador.poll() is None:
                descifrador.kill(); descifrador.wait(timeout=10)
            log_err.close()

    def __exit__(self, *_):
        if self.proceso and self.proceso.poll() is None:
            try:
                subprocess.run([str(self.mysqladmin), '--no-defaults', '--protocol=PIPE',
                    f'--socket={self.tuberia}', '--user=root', 'shutdown'],
                    stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=15)
            except (OSError, subprocess.TimeoutExpired):
                pass
            if self.proceso.poll() is None:
                self.proceso.terminate()
            try: self.proceso.wait(timeout=15)
            except subprocess.TimeoutExpired: self.proceso.kill(); self.proceso.wait(timeout=10)
        if self.log_file: self.log_file.close()


def _comprobar_tablas(instancia):
    tablas = instancia.sql("SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA='rupi_hu59' AND TABLE_TYPE='BASE TABLE'").splitlines()
    if not tablas or any(tabla not in tablas for tabla in TABLAS_CLAVE):
        raise RuntimeError('Faltan tablas esenciales en el respaldo restaurado.')
    resultado = instancia.sql('CHECK TABLE ' + ', '.join('rupi_hu59.' + _identificador(t) for t in tablas), timeout=300)
    estados = [linea.split('\t')[-1] for linea in resultado.splitlines() if linea]
    if len(estados) < len(tablas) or any(estado != 'OK' for estado in estados):
        raise RuntimeError('CHECK TABLE detectó un problema en la copia restaurada.')
    conteos = {}
    for tabla in TABLAS_CLAVE:
        conteos[tabla] = int(instancia.sql('SELECT COUNT(*) FROM rupi_hu59.' + _identificador(tabla)).strip())
    return tablas, conteos


def _comprobar_relaciones(instancia):
    sql = ("SELECT TABLE_NAME, CONSTRAINT_NAME, COLUMN_NAME, REFERENCED_TABLE_NAME, REFERENCED_COLUMN_NAME "
           "FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA='rupi_hu59' "
           "AND REFERENCED_TABLE_NAME IS NOT NULL ORDER BY TABLE_NAME, CONSTRAINT_NAME, ORDINAL_POSITION")
    relaciones = {}
    for fila in instancia.sql(sql).splitlines():
        tabla, nombre, columna, padre, columna_padre = fila.split('\t')
        clave = (tabla, nombre, padre)
        relaciones.setdefault(clave, []).append((columna, columna_padre))
    for (tabla, _, padre), columnas in relaciones.items():
        condiciones = ' AND '.join('h.' + _identificador(a) + '=p.' + _identificador(b) for a,b in columnas)
        no_nulos = ' AND '.join('h.' + _identificador(a) + ' IS NOT NULL' for a,_ in columnas)
        ausente = 'p.' + _identificador(columnas[0][1]) + ' IS NULL'
        consulta = (f'SELECT COUNT(*) FROM rupi_hu59.{_identificador(tabla)} h '
                    f'LEFT JOIN rupi_hu59.{_identificador(padre)} p ON {condiciones} '
                    f'WHERE {no_nulos} AND {ausente}')
        if int(instancia.sql(consulta, timeout=120).strip()):
            raise RuntimeError('Hay referencias huérfanas en la copia restaurada.')
    return len(relaciones)


def _escribir_reporte(reporte):
    carpeta = raiz_trabajo() / 'reportes'
    carpeta.mkdir(exist_ok=True)
    destino = carpeta / (reporte['id'] + '.json')
    temporal = carpeta / (reporte['id'] + '.tmp')
    temporal.write_text(json.dumps(reporte, ensure_ascii=False, indent=2), encoding='utf-8')
    try: os.chmod(temporal, 0o600)
    except OSError: pass
    temporal.replace(destino)
    return destino


def reportes(limite=20):
    carpeta = raiz_trabajo() / 'reportes'
    if not carpeta.exists(): return []
    archivos = sorted(carpeta.glob('*.json'), key=lambda p:p.stat().st_mtime, reverse=True)[:limite]
    salida = []
    for archivo in archivos:
        try:
            salida.append(json.loads(archivo.read_text(encoding='utf-8')))
        except (OSError, ValueError):
            log.warning('No se pudo leer un reporte HU-59: %s', archivo.name)
    return salida


def _obtener_archivo(respaldo, temporal):
    """Obtiene la copia del destino HU-57 configurado, siempre en el directorio temporal."""
    referencia = respaldo.ubicacion_referencia or ''
    nombre = referencia.replace('\\', '/').rsplit('/', 1)[-1]
    if not ARCHIVO_SEGURO.fullmatch(nombre):
        raise RuntimeError('El respaldo registrado no tiene un nombre de archivo esperado.')
    tipo = respaldo.almacenamiento_externo
    if tipo == 'CARPETA_SEGURA':
        origen = Path(referencia).resolve()
        if not origen.is_file():
            raise RuntimeError('El archivo de respaldo registrado no está disponible.')
        return origen
    destino = temporal / nombre
    if tipo == 'S3_COMPATIBLE':
        endpoint = getattr(settings, 'RUPI_BACKUP_S3_ENDPOINT', '').strip()
        parsed = urllib.parse.urlparse(endpoint)
        if parsed.scheme != 'https' or not parsed.netloc or parsed.username:
            raise RuntimeError('Configura un endpoint HTTPS válido para recuperar la copia S3.')
        headers = {}
        token = getattr(settings, 'RUPI_BACKUP_S3_TOKEN', '').strip()
        if token: headers['Authorization'] = 'Bearer ' + token
        request = urllib.request.Request(endpoint.rstrip('/') + '/' + nombre, headers=headers)
        with urllib.request.urlopen(request, timeout=60) as response, destino.open('wb') as output:
            descargados = 0
            while bloque := response.read(65_536):
                descargados += len(bloque)
                if descargados > MAX_ARCHIVO_REMOTO:
                    raise RuntimeError('El respaldo remoto excede el límite de descarga.')
                output.write(bloque)
    elif tipo == 'SFTP_REMOTO':
        plantilla = getattr(settings, 'RUPI_BACKUP_SFTP_GET_CMD', '').strip()
        if not plantilla or '{origen}' not in plantilla or '{archivo}' not in plantilla:
            raise RuntimeError('Configura RUPI_BACKUP_SFTP_GET_CMD para recuperar copias SFTP.')
        comando = [parte.format(origen=referencia, archivo=str(destino)) for parte in shlex.split(plantilla)]
        proc = subprocess.run(comando, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=300)
        if proc.returncode:
            raise RuntimeError('No se pudo descargar el respaldo SFTP.')
    else:
        raise RuntimeError('El tipo de almacenamiento de la copia no es compatible.')
    if not destino.is_file():
        raise RuntimeError('La descarga del respaldo no produjo un archivo.')
    if destino.stat().st_size > MAX_ARCHIVO_REMOTO:
        raise RuntimeError('El respaldo remoto excede el límite de descarga.')
    if respaldo.tamano_bytes is not None and destino.stat().st_size != respaldo.tamano_bytes:
        raise RuntimeError('El tamaño descargado no coincide con el respaldo registrado.')
    return destino


def simular(respaldo_id=None):
    """Ejecuta un simulacro y genera un reporte aun cuando falle alguna comprobación."""
    respaldo = (Respaldo.objects.filter(id=respaldo_id).first() if respaldo_id else
                Respaldo.objects.filter(estado='VERIFICADO').order_by('-iniciado_en').first())
    if not respaldo or respaldo.estado != 'VERIFICADO':
        raise ErrorDePeticion('Selecciona un respaldo verificado de HU-57.')
    run_id = str(uuid.uuid4())
    inicio = dj_timezone.now()
    reporte = {'id':run_id, 'respaldoId':respaldo.id, 'inicioEn':inicio.isoformat(),
               'estado':'EN_CURSO', 'etapa':'seleccion', 'aislamiento':'tubería local; TCP desactivado',
               'checksumVerificado':False, 'tablasComprobadas':0, 'relacionesComprobadas':0,
               'filasClave':{}, 'antiguedadHoras':round((inicio-respaldo.iniciado_en).total_seconds()/3600,1)}
    root = raiz_trabajo()
    temporal = (root / ('run_' + run_id)).resolve()
    if temporal.parent != root:
        raise RuntimeError('Ruta temporal de simulacro inválida.')
    temporal.mkdir()
    try:
        reporte['etapa']='archivo'
        archivo = _obtener_archivo(respaldo, temporal)
        checksum = bytes(respaldo.checksum_sha256 or b'')
        if len(checksum) != 32 or respaldos._sha256_archivo(archivo) != checksum:
            raise RuntimeError('El SHA-256 del respaldo no coincide con el registro de HU-57.')
        sidecar = Path(str(archivo) + '.sha256')
        if sidecar.is_file() and not sidecar.read_text(encoding='utf-8').startswith(checksum.hex() + '  '):
            raise RuntimeError('El archivo SHA-256 adjunto no coincide con la copia.')
        reporte['checksumVerificado']=True
        reporte['etapa']='instancia aislada'
        with InstanciaAislada(temporal) as instancia:
            instancia.sql('CREATE DATABASE rupi_hu59 CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci')
            reporte['etapa']='restauracion'
            reporte['sqlBytes']=instancia.restaurar(archivo, archivo.name.endswith('.enc'))
            reporte['etapa']='integridad'
            tablas, conteos = _comprobar_tablas(instancia)
            reporte['tablasComprobadas']=len(tablas)
            reporte['filasClave']=conteos
            reporte['relacionesComprobadas']=_comprobar_relaciones(instancia)
        reporte['estado']='SUPERADO'
        reporte['etapa']='terminado'
    except Exception:
        log.exception('Simulacro HU-59 fallido en etapa %s', reporte['etapa'])
        reporte['estado']='FALLIDO'
        reporte['detalle']='El simulacro falló durante ' + reporte['etapa'] + '. Revisa el log del servidor.'
    finally:
        fin = dj_timezone.now()
        reporte['finEn']=fin.isoformat()
        reporte['duracionSegundos']=round((fin-inicio).total_seconds(),1)
        if temporal.parent != root:
            raise RuntimeError('Se rechazó la limpieza de una ruta ajena a HU-59.')
        try:
            shutil.rmtree(temporal)
        except OSError:
            reporte['estado']='FALLIDO'
            reporte['detalle']='No se pudo limpiar por completo la instancia temporal. Revisa el servidor.'
            log.exception('No se pudo limpiar la instancia temporal HU-59')
        _escribir_reporte(reporte)
    return reporte
