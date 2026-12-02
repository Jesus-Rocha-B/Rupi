package pe.rupi.mobile.data.model

import java.io.Serializable

/**
 * Resumen de una ruta de aprendizaje accesible para el estudiante.
 */
data class LearningRouteSummary(
 val versionRouteId: String,
 val title: String,
 val gradeName: String = "",
 val areaName: String = "",
 val completedNodes: Int = 0,
 val totalNodes: Int = 0,
 /** "OFICIAL" (creado por RUPI) o "COMUNIDAD" (creado por un docente): lo decide el servidor, igual que en la web. */
 val category: String = "OFICIAL",
 val authorName: String = "",
 /** Slug legible de la ruta (/mi-camino/<slug>); opcional: los servidores sin slugs no lo envían. */
 val slug: String? = null
) : Serializable {
 val isCommunity: Boolean
  get() = category.equals("COMUNIDAD", ignoreCase = true)

 fun subtitleText(): String =
  listOf(areaName, gradeName, "$completedNodes de $totalNodes paradas")
   .filter { it.isNotBlank() }
   .joinToString(" · ")

 val isCompleted: Boolean
  get() = totalNodes > 0 && completedNodes >= totalNodes
}

data class JoinRouteResult(
 val route: LearningRouteSummary,
 val message: String
)

enum class RouteNodeState(val label: String) {
 COMPLETADO("Completada"),
 EN_CURSO("En curso"),
 DISPONIBLE("Disponible"),
 BLOQUEADO("Bloqueada");

 companion object {
  fun fromApi(raw: String): RouteNodeState =
   entries.firstOrNull { it.name == raw } ?: BLOQUEADO
 }
}

enum class ActivityType(val label: String) {
 LECCION("Lección"),
 RETO("Reto"),
 CUESTIONARIO("Cuestionario");

 companion object {
  fun fromApi(raw: String): ActivityType = when (raw) {
   "RETO" -> RETO
   "CUESTIONARIO" -> CUESTIONARIO
   else -> LECCION
  }
 }
}

data class RouteNode(
 val id: String,
 val title: String,
 val sequence: Int,
 val state: RouteNodeState,
 val estimatedMinutes: Int = 0,
 val activityType: ActivityType = ActivityType.LECCION
) : Serializable

data class CurriculumUnitGroup(
 val title: String,
 val nodes: List<RouteNode>,
 /** Id y código de la unidad del currículo (para descargar su paquete); null en la unidad "otras". */
 val id: String? = null,
 val code: String? = null
)

data class RouteDetail(
 val route: LearningRouteSummary,
 val unitGroups: List<CurriculumUnitGroup>,
 val ungroupedNodes: List<RouteNode>
)

enum class LessonBlockType {
 TEXT,
 VIDEO,
 ADJUNTO,
 DESTACADO;

 companion object {
  fun fromApi(raw: String): LessonBlockType = when (raw) {
   "VIDEO" -> VIDEO
   "ADJUNTO" -> ADJUNTO
   "DESTACADO" -> DESTACADO
   else -> TEXT
  }
 }
}

data class LessonBlock(
 val type: LessonBlockType,
 val text: String?,
 val resourceUrl: String?,
 val accessibleText: String?
)

data class QuestionOption(
 val id: String,
 val text: String
)

data class LessonQuestion(
 val id: String,
 val statement: String,
 val explanation: String,
 val options: List<QuestionOption>
)

data class QuestionFeedback(
 val questionId: String,
 val isCorrect: Boolean,
 val correctOptionId: String,
 val explanation: String,
 val selectedOptionId: String? = null
)

data class LessonDetail(
 val activityId: String,
 val title: String,
 val instructions: String?,
 val state: String,
 val blocks: List<LessonBlock>,
 val questions: List<LessonQuestion>
)

data class NodeCompletionResult(
 val experienceEarned: Int,
 val rupiMessage: String,
 val badgeName: String?,
 val isRouteCompleted: Boolean,
 val routeBonusExperience: Int,
 val nextUnlockedNode: RouteNode?
)

/** Diploma de una ruta completada (`GET student/learning-routes/{id}/diploma`), con los campos de la web. */
data class RouteDiploma(
 val versionRouteId: String,
 val routeTitle: String,
 val studentName: String,
 val schoolName: String,
 val gradeName: String,
 val areaName: String,
 val completedNodes: Int,
 val totalNodes: Int,
 val totalExperience: Int,
 val completedAt: String,
 val badgeName: String,
 val badgeDescription: String,
 val competencies: List<String>,
 val honorMessage: String
) {
 /** "2026-11-30T15:04:05Z" → "30/11/2026"; si el servidor manda otro formato se muestra tal cual. */
 fun completedOnText(): String {
  val date = completedAt.take(10)
  val parts = date.split('-')
  return if (parts.size == 3 && parts.all { p -> p.all { it.isDigit() } }) "${parts[2]}/${parts[1]}/${parts[0]}" else completedAt
 }
}
