# HU-55 · Validación previa de instrucciones para la IA

El backlog pide mitigar intentos de manipular las instrucciones que recibe la IA. La comprobación se aplica **antes** de llamar al proveedor y se mantiene separada del filtro de respuestas de HU-53.

## Flujo

1. La consola «Administración → Moderación IA → Seguridad de instrucciones» permite probar un texto sin guardarlo. Requiere `moderacion.ver`.
2. Django evalúa el texto no confiable: longitud, suplantación de roles, órdenes de anular reglas, solicitudes de revelar instrucciones o secretos y órdenes codificadas en Base64. Devuelve solo una decisión y categoría, sin copiar el texto en la respuesta ni guardarlo.
3. El servicio IA comprueba el contenido de estudiantes y materiales educativos antes de cada llamada a Gemini. Spring hace lo mismo con los datos enviados al generador de cuestionarios, pistas y resúmenes. Una denegación impide la llamada al proveedor.
4. La consulta interna exige `RUPI_MONITOR_TOKEN`. Si falta el token, la validación falla o Django no responde, la llamada al proveedor se detiene. Después de generar, HU-53 sigue moderando la respuesta.

## Alcance

El detector es determinista y cubre patrones conocidos en español e inglés. No garantiza descubrir todos los jailbreaks, instrucciones indirectas o variantes semánticas. Un texto aprobado todavía debe pasar por la moderación de salida y la revisión docente. Una cita educativa que contenga una orden de manipulación puede ser bloqueada; el docente puede reformular o retirar esa parte del material.

La pantalla de administración permite **examinar** las capas; las reglas base permanecen obligatorias y no se pueden desactivar desde el navegador. La HU-56, sobre filtros configurables de palabras ofensivas en el chat, es otro alcance.

## Verificación

- `python manage.py test moderacion` en `backend/admin-django`.
- `python -m unittest discover -p 'test*.py'` en `backend/service-ia`.
- `mvn.cmd '-Dtest=ModerationClientTest,ChatQuizProviderTest' test` en `backend/api-spring-boot`.
- `npm run build` y `npm run lint` en `frontend/web-react`.

Las pruebas cubren texto benigno, suplantación, anulación, extracción, Base64, autorización y el caso en que una denegación evita la llamada externa. No sustituyen una evaluación adversarial con un proveedor de IA real.
