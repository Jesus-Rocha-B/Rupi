# Consentimiento del apoderado para el tutor con IA

**Estado:** Implementado en Spring Boot y React web.

## Qué se implementó
1. **Backend Spring Boot (`pe.rupi.api.tutor.TutorConsentService` y `StudentTutorController`):**
   - `GET /api/v1/student/tutor/consent`: consulta el estado del consentimiento (`PENDIENTE`, `OTORGADO`, `REVOCADO`) en la tabla `escuela_consentimiento_tutor` para `proposito = 'TUTORIA_IA'`.
   - `PUT /api/v1/student/tutor/consent`: permite al apoderado otorgar o revocar el consentimiento registrando su nombre, parentesco, versión del aviso (`v1-2026`) y fecha.
   - `StudentTutorService.chat(...)`: invoca `consent.requireConsent(studentId)` antes de enviar la consulta a la IA (devolviendo `403 Forbidden` si no está `OTORGADO`).
2. **Frontend Web (`frontend/web-react`):**
   - `TutorConsentCard.tsx` en **Mi Perfil** (`StudentProfileView.tsx`): permite al apoderado otorgar o revocar el permiso de Tutoría IA.
   - `RupiTutorChat.tsx`: consulta `fetchTutorConsent()` al abrir el chat y bloquea el envío con un aviso amigable si el apoderado aún no ha otorgado el permiso.
