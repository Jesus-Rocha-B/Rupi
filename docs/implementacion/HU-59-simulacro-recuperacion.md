# HU-59 · Simulacro de recuperación ante desastres

El simulacro restaura una copia **verificada** de HU-57 en una instancia MySQL efímera. La instancia crea su propio directorio de datos bajo `.local/hu59`, usa una tubería local con nombre y arranca con `--skip-networking`. El cliente MySQL se conecta solo mediante `--protocol=PIPE`; nunca recibe el host, el puerto ni las credenciales de la base principal.

## Ejecución

En Administración → Monitoreo → Respaldos automáticos, elige un respaldo verificado y pulsa **Ejecutar simulacro**. También se puede ejecutar desde el servidor:

```powershell
cd backend/admin-django
python manage.py simular_recuperacion
# O: python manage.py simular_recuperacion --respaldo-id UUID
```

El botón exige `respaldos.gestionar`; `respaldos.ver` puede consultar los reportes. Cada ejecución guarda un JSON en `.local/hu59/reportes/` con fecha, duración, identificador de la copia, checksum, número de tablas, relaciones verificadas, filas de tablas clave, antigüedad del respaldo y resultado. La carpeta temporal de la instancia se elimina al terminar, incluso cuando falla una comprobación. El reporte no contiene contraseñas ni filas escolares.

## Comprobaciones

1. Archivo registrado de HU-57 con estado `VERIFICADO`, nombre esperado y SHA-256 igual al de la base. También compara el archivo `.sha256` si existe.
2. MySQL independiente con TCP desactivado y directorio de datos distinto; se comprueba `@@skip_networking` y `@@datadir` antes de restaurar.
3. Descompresión (y descifrado si se usó AES-256) en flujo hacia el cliente MySQL, sin dejar SQL en claro en disco. Fallos de gzip, OpenSSL o importación detienen el simulacro.
4. `CHECK TABLE` en todas las tablas, presencia y recuento de tablas esenciales, y comprobación de referencias huérfanas para todas las claves foráneas registradas en `information_schema`.

Para copias S3, el servidor debe conservar `RUPI_BACKUP_S3_ENDPOINT` y su token: el simulacro descarga por HTTPS y valida el SHA-256 antes de restaurar. Para SFTP se configura `RUPI_BACKUP_SFTP_GET_CMD` con marcadores `{origen}` y `{archivo}`; el comando se ejecuta sin shell y la descarga también se verifica. Estos dos destinos no estaban configurados en este equipo y no se probaron de extremo a extremo.

El éxito demuestra que **esa copia** se puede restaurar y consultar en el servidor de prueba; no prueba un cambio de tráfico de producción ni garantiza un punto de recuperación más reciente que la fecha del respaldo.

## Evidencia local, 1 de diciembre de 2026

Se restauró el respaldo verificado existente en una instancia MySQL 8.4 temporal sin TCP. Resultado `SUPERADO`: 101 tablas comprobadas, 174 relaciones verificadas, SHA-256 válido y 15.1 segundos de duración. Reporte: `.local/hu59/reportes/b8929c5b-a7a3-45de-913f-6ac96b22c0f6.json`. La copia tenía 443.7 horas de antigüedad, por lo que conviene generar un respaldo reciente antes de considerar cubierto un objetivo de recuperación de datos.

Pruebas: `python manage.py test operaciones.test_recuperacion operaciones.test_respaldos`. La prueba de archivo alterado comprueba que el sistema no inicia MySQL y guarda un reporte `FALLIDO`.

## Simulacro en máquina separada, 1 de diciembre de 2026

Se generó el respaldo HU-57 `f774c58c-60e8-4249-a908-4ea4238d5f4d` (`VERIFICADO`, 157 598 bytes). Su SHA-256 fue `cad07bc1e23df07bd91524a7017f2ea429a3855b4472b33b25aaf5ea1ce355ba`. El primer intento de generar la copia falló porque `mysqldump` no estaba en `PATH`; se corrigió para la ejecución indicando `RUPI_MYSQLDUMP_BIN` con la ruta instalada. Ese fallo quedó registrado por HU-57.

Se aprovisionó una VM Ubuntu 24.04 exclusiva para este ensayo en VirtualBox. El respaldo se entregó dentro de una ISO de solo lectura. La VM usó red para instalar MySQL 8.0.46 y, **antes de abrir el respaldo**, bajó su interfaz y comprobó que no quedaran rutas IP. La consola confirmó `HU59_NETWORK_OFF`, `HU59_CHECKSUM_OK`, `HU59_RESTORED` y `HU59_GUEST_REPORT` con estado `SUPERADO`, 106 tablas, 181 relaciones y cero rutas de red. Las filas clave restauradas fueron 15 cuentas, 30 versiones de ruta, 147 nodos, 39 respuestas y 3 registros de respaldo.

En un segundo arranque de la misma VM se instaló el backend administrativo y sus dependencias. Se volvió a cortar la red antes de consultar el MySQL restaurado. `python manage.py check` informó **0 problemas** y el ORM leyó 15 cuentas y 3 respaldos (`HU59_APP_REPORT`). El reporte consolidado está en `.local/hu59/reportes/91c6f06e-157c-4ec1-bf74-09d7add66507.json` y su evidencia sin filas escolares se conserva en [HU-59-evidencia-VM-2026-12-01.json](HU-59-evidencia-VM-2026-12-01.json); la tabla de simulacros de Administración identifica el entorno de la VM por separado del ensayo local. La VM temporal y sus medios con datos se retiraron tras guardar la evidencia.

Este ensayo prueba restauración e inicio de la capa administrativa en otra máquina virtual sin rutas de red durante las comprobaciones. La VM comparte el equipo físico con el servidor principal y el destino de HU-57 en este equipo es una carpeta local: aún se necesita una copia fuera del equipo para cubrir la pérdida completa de ese host. Tampoco se comprobó el cambio de tráfico de usuarios hacia el servidor recuperado.
