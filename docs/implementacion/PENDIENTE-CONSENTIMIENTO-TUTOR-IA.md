# Pendiente: consentimiento del apoderado para el tutor con IA

**Estado:** sin implementar en el sistema. El equipo indica que la autorización de los apoderados ya está obtenida fuera de la aplicación, por lo que no bloquea el uso del tutor. El tutor Rupi funciona para todos los estudiantes, en la web y en el celular.

## Qué existe
- La tabla `escuela_consentimiento_tutor` (en `database/mysql/schema.sql`) ya prevé el propósito
  `TUTORIA_IA`, el estado `PENDIENTE`, `OTORGADO` o `REVOCADO`, el método de verificación y la evidencia.
- Está vacía y ningún servicio, ni Spring, ni Django, ni el celular, la lee o escribe.

## Qué falta
1. Un flujo para que el apoderado otorgue o revoque el consentimiento (por ejemplo, código al correo o
   registro escolar), con su pantalla en la web.
2. Que `StudentTutorService` (celular) y el chat de la web comprueben un consentimiento `OTORGADO` de
   propósito `TUTORIA_IA` antes de enviar la pregunta a la IA.
3. Qué ve el niño cuando falta el consentimiento: un aviso claro, sin culparlo.

## Por qué importa
Las preguntas de niñas y niños de primaria viajan al proveedor de IA (Gemini). Exigir el consentimiento
solo en el celular dejaría sin tutor a todos los alumnos, porque nadie puede otorgarlo todavía; por eso
se dejó sin cambios hasta que el equipo decida el flujo.

## Dónde engancharlo cuando se decida
- `backend/api-spring-boot/.../tutor/StudentTutorService.java`, método `chat`, antes de `askIa`.
- El chat de la web, que debe aplicar la misma regla para no abrir una puerta lateral.
