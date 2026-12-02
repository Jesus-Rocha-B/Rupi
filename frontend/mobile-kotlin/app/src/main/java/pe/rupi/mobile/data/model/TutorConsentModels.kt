package pe.rupi.mobile.data.model

/**
 * Permiso del apoderado para la Tutoría IA (`/api/v1/student/tutor/consent`), el mismo que la web
 * muestra en Mi Perfil → "Permiso de Tutoría IA (Apoderado)". Sin permiso el servidor responde 403 al chat.
 */
data class TutorConsent(
 val granted: Boolean,
 /** PENDIENTE, OTORGADO o REVOCADO, tal como lo envía el servidor. */
 val state: String,
 val tutorName: String? = null,
 val relation: String? = null
) {
 companion object {
  /** Parentescos que ofrece la web; el primero es el valor por defecto. */
  val RELATIONS = listOf("Madre / Padre", "Tutor legal", "Apoderado escolar")

  /** El backend exige al menos 3 caracteres en el nombre al otorgar el permiso. */
  const val MIN_TUTOR_NAME = 3

  /** Texto que la web muestra cuando falta el permiso (RupiTutorChat.tsx). */
  const val BLOCKED_MESSAGE =
   "Para conversar con el Tutor Rupi con IA, pídele a tu apoderado que active el permiso en Mi Perfil → Permiso de Tutoría IA."
 }
}
