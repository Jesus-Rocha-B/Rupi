package pe.rupi.mobile.data.model

import java.io.Serializable
import java.text.Normalizer
import java.util.Locale

/** Respuesta correcta y explicación de una pregunta de repaso. */
data class ReviewAnswer(val correctOptionId: String, val explanation: String)

/**
 * Repaso de una parada (`GET student/learning-routes/{route}/nodes/{node}/review`): el banco de preguntas y,
 * por cada una, la opción correcta. Es práctica: no cambia notas ni suma puntos.
 */
data class NodeReview(
 val questions: List<LessonQuestion>,
 val answers: Map<String, ReviewAnswer>
) {
 /** Solo las preguntas que traen su respuesta, como `LessonRecall` de la web. */
 val usable: List<LessonQuestion>
  get() = questions.filter { answers[it.id]?.correctOptionId?.isNotBlank() == true }

 /**
  * Tres preguntas del banco que van rotando en cada visita ([round]), igual que ReviewLibrary.tsx;
  * con dos o menos preguntas se usan todas.
  */
 fun practiceSet(round: Int): List<LessonQuestion> {
  val bank = questions
  if (bank.size <= 2) return bank
  return List(minOf(3, bank.size)) { i -> bank[Math.floorMod(round + i, bank.size)] }
 }
}

/** Un tema estudiado (una parada completada) para repasar. */
data class ReviewTopic(
 val route: LearningRouteSummary,
 val node: RouteNode,
 val subjectCode: String,
 /** Slug de la parada para /repaso/<slug>, calculado sobre todas las paradas de su ruta (como la web). */
 val slug: String = ""
) : Serializable

/** Materias del repaso y su búsqueda, iguales a reviewSubjects.ts y ReviewLibrary.tsx. */
object ReviewSubjects {
 val SUBJECTS: List<Pair<String, String>> = listOf(
  "MATEMATICA" to "Matemática",
  "COMUNICACION" to "Comunicación",
  "CYT" to "Ciencia y Tecnología"
 )

 const val TOPICS_ERROR = "No pudimos cargar tus temas. Inténtalo de nuevo."
 const val REVIEW_ERROR = "No pudimos abrir este repaso. Comprueba que la ruta siga disponible y vuelve a intentarlo."

 private val ALIASES = mapOf(
  "MAT" to "MATEMATICA",
  "MATEMATICAS" to "MATEMATICA",
  "COM" to "COMUNICACION",
  "CIENCIAYTECNOLOGIA" to "CYT",
  "CIENCIATECNOLOGIA" to "CYT",
  "CT" to "CYT"
 )

 fun normalize(value: String): String =
  Normalizer.normalize(value.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

 /** Código de materia de repaso a partir del código o del nombre del área; null si no es una materia de repaso. */
 fun subjectOf(codeOrName: String): String? {
  val key = normalize(codeOrName).uppercase(Locale.ROOT).replace(Regex("[\\s_-]+"), "")
  val canonical = ALIASES[key] ?: key
  return SUBJECTS.firstOrNull { it.first == canonical }?.first
 }

 fun filter(topics: List<ReviewTopic>, subject: String?, query: String): List<ReviewTopic> {
  val q = normalize(query)
  return topics.filter { topic ->
   (subject == null || topic.subjectCode == subject) &&
    (q.isEmpty() || normalize("${topic.node.title} ${topic.route.title} ${topic.route.areaName}").contains(q))
  }
 }
}
