package pe.rupi.mobile.data.model

/**
 * Modo de ayuda del tutor para el aula de una ruta (`GET /api/v1/student/tutor-support?routeId=`), como
 * `fetchTutorSupport` de la web (HU-15). El docente decide si Rupi guía con pistas o explica directo.
 */
data class TutorSupport(
 /** PISTAS_GUIADAS o EXPLICACION_DIRECTA. */
 val mode: String,
 val classroomName: String? = null,
 /** AULA cuando lo eligió un docente; PREDETERMINADO si no hay aula o falló la lectura. */
 val source: String = "PREDETERMINADO"
) {
 val isDirect: Boolean get() = mode == DIRECT

 /** Mismo texto que la nota de RupiTutorChat.tsx. */
 val note: String
  get() = (if (isDirect) "Rupi te explica paso a paso y te muestra el resultado."
  else "Rupi te da pistas para que tú encuentres la respuesta.") +
   (if (source == "AULA" && !classroomName.isNullOrBlank()) " Lo eligió tu docente para $classroomName." else "")

 companion object {
  const val GUIDED = "PISTAS_GUIADAS"
  const val DIRECT = "EXPLICACION_DIRECTA"
  /** Ante cualquier fallo la web guía con pistas. */
  val FALLBACK = TutorSupport(GUIDED, null, "PREDETERMINADO")
  private val UUID_LIKE = Regex("^[0-9a-fA-F-]{36}$")

  /** La web solo consulta el modo para ids de ruta con forma de UUID. */
  fun canAsk(routeId: String?): Boolean = routeId != null && UUID_LIKE.matches(routeId)
 }
}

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
