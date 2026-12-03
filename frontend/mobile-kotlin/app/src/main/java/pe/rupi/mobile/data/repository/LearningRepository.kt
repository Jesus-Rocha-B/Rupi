package pe.rupi.mobile.data.repository

import pe.rupi.mobile.data.model.JoinRouteResult
import pe.rupi.mobile.data.model.LessonDetail
import pe.rupi.mobile.data.model.LearningRouteSummary
import pe.rupi.mobile.data.model.NodeCompletionResult
import pe.rupi.mobile.data.model.QuestionFeedback
import pe.rupi.mobile.data.model.RouteDetail
import pe.rupi.mobile.data.model.RouteDiploma
import pe.rupi.mobile.data.model.NodeReview
import pe.rupi.mobile.data.model.ReviewSubjects
import pe.rupi.mobile.data.model.ReviewTopic
import pe.rupi.mobile.data.model.RouteNodeState
import pe.rupi.mobile.data.model.Reinforcement
import pe.rupi.mobile.data.model.EvaluationReminder
import pe.rupi.mobile.data.model.RouteSchedule
import pe.rupi.mobile.data.model.OfficialStudyResource
import pe.rupi.mobile.data.model.DownloadedPackage
import pe.rupi.mobile.data.model.RouteSearchFilters
import pe.rupi.mobile.data.model.RouteSearchResponse
import pe.rupi.mobile.data.model.TutorConsent
import pe.rupi.mobile.data.model.TutorSupport
import pe.rupi.mobile.data.remote.RupiRemoteDataSource

/**
 * Repositorio para rutas de aprendizaje, código de clase, lecciones y evaluación de paradas.
 */
interface LearningRepository {
 suspend fun getOfficialCatalog(): List<LearningRouteSummary>
 suspend fun enrollOfficialRoute(routeId: String): RouteDetail
 suspend fun getLearningRoutes(): List<LearningRouteSummary>
 suspend fun joinRouteByCode(rawCode: String): JoinRouteResult
 suspend fun getRouteDetail(routeId: String): RouteDetail
 suspend fun searchRoutes(filters: RouteSearchFilters): RouteSearchResponse
 suspend fun getSubjectSuggestions(query: String): List<String>
 suspend fun enrollInRoute(routeId: String): RouteDetail
 suspend fun getRouteDiploma(routeId: String): RouteDiploma
 suspend fun getNodeReview(routeId: String, nodeId: String): NodeReview
 suspend fun getReviewTopics(routes: List<LearningRouteSummary>): List<ReviewTopic>
 suspend fun refreshReinforcement(routeId: String, nodeId: String): Reinforcement
 suspend fun completeReinforcement(routeId: String, nodeId: String, resourceId: String)
 suspend fun getReminders(routeId: String): List<EvaluationReminder>
 suspend fun markReminderRead(routeId: String, reminderId: String)
 suspend fun getStudentCalendar(routeId: String): RouteSchedule
 suspend fun getStudyResources(routeId: String): List<OfficialStudyResource>
 suspend fun downloadStudyPackage(routeId: String, key: String, isNode: Boolean): DownloadedPackage
 suspend fun startLesson(routeId: String, nodeId: String): LessonDetail
 suspend fun answerLessonQuestion(activityId: String, questionId: String, selectedOptionId: String): QuestionFeedback
 suspend fun completeNode(routeId: String, nodeId: String): NodeCompletionResult
 suspend fun askTutor(routeId: String?, message: String, history: List<Pair<String, String>>): String
 suspend fun getTutorConsent(): TutorConsent
 suspend fun getTutorSupport(routeId: String): TutorSupport
 suspend fun updateTutorConsent(granted: Boolean, tutorName: String, relation: String): TutorConsent
}

class DefaultLearningRepository(
 private val remote: RupiRemoteDataSource
) : LearningRepository {

 override suspend fun getOfficialCatalog() = remote.getOfficialCatalog()
 override suspend fun enrollOfficialRoute(routeId: String) = remote.enrollOfficialRoute(routeId)

 override suspend fun getLearningRoutes(): List<LearningRouteSummary> =
  remote.getLearningRoutes()

 override suspend fun joinRouteByCode(rawCode: String): JoinRouteResult {
  val code = rawCode.trim().uppercase()
  require(code.isNotEmpty()) { "Escribe el código que te dio tu profe." }
  return remote.joinRouteByCode(code)
 }

 override suspend fun getRouteDetail(routeId: String): RouteDetail =
  remote.getRouteDetail(routeId)

 override suspend fun searchRoutes(filters: RouteSearchFilters): RouteSearchResponse = remote.searchRoutes(filters)

 override suspend fun getSubjectSuggestions(query: String): List<String> = remote.getSubjectSuggestions(query.trim(), 6)

 override suspend fun enrollInRoute(routeId: String): RouteDetail = remote.enrollInRoute(routeId)

 override suspend fun getRouteDiploma(routeId: String): RouteDiploma = remote.getRouteDiploma(routeId)

 override suspend fun getNodeReview(routeId: String, nodeId: String): NodeReview = remote.getNodeReview(routeId, nodeId)

 /**
  * Temas estudiados como ReviewLibrary.tsx: de las rutas de Matemática, Comunicación y Ciencia y Tecnología con
  * avance, cada parada completada es un tema para repasar.
  */
 override suspend fun getReviewTopics(routes: List<LearningRouteSummary>): List<ReviewTopic> {
  val topics = mutableListOf<ReviewTopic>()
  for (route in routes.filter { it.completedNodes > 0 }) {
   val subject = ReviewSubjects.subjectOf(route.areaName) ?: continue
   val detail = remote.getRouteDetail(route.versionRouteId)
   val allNodes = detail.unitGroups.flatMap { it.nodes } + detail.ungroupedNodes
   val slugs = pe.rupi.mobile.data.model.DeepLinks.buildNodeSlugs(allNodes)
   val nodes = allNodes
    .filter { it.state == RouteNodeState.COMPLETADO }
    .sortedBy { it.sequence }
   nodes.forEach { topics += ReviewTopic(route, it, subject, slugs[it.id].orEmpty()) }
  }
  return topics
 }

 override suspend fun refreshReinforcement(routeId: String, nodeId: String): Reinforcement =
  remote.refreshReinforcement(routeId, nodeId)

 override suspend fun completeReinforcement(routeId: String, nodeId: String, resourceId: String) =
  remote.completeReinforcement(routeId, nodeId, resourceId)

 override suspend fun getReminders(routeId: String): List<EvaluationReminder> = remote.getReminders(routeId)

 override suspend fun markReminderRead(routeId: String, reminderId: String) = remote.markReminderRead(routeId, reminderId)

 override suspend fun getStudentCalendar(routeId: String): RouteSchedule = remote.getStudentCalendar(routeId)

 override suspend fun getStudyResources(routeId: String): List<OfficialStudyResource> = remote.getStudyResources(routeId)

 override suspend fun downloadStudyPackage(routeId: String, key: String, isNode: Boolean): DownloadedPackage =
  remote.downloadStudyPackage(routeId, key, isNode)

 override suspend fun startLesson(routeId: String, nodeId: String): LessonDetail =
  remote.startLessonNode(routeId, nodeId)

 override suspend fun answerLessonQuestion(
  activityId: String,
  questionId: String,
  selectedOptionId: String
 ): QuestionFeedback = remote.answerQuestion(activityId, questionId, selectedOptionId)

 override suspend fun completeNode(routeId: String, nodeId: String): NodeCompletionResult =
  remote.completeNode(routeId, nodeId)

 override suspend fun askTutor(routeId: String?, message: String, history: List<Pair<String, String>>): String =
  remote.askTutor(routeId, message.trim(), history)

 override suspend fun getTutorConsent(): TutorConsent = remote.getTutorConsent()

 override suspend fun getTutorSupport(routeId: String): TutorSupport = remote.getTutorSupport(routeId)

 /** Mismas reglas que la web y el servidor: para otorgar hace falta el nombre completo del apoderado. */
 override suspend fun updateTutorConsent(granted: Boolean, tutorName: String, relation: String): TutorConsent {
  val name = tutorName.trim()
  require(!granted || name.length >= TutorConsent.MIN_TUTOR_NAME) {
   "Ingresa el nombre completo del apoderado para registrar el consentimiento."
  }
  val safeRelation = relation.trim().ifEmpty { TutorConsent.RELATIONS.first() }
  return remote.updateTutorConsent(granted, name, safeRelation)
 }
}
