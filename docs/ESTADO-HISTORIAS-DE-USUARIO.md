# Estado de las historias de usuario · RUPI

Revisión: 3 de diciembre de 2026 · rama `main` (`d93029b`).

Este documento compara las **60 historias de usuario** del backlog del laboratorio *SCRUM: Fase de Estimación y Planificación* (`GLAB-S06-2026-01`, Construcción y Pruebas de Software, Tecsup) con lo que existe en el repositorio. Se revisaron:

- la documentación de cada historia en [`docs/implementacion/`](implementacion/) y en `docs/HU-5x-*.md`;
- el código de la web React, la API Spring Boot, la administración Django, el servicio de IA (FastAPI) y la app Android;
- las pruebas automáticas.

## Cómo leer el estado

| Estado | Significado |
|---|---|
| ✅ **Completada** | Hace lo que pide la historia y tiene código y pruebas en el repositorio. |
| 🟡 **A medias (N %)** | Una parte funciona; la columna «Avance» dice qué se hizo y qué falta. |
| ❌ **No cumplida** | No hay implementación que responda a la historia. |

El porcentaje de las historias a medias es una estimación por tareas del Sprint Backlog: qué parte de sus tareas está hecha y verificada.

## Resumen

| Estado | Historias | Cantidad |
|---|---|---|
| ✅ Completada | 1–18, 20–40, 42–46, 48–60 | 57 |
| 🟡 A medias | 19 (60 %), 41 (85 %), 47 (85 %) | 3 |
| ❌ No cumplida | — | 0 |

**Avance global del backlog:** (57 × 100 + 60 + 85 + 85) ÷ 60 ≈ **98,8 %**.

Las historias 34 y 35 del backlog tienen el mismo texto. Se tomaron como una sola necesidad: la 34 se resolvió en la web y la 35 en Android.

### Diferencia de numeración entre el backlog y el repositorio

Del 1 al 4 y del 9 al 60, el número del backlog coincide con el archivo `HU-xx` del repositorio. Del 5 al 8 hay dos series:

- `HU-05-autoria-roadmaps-docente.md`, `HU-06-reorganizar-secuencia-aprendizaje.md`, etc. corresponden al backlog (autoría docente);
- `HU-05-completar-actividad-gamificacion.md`, `HU-06-preguntas-retroalimentacion-leccion.md`, `HU-07-insignias-resumen-formativo.md` y `HU-08-culminacion-ruta-diploma.md` son mejoras de gamificación hechas antes y no son historias del backlog.

## Plataforma web

### Épica 1 · Ruta de aprendizaje (roadmap) del estudiante

| N.º | Historia | Estado | Avance y evidencia |
|---|---|---|---|
| 1 | Ver la ruta como mapa interactivo con mi avance | ✅ Completada | Mapa con datos reales por inscripción, estados de cada parada, carga, error y estado vacío. [HU-01](implementacion/HU-01-mapa-interactivo.md), `Verificar-HU01.ps1`. |
| 2 | Hacer clic en un nivel para iniciar la lección | ✅ Completada | Abre la actividad, la marca `EN_CURSO` y bloquea las paradas futuras. [HU-02](implementacion/HU-02-hacer-clic-nivel.md). |
| 3 | Regresar al punto exacto donde cerré sesión | ✅ Completada | Guarda la última parada visitada y reabre el mapa (y la lección) en ese punto; cada parada tiene su URL. [HU-03](implementacion/HU-03-regresar-punto-exacto.md). |
| 4 | Ver la ruta según las unidades del MINEDU | ✅ Completada | Paradas agrupadas por unidad curricular del catálogo CNEB. Algunas rutas de demostración usan unidades `DEMO-*`. [HU-04](implementacion/HU-04-ruta-por-unidades.md). |

### Épica 2 · Autoría curricular y materiales del docente

| N.º | Historia | Estado | Avance y evidencia |
|---|---|---|---|
| 5 | Herramienta de autoría para diseñar roadmaps propios | ✅ Completada | Panel docente: crear ruta por grado y área, paradas, preguntas, portada, paisaje y vista de estudiante con URL propia. [HU-05](implementacion/HU-05-autoria-roadmaps-docente.md). |
| 6 | Arrastrar y soltar módulos para reordenar la secuencia | ✅ Completada | Reordenamiento con arrastrar y soltar y con teclado. [HU-06](implementacion/HU-06-reorganizar-secuencia-aprendizaje.md), `Verificar-HU06-Reordenamiento.ps1`. |
| 7 | Subir PDF, PPT y enlaces y vincularlos a una parada | ✅ Completada | Subida segura (hasta 100 MB), enlaces `http(s)` validados y videos de YouTube elegidos por el docente. |
| 8 | Publicar o pausar la visibilidad de una ruta | ✅ Completada | Interruptor en el panel: el alumno pierde y recupera el acceso al instante. |

### Épica 3 · Búsqueda, selección y descarga de rutas

| N.º | Historia | Estado | Avance y evidencia |
|---|---|---|---|
| 9 | Barra de búsqueda de roadmaps por materia | ✅ Completada | Búsqueda con autocompletado e índice de texto completo. [HU-09](implementacion/HU-09-busqueda-roadmaps-alternativos.md). |
| 10 | Filtros por grado escolar | ✅ Completada | Filtros por grado y materia sincronizados con la URL. [HU-10](implementacion/HU-10-filtros-avanzados-grados-materias.md). |
| 11 | Unirse a un roadmap con código del profesor | ✅ Completada | Código de clase con vigencia; los roadmaps de comunidad exigen código salvo al dueño. [HU-11](implementacion/HU-11-unirse-roadmap-codigo-clase.md). |
| 12 | Descargar materiales y ejercicios para estudiar sin conexión | ✅ Completada | ZIP por unidad con guía PDF, materiales y ejercicios; biblioteca MINEDU por grado. En Android, «Mis descargas». [HU-12](implementacion/HU-12-descarga-unidad-sin-conexion.md). |

### Épica 4 · Calendarización escolar

| N.º | Historia | Estado | Avance y evidencia |
|---|---|---|---|
| 13 | Calendarizar unidades y fechas de evaluación | ✅ Completada | Calendario por aula y ruta; el alumno lo ve junto al mapa. [HU-13](implementacion/HU-13-calendarizacion.md). |
| 14 | Recordatorios automáticos de evaluaciones | ✅ Completada | Aviso a cada alumno 24 h antes, sin duplicados, revisado cada minuto por el servidor. [HU-14](implementacion/HU-14-recordatorios-automaticos.md). |
| 15 | Configurar el nivel de ayuda del tutor IA por aula | ✅ Completada | Pistas guiadas o explicación directa por aula. [HU-15](implementacion/HU-15-nivel-tutor-ia-aula.md). Observación: el servicio de IA todavía recibe el modo desde la web en lugar de leerlo con la sesión. |
| 16 | Vincular actividades complementarias MINEDU donde hay bajo rendimiento | ✅ Completada | Refuerzo del catálogo MINEDU cuando la parada tiene menos aciertos que la regla del aula. [HU-16](implementacion/HU-16-refuerzo-dinamico.md). |

### Épica 5 · Analítica y reportes del aula

| N.º | Historia | Estado | Avance y evidencia |
|---|---|---|---|
| 17 | Consultar reportes de resultados | ✅ Completada | Pestaña «Resultados y atención» por unidad, con CSV. Cada pestaña tiene su URL (`/panel-docente/<roadmap>/reportes`). [HU-17](implementacion/HU-17-reportes-resultados.md). |
| 18 | Tabla de calificaciones promedio por unidad MINEDU | ✅ Completada | Tabla sobre 20 con letra AD, A, B o C, detalle por actividad y CSV. Desde el 3/12/2026, el docente configura por aula la escala, el intento que cuenta, la alerta y el peso de las actividades (migración V57). [HU-18](implementacion/HU-18-calificaciones-promedio.md). |
| 19 | Filtrar resultados por estudiante individual | 🟡 A medias · **60 %** | **Hecho:** la API (`/student-overview`), el resumen por estudiante y la exportación individual funcionan y tienen pruebas. **Falta:** el 3/12/2026 se quitó el buscador de estudiante de la interfaz para que los reportes no se vieran saturados. Falta un acceso más simple, por ejemplo «Ver estudiante» en cada fila. [HU-19](implementacion/HU-19-filtro-estudiante.md). |
| 20 | Asignar tareas de refuerzo diferenciadas | ✅ Completada | Tabla «Necesitan refuerzo» con «Preparar tarea», asignación con material MINEDU y seguimiento de tareas. [HU-20](implementacion/HU-20-refuerzos-diferenciados.md). |

## Plataforma móvil y recursos de repaso

### Épica 6 · Recursos didácticos de repaso por IA

| N.º | Historia | Estado | Avance y evidencia |
|---|---|---|---|
| 21 | Cuestionarios cortos generados por IA | ✅ Completada | Generados con Google Gemini y revisados por el docente; en web y Android. Verificado con IA real el 1/12/2026. [HU-21](implementacion/HU-21-cuestionarios-ia.md). |
| 22 | Tarjetas de memoria con gestos (swipe) | ✅ Completada | Giro y deslizamiento táctil en web y Android; el docente crea tarjetas revisadas. [HU-22](implementacion/HU-22-tarjetas-memoria.md). |
| 23 | Infografías y resúmenes visuales por IA | ✅ Completada | Resúmenes visuales con revisión docente. Verificado con IA real. [HU-23](implementacion/HU-23-resumenes-visuales.md). |
| 24 | Recursos adaptados a la pantalla táctil | ✅ Completada | Controles de 48 px o más, sin desplazamiento lateral a 375 px. [HU-24](implementacion/HU-24-pantalla-tactil.md). |

### Épica 7 · Alertas y notificaciones

| N.º | Historia | Estado | Avance y evidencia |
|---|---|---|---|
| 25 | Alertas y notificaciones personalizadas | ✅ Completada | Meta diaria, recordatorios y horas de descanso por cuenta; notificaciones del sistema en Android (`StudyAlerts.kt`). [HU-25](implementacion/HU-25-avisos-personalizados.md). |
| 26 | Configurar la hora exacta del recordatorio diario | ✅ Completada | Selector de hora «Hora del recordatorio» en Android y en el perfil web (hora de Perú). Sin documento propio: forma parte de [HU-25](implementacion/HU-25-avisos-personalizados.md). |
| 27 | Aviso motivacional antes de perder la racha | ✅ Completada | [HU-27](implementacion/HU-27-aviso-racha.md). |
| 28 | Alertas cuando el profesor publica materiales o fechas de examen | ✅ Completada | [HU-28](implementacion/HU-28-avisos-del-docente.md). |

### Épica 8 · Gamificación, medallas y rachas

| N.º | Historia | Estado | Avance y evidencia |
|---|---|---|---|
| 29 | Puntos de experiencia y medallas | ✅ Completada | +50 XP por parada, insignias y Gran Gallito de Oro; Android muestra XP e insignias. [HU-29](implementacion/HU-29-experiencia-medallas.md) (su sección «Pendiente» sobre Android ya está resuelta). |
| 30 | Contador de racha junto al avatar de Rupi | ✅ Completada | Web y Android. [HU-30](implementacion/HU-30-contador-racha.md) (su «Pendiente» sobre Android ya está resuelto). |
| 31 | Desbloquear accesorios para la mascota | ✅ Completada | Tienda y armario de Rupi con XP (`RupiAccessoriesService`, `WardrobeScreen.kt`, `RupiCustomizerModal`). |
| 32 | Tabla de logros del aula | ✅ Completada | Clasificación del aula por XP o racha, con privacidad (V28); web y Android (`LeaderboardBoard.kt`). |

### Épica 9 · Resumen rápido y avance diario

| N.º | Historia | Estado | Avance y evidencia |
|---|---|---|---|
| 33 | Panel inicial con el recuento de lecciones completadas | ✅ Completada | `DashboardSummaryService`; rutas y paradas completadas en el inicio y en «Completadas» de Android. |
| 34 | Indicador gráfico de la meta del día (web) | ✅ Completada | Anillo de meta diaria (`DailyGoalRing`), mismo cálculo en el servidor. |
| 35 | Indicador gráfico de la meta del día (Android) | ✅ Completada | [HU-35](implementacion/HU-35-indicador-meta-movil.md). |
| 36 | Comparación del puntaje de hoy con el de ayer | ✅ Completada | [HU-36](implementacion/HU-36-comparacion-hoy-ayer.md). |

### Épica 10 · Tutoría inteligente y retos

| N.º | Historia | Estado | Avance y evidencia |
|---|---|---|---|
| 37 | Pistas y explicaciones de la IA según mi nivel | ✅ Completada | [HU-37](implementacion/HU-37-pistas-por-nivel.md). |
| 38 | Explicaciones con ejemplos de la vida real | ✅ Completada | [HU-38](implementacion/HU-38-ejemplos-vida-real.md). |
| 39 | Escuchar consignas y explicaciones por voz | ✅ Completada | Lectura en voz alta en web y Android. [HU-39](implementacion/HU-39-lectura-en-voz-alta.md). |
| 40 | Retos diarios contextualizados en el Perú | ✅ Completada | Reto diario con URL por fecha. Mejora posible, que la historia no pide: un panel para que el docente publique retos propios. [HU-40](implementacion/HU-40-retos-diarios-peru.md). |

## Administración

### Épica 11 · Autenticación, roles y permisos

| N.º | Historia | Estado | Avance y evidencia |
|---|---|---|---|
| 41 | Altas, bajas y modificaciones de cuentas | 🟡 A medias · **85 %** | **Hecho:** altas, bajas y edición de docentes y alumnos en Django con auditoría. **Falta:** vincular la cuenta nueva a un aula desde la administración (hoy el alumno entra con código de clase) y obligar a cambiar la clave en el primer ingreso. [HU-41](implementacion/HU-41-gestion-cuentas.md). |
| 42 | Roles y permisos estrictos | ✅ Completada | [HU-42](implementacion/HU-42-roles-permisos.md). |
| 43 | Sesión única entre web y móvil | ✅ Completada | Un inicio de sesión cierra las sesiones anteriores de la cuenta. [HU-43](implementacion/HU-43-sesion-unica.md). |
| 44 | Establecer contraseñas y desbloquear cuentas | ✅ Completada | [HU-44](implementacion/HU-44-claves-desbloqueo.md). |

### Épica 12 · Monitoreo técnico y disponibilidad

| N.º | Historia | Estado | Avance y evidencia |
|---|---|---|---|
| 45 | Monitorear la salud y el tiempo de respuesta | ✅ Completada | Métricas por petición en Spring y panel de salud en Django. [HU-45](implementacion/HU-45-salud-plataforma.md). |
| 46 | Auditar la sincronización entre web y celular | ✅ Completada | [HU-46](implementacion/HU-46-auditoria-sincronizacion.md). |
| 47 | Alertas tempranas si la IA o la base de datos caen | 🟡 A medias · **85 %** | **Hecho:** detección de caídas, registro de incidentes, despacho por correo y SMS (patrón Estrategia) y autorreinicio (`operaciones/incidentes.py`, `notificaciones_alertas.py`). **Falta:** configurar en cada servidor el SMTP y el webhook de SMS, y cambiar el destinatario por defecto, que es un correo personal escrito en el código; sin eso, la alerta solo queda registrada. |
| 48 | Tablero de disponibilidad (uptime) y errores | ✅ Completada | Disponibilidad en 24 h, 7 y 30 días y conteo de errores por tipo (`operaciones/tablero_uptime.py`). |

### Épica 13 · Catálogo maestro y estructura curricular MINEDU

| N.º | Historia | Estado | Avance y evidencia |
|---|---|---|---|
| 49 | Catálogo de grados, áreas y competencias | ✅ Completada | Django `curriculo` con versiones, grados, áreas, competencias y capacidades; `verify_hu49_catalogo.py`. |
| 50 | Metas y estándares por unidad | ✅ Completada | Con historial de revisiones (V40). [HU-50](HU-50-METAS-ESTANDARES.md). |
| 51 | Correspondencia curricular ante resoluciones ministeriales | ✅ Completada | [HU-51](implementacion/HU-51-correspondencia-curricular.md). |
| 52 | Periodos bimestrales y trimestrales | ✅ Completada | [HU-52](HU-52-PERIODOS-ESCOLARES.md). |

### Épica 14 · Moderación ética de la IA

| N.º | Historia | Estado | Avance y evidencia |
|---|---|---|---|
| 53 | Reglas estrictas de lenguaje en la IA | ✅ Completada | Filtro de patrones con versiones y prueba antes de publicar. [HU-53](HU-53-REGLAS-LENGUAJE.md). |
| 54 | Historial de interacciones con el tutor | ✅ Completada | [HU-54](HU-54-HISTORIAL-IA.md). |
| 55 | Validación previa contra manipulación (jailbreak) | ✅ Completada | [HU-55](implementacion/HU-55-validacion-previa-instrucciones.md). |
| 56 | Filtros de palabras ofensivas contra el acoso | ✅ Completada | Lista negra dinámica, protección contra evasión y alertas a tutoría (`moderacion/acoso.py`, con pruebas). |

### Épica 15 · Seguridad, respaldos y privacidad

| N.º | Historia | Estado | Avance y evidencia |
|---|---|---|---|
| 57 | Respaldos automáticos fuera del horario escolar | ✅ Completada | [HU-57](implementacion/HU-57-respaldos-automaticos.md). |
| 58 | Bloqueo y límite de intentos configurables | ✅ Completada | [HU-58](implementacion/HU-58-bloqueo-intentos-configurable.md). |
| 59 | Simulacro de recuperación ante desastres | ✅ Completada | Restauración en una instancia MySQL aislada. [HU-59](implementacion/HU-59-simulacro-recuperacion.md). |
| 60 | 2FA obligatorio para administradores y docentes | ✅ Completada | TOTP obligatorio para administrador, soporte y docente. [HU-60](implementacion/HU-60-doble-factor-obligatorio.md). |

## Pruebas que respaldan este estado

| Componente | Pruebas | Última ejecución |
|---|---|---|
| API Spring Boot | 399 casos JUnit (82 omitidos porque necesitan una base aislada) | 3/12/2026, 0 fallos |
| Web React | 110 pruebas de Node, ESLint y compilación TypeScript | 3/12/2026, 0 fallos |
| API (caja negra) | 23 casos funcionales y carga escalada de 1k a 10k usuarios con JMeter ([`pruebas/jmeter`](../pruebas/jmeter/README.md)) | 3/12/2026 |
| Scripts por historia | `scripts/Verificar-*.ps1`, `verify_*.py` y `verify_*.mjs` | Según cada documento de historia |

## Pendientes para cerrar el backlog

1. **Historia 19:** volver a ofrecer el detalle por estudiante en los reportes, sin recargar la pantalla, por ejemplo con «Ver estudiante» en cada fila.
2. **Historia 41:** asignar el aula al crear la cuenta y obligar a cambiar la clave en el primer ingreso.
3. **Historia 47:** configurar SMTP y SMS en el servidor de despliegue y quitar el correo por defecto del código.
4. **Documentación:** las secciones «Pendiente» de HU-29 y HU-30 están desactualizadas; Android ya muestra XP, medallas y racha.
