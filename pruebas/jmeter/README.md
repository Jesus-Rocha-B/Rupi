# Pruebas de la API de Rupi con Apache JMeter

Plan de pruebas de JMeter 5.6.3 para la API de Spring Boot (`http://localhost:8081`). JMeter prueba la aplicación
desde fuera, por HTTP, como lo hacen la web y el celular. No reemplaza a las pruebas unitarias del código: esas siguen
siendo JUnit en Spring Boot y Android y `node --test` en la web.

| Archivo | Para qué sirve |
|---|---|
| `rupi-api.jmx` | Plan de pruebas. Se abre en la interfaz de JMeter para verlo o editarlo. |
| `usuarios.csv` | Cuentas de estudiante para la prueba de carga (una por usuario virtual). |
| `ejecutar-pruebas.sh` | Lo ejecuta en Linux o macOS y muestra el resumen. |
| `Ejecutar-Pruebas.ps1` | Lo mismo en Windows PowerShell 5.1 o PowerShell 7. |
| `resultados/` | Se crea al ejecutar (no se sube al repositorio): `resultados.jtl`, `jmeter.log` y `reporte-html/`. |

## Requisitos

1. Rupi corriendo: como mínimo MySQL y Spring Boot (`bash iniciar-rupi.sh` o `Iniciar-Rupi.ps1`).
2. Java 17 o superior.
3. [Apache JMeter 5.6.3](https://jmeter.apache.org/download_jmeter.cgi), descomprimido. Los scripts lo buscan en
   `JMETER_HOME`, en `~/apache-jmeter-5.6.3`, en `C:\apache-jmeter-5.6.3` (Windows) o en el `PATH`.

## Ejecutar

```bash
bash pruebas/jmeter/ejecutar-pruebas.sh
USUARIOS=5 VUELTAS=50 MAX_MS=1500 bash pruebas/jmeter/ejecutar-pruebas.sh
```

```powershell
./pruebas/jmeter/Ejecutar-Pruebas.ps1
./pruebas/jmeter/Ejecutar-Pruebas.ps1 -Usuarios 5 -Vueltas 50 -MaxMs 1500
```

Al terminar se muestra cada caso con `[PASS]` o `[FAIL]`, los tiempos de la prueba de carga y la ruta del reporte
HTML de JMeter. El script termina con código 1 si algo falla.

También se puede abrir `rupi-api.jmx` en la interfaz de JMeter (`jmeter -t pruebas/jmeter/rupi-api.jmx`) y
ejecutarlo con el botón verde.

## Qué se prueba

### 01 · Pruebas funcionales (1 usuario, en orden)

Cada caso comprueba el código HTTP y, cuando corresponde, el contenido JSON de la respuesta.

| Caso | Petición | Se espera |
|---|---|---|
| CP-01 | `GET /student/dashboard/summary` sin sesión | 401 |
| CP-02 | `POST /auth/login` con un usuario que no existe | 401 |
| CP-03 | `POST /auth/login` con la cuenta de prueba | 200, `username` y `role = ESTUDIANTE` |
| CP-04 | `GET /auth/session` | 200, la misma cuenta (la cookie de sesión funciona) |
| CP-05 | `GET /student/dashboard/summary` | 200, nombre y grado del estudiante |
| CP-06 | `GET /student/experience` | 200, `totalXp` |
| CP-07 | `GET /student/streak` | 200, `days` y `localDate` |
| CP-08 | `GET /student/badges` | 200 |
| CP-09 | `GET /student/leaderboard` | 200, `entries` y `myRank` |
| CP-10 | `GET /student/accessories` | 200, XP y lista de accesorios |
| CP-11 | `GET /student/accessories/equipped` | 200 |
| CP-12 | `GET /student/daily-challenge` | 200, `title` y `date` |
| CP-13 | `GET /student/daily-goal` | 200, `today.targetLessons` |
| CP-14 | `GET /student/learning-routes` | 200, `items` |
| CP-15 | `GET /student/learning-routes/official` | 200, al menos una ruta oficial |
| CP-16 | `GET /student/events` | 200, aparece `reto-de-los-incas` |
| CP-17 | `GET /student/events/reto-de-los-incas` | 200, preguntas con opciones y **sin** revelar la respuesta correcta |
| CP-18 | `GET /student/events/evento-que-no-existe` | 404 |
| CP-19 | `POST /student/events/reto-de-los-incas/intentos` sin respuestas | 409 |
| CP-20 | `GET /student/notifications` | 200, `items` |
| CP-21 | `GET /teacher/session` con sesión de estudiante | 403 |
| CP-22 | `POST /auth/logout` | 204 |
| CP-23 | `GET /auth/session` después de salir | 401 |

Todas las rutas empiezan con `/api/v1`. Ningún caso cambia datos: solo lee, y los dos `POST` que escriben
(CP-19 y el login) son rechazados o solo abren sesión.

### 02 · Prueba de carga

Por defecto, 5 usuarios virtuales entran en 5 segundos y cada uno repite 20 veces la lectura de: resumen del panel,
rutas, meta diaria, tabla de aula, armario y eventos, con pausas de 300 a 800 ms. Son unas 600 peticiones. Cada
respuesta debe ser 200 y llegar en menos de `MAX_MS` (2000 ms por defecto).

Rupi permite **una sola sesión por cuenta** (HU-43): si dos usuarios virtuales usaran la misma cuenta, el segundo
login cerraría la sesión del primero. Por eso cada usuario virtual toma una cuenta distinta de `usuarios.csv`, y
no se pueden pedir más usuarios virtuales que cuentas. Para más carga, agrega cuentas de prueba al CSV o sube las
vueltas.

## Parámetros

| Bash | PowerShell | JMeter (`-J`) | Por defecto |
|---|---|---|---|
| `API_HOST` | `-ApiHost` | `host` | `localhost` |
| `PUERTO` | `-Puerto` | `port` | `8081` |
| `ORIGEN` | `-Origen` | `origin` | `http://localhost:5173` |
| `USUARIO` / `CLAVE` | `-Usuario` / `-Clave` | `usuario` / `clave` | `estudiante.demo` / `123456` |
| `USUARIOS` | `-Usuarios` | `usuarios` | `5` |
| `RAMPA` (s) | `-Rampa` | `rampa` | `5` |
| `VUELTAS` | `-Vueltas` | `vueltas` | `20` |
| `MAX_MS` | `-MaxMs` | `maxms` | `2000` |

## Tener en cuenta

- Las pruebas inician sesión con las cuentas de `usuarios.csv`: si alguna está abierta en la web o en el celular,
  esa sesión se cierra (HU-43).
- CP-02 registra un intento fallido desde tu equipo. Rupi bloquea un equipo después de 20 fallos en 5 minutos, así
  que no hay problema con ejecutar el plan varias veces seguidas.
- Son cuentas y contraseñas de desarrollo local. No uses cuentas reales en `usuarios.csv`.

## Resultado de referencia (local, 3 de diciembre de 2026)

Funcionales: 23 de 23 aprobadas. Carga: 605 peticiones con 0 errores; las lecturas respondieron en promedio entre
3 y 8 ms (máximo 16 ms) y el login en unos 130 ms.
