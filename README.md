# RUPI

RUPI es una plataforma web y móvil de aprendizaje para estudiantes de primaria (6 a 12 años) de colegios públicos del Perú. El gallito de las rocas (*Rupicola peruvianus*) guía a cada niño por rutas de aprendizaje en forma de mapa, alineadas con las unidades del Currículo Nacional (MINEDU) y con el contexto cultural peruano. Los docentes diseñan sus propias rutas y siguen el avance de su aula. Los administradores mantienen el catálogo curricular, las cuentas y la seguridad de la plataforma.

## Guías

| Quiero… | Dónde empezar |
|---|---|
| Ejecutar el proyecto en mi PC con Windows | [Desarrollo local en Windows](LEEME-LOCAL.md) |
| Ejecutar el proyecto en Linux | [Desarrollo local en Linux](LEEME-LOCAL-LINUX.md) |
| Conectarme a la base de datos compartida del equipo | [Base de datos compartida](docs/BASE-DE-DATOS-COMPARTIDA.md) |
| Saber qué historias de usuario están terminadas | [Estado de las historias de usuario](docs/ESTADO-HISTORIAS-DE-USUARIO.md) |
| Consultar las rutas de la API, reglas y pruebas | [API Spring Boot](backend/api-spring-boot/README.md) · [Administración Django](backend/admin-django/README.md) · [Servicio de IA](backend/service-ia/README.md) |
| Compilar la app Android | [App móvil](frontend/mobile-kotlin/README.md) |
| Entender el modelo de datos | [MySQL: modelo y propiedad de tablas](database/mysql/README.md) |
| Ejecutar las pruebas de la API con JMeter | [Pruebas funcionales y de carga](pruebas/jmeter/README.md) |
| Ubicar un archivo del código | [Mapa de código](docs/registro/MAPA-DE-CODIGO.md) |

## Funcionalidades

- **Estudiante (web y Android).**
  - Mapa interactivo de la ruta, agrupado por unidades MINEDU; retoma la última parada visitada.
  - Lecciones con preguntas y retroalimentación de Rupi.
  - Búsqueda y filtros de rutas por grado y materia; unirse a una ruta con el código de clase.
  - Descarga de unidades para estudiar sin conexión.
  - Repaso con cuestionarios, tarjetas de memoria y resúmenes visuales generados con IA.
  - Tutor IA con pistas según el nivel y lectura en voz alta.
  - Retos diarios con contexto peruano.
  - Gamificación: XP, medallas, rachas, tienda de accesorios para Rupi y tabla de logros del aula.
  - Meta diaria con avisos a la hora que elija el estudiante.
- **Docente (web).**
  - Autoría de roadmaps: crea rutas por grado y área, ordena las paradas arrastrando y adjunta PDF, PPT, enlaces y videos.
  - Publica o pausa cada ruta y la revisa en una «Vista de estudiante».
  - Calendario de unidades y evaluaciones con recordatorios automáticos.
  - Nivel de ayuda del tutor IA para su aula.
  - Reportes por roadmap: resultados y atención; calificaciones promedio con reglas configurables (escala AD/A/B/C, intento que cuenta, alerta y pesos); refuerzos diferenciados; exportación CSV.
- **Administración (web, Django).**
  - Altas, bajas y desbloqueo de cuentas; roles y permisos.
  - 2FA obligatorio para docentes y administradores.
  - Catálogo curricular MINEDU (grados, áreas, competencias, metas, estándares y periodos).
  - Moderación de la IA: reglas de lenguaje, filtro antiacoso, validación contra manipulación e historial de interacciones.
  - Monitoreo de salud y disponibilidad, alertas de caídas, respaldos automáticos y simulacro de recuperación.
- **Integraciones.**
  - Google Gemini para el tutor y los recursos de repaso. Todo pasa por las capas de moderación.
  - Catálogo de materiales oficiales del MINEDU.
  - Videos de YouTube elegidos por el docente.

## Arquitectura

La web usa React con Vite. El servidor de desarrollo de Vite reparte las llamadas por prefijo:

- `/api/v1/ia` → servicio de IA (FastAPI);
- `/api/admin` → Django;
- todo lo demás de `/api` → Spring Boot.

La app Android, escrita en Kotlin, consume directamente la API REST de Spring Boot. Spring Boot aplica las reglas de negocio del estudiante y del docente. Django administra identidad y currículo. Los dos comparten una base MySQL con **escritor único por dominio**:

- **Spring Boot** escribe `escuela_*`, `aprendizaje_*`, `evaluacion_*` y `gamificacion_*`;
- **Django** escribe `identidad_*` y `curriculo_*`.

El avance y los porcentajes nunca se guardan duplicados: se calculan al consultar.

```text
             ┌──────────── Web React (Vite, 5173) ─────────────┐
             │   /api/admin        /api            /api/v1/ia  │
             ▼                     ▼                     ▼
   Django REST (8082)   Spring Boot (8081)   FastAPI IA (8000) ──► Google Gemini
             │            ▲     │                     │
             │            │     │                     └─ moderación vía Django
             ▼            │     ▼
        ┌──── MySQL 8.4 (3307 local · TiDB compartido) ────┐
        └──────────────────────────────────────────────────┘
                          ▲
             App Android (Kotlin) ─── API REST de Spring Boot
```

| Carpeta | Módulo |
|---|---|
| [`frontend/web-react`](frontend/web-react) | Interfaz web del estudiante, del docente y de la administración |
| [`frontend/mobile-kotlin`](frontend/mobile-kotlin) | Aplicación Android del estudiante |
| [`backend/api-spring-boot`](backend/api-spring-boot) | API REST, lógica de negocio del aula y datos SQL |
| [`backend/admin-django`](backend/admin-django) | API de administración: identidad, currículo, moderación y operaciones |
| [`backend/service-ia`](backend/service-ia) | Servicio de IA del tutor y generación de recursos de repaso |
| [`database/mysql`](database/mysql) | Esquema, migraciones (V04 a V58), semillas y permisos por servicio |
| [`scripts`](scripts) | Arranque, verificación por historia, respaldos y monitoreo |
| [`pruebas/jmeter`](pruebas/jmeter) | Pruebas funcionales y de carga de la API |
| [`docs`](docs) | Historias de usuario, implementación, laboratorios y registro de cambios |

## Tecnologías y dependencias

| Capa | Tecnología | Dependencias principales |
|---|---|---|
| Web | React 19 · TypeScript 6 · Vite 8 | `axios`, `lucide-react` (íconos SVG), `@fontsource/nunito`; ESLint 10 con `react-hooks`; pruebas con `node --test` |
| API de negocio | Java 21 · Spring Boot 4.1 (Maven) | `spring-boot-starter-webmvc`, `spring-boot-starter-jdbc` (`NamedParameterJdbcTemplate`), `spring-security-crypto` (BCrypt), `mysql-connector-j`, OpenPDF 2.2 (guías PDF); JUnit 5 y Mockito |
| Administración | Python · Django 5.2 · Django REST Framework 3.16 | `PyMySQL`, `bcrypt` |
| Inteligencia artificial | Python · FastAPI · Uvicorn | `python-multipart`, `pypdf` y `python-docx` (extraer texto de los archivos del docente); Google Gemini (`gemini-flash-lite-latest`) por HTTP |
| Móvil | Kotlin 2.3 · Android SDK 36 (mínimo 26, Android 8.0) · JVM 17 | Vistas nativas construidas en Kotlin con arquitectura MVVM; AndroidX `activity-ktx` 1.13, `lifecycle-viewmodel/runtime-ktx` 2.11, `kotlinx-coroutines-android` 1.10 |
| Base de datos | MySQL 8.4 (portable en local); TiDB Cloud compatible con MySQL para el equipo | IDs UUID `CHAR(36)`, fechas UTC `DATETIME(6)`, migraciones SQL versionadas aplicadas en orden |
| Pruebas de API | Apache JMeter | 23 casos funcionales y carga escalada de 1k, 3k, 7k y 10k usuarios concurrentes |

## Desarrollo de la aplicación

El proyecto se construyó con **Scrum**, en el curso *Construcción y Pruebas de Software* (Tecsup).

- **Backlog:** 60 historias de usuario en 15 épicas. Las épicas se agrupan en plataforma web (1 a 5), plataforma móvil (6 a 10) y administración (11 a 15).
- **Orden de construcción:** primero el núcleo del estudiante (mapa, lecciones, regreso al punto exacto y unidades MINEDU). Después la autoría docente y la búsqueda, el calendario y los reportes, los recursos de IA y la app móvil, y al final la administración, la moderación y la seguridad.
- **Por cada historia:**
  1. Un documento en `docs/implementacion/` con criterios de aceptación y tareas.
  2. Una migración SQL cuando cambia el modelo.
  3. Pruebas automáticas y un script de verificación de punta a punta.
- **Estado actual:** 57 de las 60 historias completadas y 3 a medias; avance estimado del 98,8 %. Detalle en [Estado de las historias de usuario](docs/ESTADO-HISTORIAS-DE-USUARIO.md).

### Parámetros usados en el laboratorio de planificación

Laboratorio *SCRUM: Fase de Estimación y Planificación* (`GLAB-S06-2026-01`):

| Parámetro | Valor |
|---|---|
| Duración del sprint | 2 semanas |
| Equipo | 3 integrantes |
| Dedicación | 1 h diaria por integrante: 5 h por semana y 10 h por sprint (30 h de capacidad del equipo) |
| Técnica de estimación | Planning Poker, en puntos de historia (las estimadas: 3, 5 y 8 puntos) |
| Prioridades | Muy alta, Alta y Media |
| Primer sprint | Épica 1: historias 1 a 4 (mapa interactivo, iniciar lección, regresar al punto exacto, ruta por unidades MINEDU); historia 1 estimada en 5 puntos |
| Tareas del primer sprint | Prototipo en Figma, componente React del mapa, endpoints de progreso y de lección, persistencia de la última parada y modelo de unidades MINEDU, con horas estimadas por tarea |
| Definición de terminado | Criterios de aceptación cumplidos y verificados contra la API, MySQL y la web reales |

### Parámetros de ejecución

| Servicio | Puerto local | Variables principales (en `.local/env.sh`, nunca en el repositorio) |
|---|---|---|
| Web (Vite) | 5173 | Proxy hacia los tres servicios |
| Spring Boot | 8081 | `RUPI_DB_URL`, `RUPI_DB_USERNAME`, `RUPI_DB_PASSWORD`, `RUPI_TUTOR_IA_URL`, `RUPI_ADMIN_URL`, `RUPI_MONITOR_TOKEN`, `RUPI_AI_PROVIDER`, `RUPI_AI_MODEL`, `RUPI_AI_KEY` |
| Django | 8082 | `RUPI_ADMIN_DB_*`, `RUPI_ADMIN_SECRET_KEY`, `RUPI_EMAIL_*`, `RUPI_ALERTA_*`, `RUPI_BACKUP_*` |
| Servicio IA | 8000 | `GEMINI_API_KEY`, `RUPI_MONITOR_TOKEN` |
| MySQL | 3307 | Base `rupi`, un usuario por servicio con permisos según su dominio |

Para levantar todo de una vez: `./iniciar-rupi.sh` (Linux) o `Iniciar-Rupi.cmd` (Windows). Para detenerlo: `./detener-rupi.sh` o `Detener-Rupi.ps1`. Los scripts de PowerShell funcionan con Windows PowerShell 5.1 y con PowerShell 7.

### Verificación

```bash
# Web
cd frontend/web-react && npm run lint && npm run build && npm test
# API Spring Boot
mvn -f backend/api-spring-boot/pom.xml test
# Administración Django
cd backend/admin-django && python manage.py test
# Android
cd frontend/mobile-kotlin && ./gradlew assembleDebug
```

## Diseño y accesibilidad

- **Identidad peruana:** gallito de las rocas, geografía andina y materiales escolares.
- **Paleta:** verde bosque `#173e30`, verde hoja `#31724b`, naranja Rupi `#f95738`, amarillo maíz `#ffd26a` y azul cielo `#246a91`.
- **Botones:** con volumen y respuesta táctil.
- **Accesibilidad para niños:** áreas táctiles de al menos 48 × 48 px, contraste WCAG AA y foco visible con teclado.

<<<<<<< HEAD
## Privacidad

RUPI está pensada para menores de edad y sigue la Ley N.° 29733 de Protección de Datos Personales:

- no tiene pagos ni publicidad;
- las conversaciones con la IA pasan por filtros de moderación y quedan auditadas;
- las cuentas con privilegios usan 2FA;
- las claves y los tokens viven solo en variables de entorno locales.

## Laboratorios

- [Laboratorio 13 aplicado a RUPI](docs/LABORATORIO-13-RUPI.md): requisitos, reglas, arquitectura y rutas.
- [Laboratorio 14](docs/LABORATORIO-14-RUPI.md): componentes, materiales educativos, servicio externo y guía de exposición.
- [Plan de implementación por historias](docs/implementacion/README.md).
=======
[Componentes, materiales educativos, práctica de pedidos y guía de exposición](docs/LABORATORIO-14-RUPI.md). Incluye rutas, migraciones, comandos y descripción del servicio externo de Rupi.

---

## Despliegue en Entorno Local

### Requisitos previos
- **Java 21** y **Maven** (para `backend/api-spring-boot`)
- **Node.js 20+** y **npm** (para `frontend/web-react`)
- **Python 3.11+** (para `backend/service-ia` y `backend/admin-django`)
- **MySQL 8.x** en el puerto `3306` con la base de datos `rupi`

### 1. Variables de entorno locales
Configura `.local/env.ps1` (o exporta en tu shell) con:
- `RUPI_DB_URL=jdbc:mysql://127.0.0.1:3306/rupi?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC`
- `RUPI_DB_USERNAME=rupi` / `RUPI_DB_PASSWORD=<tu_clave>`
- `GEMINI_API_KEY=<tu_api_key>` (para el servicio de IA)
- `RUPI_MONITOR_TOKEN=<token_local>`

### 2. Levantar los servicios en local
1. **Backend Principal (Spring Boot — puerto `8081`)**:
   ```bash
   cd backend/api-spring-boot
   mvn package -DskipTests
   java -jar target/rupi-api-0.1.0-SNAPSHOT.jar
   ```
   *(En Windows también puedes usar `scripts/Iniciar-Backend-Daemon.ps1`.)*
2. **Servicio de IA (FastAPI — puerto `8000`)**:
   ```bash
   cd backend/service-ia
   pip install -r requirements.txt
   uvicorn main:app --host 127.0.0.1 --port 8000
   ```
3. **Administración (Django — puerto `8082`)**:
   ```bash
   cd backend/admin-django
   python manage.py runserver 127.0.0.1:8082 --noreload
   ```
4. **Frontend Web (React + Vite — puerto `5173`)**:
   ```bash
   cd frontend/web-react
   npm install
   npm run dev -- --host 127.0.0.1 --port 5173
   ```

---

## Despliegue en Entorno Real (Producción)

En un entorno productivo, cada módulo se despliega de forma desacoplada detrás de un **Reverse Proxy / Balanceador HTTPS** (Nginx, Caddy o Cloud Load Balancer):

| Componente | Tecnología de Producción | Cómo se declara y despliega |
| :--- | :--- | :--- |
| **Frontend Web** | React 19 + Vite (estático) | Se compila con `npm run build` (`dist/`) y se sirve desde un **CDN** o **Nginx** con fallback SPA (`try_files $uri /index.html`) y proxy `/api/*` hacia los backends. |
| **API Principal** | Java 21 + Spring Boot JAR | Se ejecuta como servicio `systemd` o contenedor Docker (`eclipse-temurin:21-jre`) en puerto interno `8081`, con volumen persistente o almacenamiento S3/R2 para `uploads/materials/` (`rupi.storage.materials-path`). |
| **Servicio de IA** | Python + FastAPI + Uvicorn/Gunicorn | Se ejecuta con `gunicorn -k uvicorn.workers.UvicornWorker -w 2 main:app` en red privada (`8000`), consumido internamente por Spring Boot y el proxy `/api/v1/ia/*`. |
| **Panel Administrativo** | Python + Django + Gunicorn | Se sirve con `gunicorn` detrás de Nginx (`8082`), usando `DEBUG=False`, `ALLOWED_HOSTS` restringido y archivos estáticos recolectados con `collectstatic`. |
| **Base de Datos** | MySQL 8.4 / TiDB Cloud | Instancia administrada con **TLS obligatorio**, pool de conexiones (`HikariCP`), respaldos automáticos y credenciales inyectadas por secretos del entorno. |

### Variables de entorno requeridas en producción
- **Spring Boot**: `RUPI_DB_URL`, `RUPI_DB_USERNAME`, `RUPI_DB_PASSWORD`, `RUPI_MONITOR_TOKEN`, `RUPI_TUTOR_IA_URL`, `RUPI_ADMIN_URL`, `RUPI_STORAGE_MATERIALS_PATH` (hasta 20 MB por archivo en `spring.servlet.multipart`).
- **Servicio IA**: `GEMINI_API_KEY`, `RUPI_MONITOR_TOKEN`.
- **Django Admin**: `DJANGO_SECRET_KEY`, `DJANGO_DEBUG=False`, `RUPI_ADMIN_DB_*`.
- **Seguridad**: TLS/HTTPS obligatorio en el dominio público, cookies `HttpOnly` + `Secure` + `SameSite`, y secretos nunca versionados en Git.
