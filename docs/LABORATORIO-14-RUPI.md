# Laboratorio 14 aplicado a Rupi

## Resultado y alcance

Se implementaron las dos partes: cafetería académica con catálogo, pedidos y pago simulado, y materiales educativos integrados en la consola de Rupi. El pago simulado no realiza cobros. Rupi no incorpora ventas: la cabecera Material agrupa ActividadMaterial y pertenece a CategoriaMaterial.

Integrantes: Dario Maza, Sheila Aguirre y Jose Contreras.

## Dónde encontrarlo

- Rupi: `/admin` > Catálogo MINEDU > Materiales educativos.
- Práctica (solo servidor Vite de desarrollo): `/practica/lab14`.
- Pantallas: `frontend/web-react/src/pages/MaterialesPage.tsx`, `CafeteriaLab14Page.tsx`.
- API real: `backend/admin-django/materiales/{models,serializers,api_views,urls}.py`.
- Práctica: `labs/semana14/{catalogo,pedidos,config}`.
- Migración compartida: `database/mysql/migrations/V49__materiales_educativos_lab14.sql`.
- Pruebas aisladas: `backend/admin-django/materiales/tests.py` y `labs/semana14/pedidos/tests.py`.

## Arquitectura y decisiones

React llama al servicio HTTP; el router selecciona el ModelViewSet, el serializer valida y el ORM guarda. Materiales reutiliza el cliente Fetch seguro de la consola (sesión, origen, timeout y control de rutas). La cafetería demuestra Axios y CORS expresamente. No se sustituye el transporte existente de Rupi.

Django es el único escritor de las tablas nuevas `curriculo_material*`. Los identificadores de Rupi son UUID y los tiempos usan DateTimeField con USE_TZ. CategoriaMaterial -> Material usa PROTECT para evitar categorías huérfanas. Material -> ActividadMaterial usa CASCADE porque el detalle pertenece a su cabecera. Las correcciones y eliminaciones solo se permiten en BORRADOR. Los permisos `curriculo.ver` y `curriculo.gestionar` y el origen se validan en servidor.

La migración SQL se aplica en MySQL/TiDB mediante el procedimiento de despliegue del equipo. No se deben ejecutar migraciones Django sobre las tablas compartidas: siguen `managed=False` y MIGRATION_MODULES del proyecto. `materiales.test_settings` activa modelos gestionados y una SQLite aislada exclusivamente para probar las migraciones Django exigidas por el ejercicio. V49 se aplicó a MySQL local, puerto 3307; no a la instancia compartida del equipo.

## Ejecutar la cafetería académica

Desde la raíz, en PowerShell:

```powershell
$py = (Resolve-Path 'backend/admin-django/.venv/Scripts/python.exe').Path
& $py -m pip install -r labs/semana14/requirements.txt
Set-Location labs/semana14
& $py manage.py migrate
& $py manage.py sembrar_lab14
& $py manage.py runserver 127.0.0.1:8014
```

En otra terminal, desde `frontend/web-react`: `npm run dev`. Abrir `/practica/lab14` en el puerto anunciado por Vite. Esta práctica es local y sin autenticación, usa únicamente datos académicos, y no debe exponerse a Internet. La página queda excluida del enrutamiento de producción por `import.meta.env.DEV`.

## Ejecutar materiales en Rupi

1. Aplicar V49 en la base destinada al entorno; configurar las variables de conexión habituales del administrador. No copiar la SQLite de pruebas a producción.
2. Desde `backend/admin-django`, usar `.venv/Scripts/python.exe manage.py check` y arrancar Django en el puerto del proxy (8082 normalmente).
3. Desde `frontend/web-react`, ejecutar `npm run dev`.
4. Ingresar con una cuenta autorizada y abrir Catálogo MINEDU > Materiales educativos. Crear categoría y material con al menos una actividad.

La demostración de esta entrega usa puertos independientes 8084 y 5174 (`npm run dev -- --config vite.lab14.config.ts`) y MySQL local 3307. La configuración `.local/lab14_settings.py` y la sesión temporal no se versionan. La cuenta de evidencia `lab14.exposicion` es solo local, con permisos curriculares; no se distribuyen contraseñas ni tokens. La sesión de captura no equivale a una sesión iniciada en el navegador personal del usuario.

## Rutas y operaciones

| Recurso | Ruta | Operaciones |
|---|---|---|
| Materiales | `/api/admin/v1/curriculo/materiales` | GET lista, POST crea |
| Detalle | `/api/admin/v1/curriculo/materiales/{uuid}` | GET, PUT, PATCH, DELETE (solo borrador) |
| Búsqueda | `/api/admin/v1/curriculo/materiales?search=semillas` | GET |
| Categorías | `/api/admin/v1/curriculo/categorias-material` | CRUD con detalle por UUID |
| Productos práctica | `http://127.0.0.1:8014/api/productos/` | CRUD y `?search=` |
| Pedido práctica | `http://127.0.0.1:8014/api/pedidos/` | POST |
| Pago simulado | `http://127.0.0.1:8014/api/pedidos/{id}/pago-simulado/` | POST |

El detalle de materiales se navega mediante estado local dentro de `/admin`, alternativa expresamente permitida por el ejercicio 12. La consulta de detalle sí tiene su endpoint por UUID. La API de práctica incluye raíz navegable DefaultRouter en `/api/`; la consola real mantiene respuestas JSON y autenticación.

## Reglas verificadas

Título de al menos 5 caracteres, descripción de al menos 10, de 1 a 100 actividades con orden no repetido y consignas de 10 a 1000 caracteres. Cabecera y detalle se guardan bajo `transaction.atomic`; si falla el detalle, se revierte la cabecera. La búsqueda se ejecuta con SearchFilter. Los publicados no se modifican ni borran; la categoría en uso queda protegida.

En la cafetería: Decimal para dinero, precio leído de la base (no del navegador), suma de cantidades repetidas, bloqueo de productos y descuento condicional con F(). Si falta stock, 400 sin cambios. El pago simulado obtiene el total del pedido, lo marca PAGADO y conserva un único Pago; repetirlo devuelve 200 sin duplicarlo.

## Servicio externo y pago electrónico

Rupi no incluye cobros. El servicio externo pertinente es el tutor/moderación de IA: se invoca desde el backend al procesar una interacción educativa; se envía el mínimo texto y contexto necesario, se aplica timeout y se conserva el estado técnico/auditoría. No enviar contraseñas, cookies de sesión ni secretos de conexión. No se añadió un proveedor nuevo en este laboratorio.

En una tienda futura, Django crea PENDIENTE y calcula el total, solicita a la pasarela una intención con importe, moneda e identificador del pedido, y el cliente completa el pago con el proveedor. Django verifica la confirmación firmada, importe y referencia antes de marcar PAGADO. Luego podría pasar a ENTREGADO o CANCELADO según las reglas. Se guardan identificador del proveedor, monto, moneda, estado y fecha; nunca PAN completo, CVV, PIN ni claves bancarias. Una notificación repetida no debe duplicar pagos. La integración real se reserva a la semana 16; el simulador de S14 no es una pasarela.

## Verificación reproducible

```powershell
# Desde backend/admin-django
.venv/Scripts/python.exe manage.py check
.venv/Scripts/python.exe manage.py makemigrations materiales --settings=materiales.test_settings
.venv/Scripts/python.exe manage.py migrate --settings=materiales.test_settings
.venv/Scripts/python.exe manage.py test materiales --settings=materiales.test_settings -v 2
# Desde labs/semana14
../../backend/admin-django/.venv/Scripts/python.exe manage.py test pedidos -v 2
# Desde frontend/web-react
npm run lint
npm run build
```

Resultados: 6 pruebas de materiales y 6 de pedidos aprobadas; check sin incidencias; lint correcto y build correcto con advertencia de bundle mayor que 500 kB. El navegador verificó GET 200, POST 201, PATCH 200, DELETE 204 y pago simulado 201. Se verificaron HTTP 400 (título, precio y stock) y 401 sin sesión. SQLite valida el comportamiento aislado; no demuestra por sí sola concurrencia MySQL bajo carga. Los resultados y capturas están en `docs/lab14-evidencias/`.

## Guion de cinco minutos

| Tiempo | Mostrar | Explicación |
|---|---|---|
| 0:00 a 0:40 | Materiales educativos | Implementamos modelos, rutas, controlador y pantalla sobre una entidad educativa real. |
| 0:40 a 1:30 | models.py | Categoría protege materiales; Material agrupa actividades. ForeignKey relaciona tablas. |
| 1:30 a 2:20 | serializer y ViewSet | validate_titulo rechaza datos inválidos; ModelViewSet publica CRUD; SearchFilter busca. |
| 2:20 a 3:20 | Buscar, ver detalle y guardar borrador | React hace HTTP, muestra carga/error y actualiza sin recargar. Network permite verificar 200/201. |
| 3:20 a 4:20 | Cafetería y crear_pedido | El servidor calcula total y descuenta stock con F dentro de una transacción. El pago es simulado. |
| 4:20 a 5:00 | Pruebas y servicio externo | Probamos stock insuficiente y rollback. Rupi no cobra; su servicio externo es IA. |

Frase final: React muestra y solicita; Django valida y decide; la base conserva los datos; una transacción evita operaciones incompletas.
