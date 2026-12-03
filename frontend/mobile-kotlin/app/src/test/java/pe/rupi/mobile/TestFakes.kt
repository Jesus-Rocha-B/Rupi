package pe.rupi.mobile

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import pe.rupi.mobile.data.local.LocalSummaryDataSource
import pe.rupi.mobile.data.local.SavedCopyCheck
import pe.rupi.mobile.data.local.SavedSummariesReadResult
import pe.rupi.mobile.data.local.SessionAlertsDataSource
import pe.rupi.mobile.data.model.*
import pe.rupi.mobile.data.remote.RupiApi
import pe.rupi.mobile.data.remote.RupiRemoteDataSource

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
 val testDispatcher: TestDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {
 override fun starting(description: Description) {
  Dispatchers.setMain(testDispatcher)
 }

 override fun finished(description: Description) {
  Dispatchers.resetMain()
 }
}

open class FakeRupiRemoteDataSource : RupiRemoteDataSource {
 var routes: List<LearningRouteSummary> = emptyList()
 var visualSummaryHandler: suspend (String, String) -> VisualSummaryLookup = { _, _ ->
  VisualSummaryLookup(resource = null, configured = false, offline = false)
 }
 var startLessonHandler: suspend (String, String) -> LessonDetail = { _, nodeId ->
  LessonDetail("act-1", "Lección $nodeId", null, "EN_CURSO", emptyList(), emptyList())
 }
 var answerQuestionHandler: suspend (String, String, String) -> QuestionFeedback = { _, qId, optId ->
  QuestionFeedback(qId, true, optId, "¡Correcto!")
 }
 var dailyChallengeHandler: suspend () -> DailyChallenge = {
  DailyChallenge(
   id = "ch-1",
   date = "2026-11-12",
   activityVersionId = "av-1",
   skill = "RAZONAMIENTO_LOGICO",
   estimatedMinutes = 5,
   experienceReward = 30,
   title = "Feria de Huancayo",
   description = "Calcula el vuelto",
   readingText = "",
   isCompleted = false,
   answeredToday = emptyMap(),
   questions = emptyList()
  )
 }
 var notificationsDashboard: NotificationsDashboard = NotificationsDashboard(
  status = NotificationPreferencesStatus(
   completedToday = 1,
   preferences = StudyPreferences(2, true, true, false, "18:00", "21:00", "07:00", 1L)
  ),
  inbox = NotificationInbox(quiet = false, system = false, items = emptyList())
 )
 var savePrefsCalls = 0
 var joinCodeReceived: String? = null

 override suspend fun login(serverUrl: String, username: String, password: String): RupiApi =
  RupiApi(serverUrl)

 override suspend fun logout() {}
 var demoAvailable = false
 var demoLogins = 0
 var demoError: Exception? = null
 override suspend fun isDemoAvailable(serverUrl: String): Boolean = demoAvailable
 override suspend fun loginDemo(serverUrl: String): RupiApi {
  demoError?.let { throw it }
  demoLogins++
  return RupiApi(serverUrl)
 }
 override suspend fun getOfficialCatalog(): List<LearningRouteSummary> = emptyList()
 override suspend fun enrollOfficialRoute(routeId: String): RouteDetail = getRouteDetail(routeId)
 override suspend fun getLearningRoutes(): List<LearningRouteSummary> = routes
 override suspend fun joinRouteByCode(code: String): JoinRouteResult {
  joinCodeReceived = code
  return JoinRouteResult(LearningRouteSummary("r-joined", "Ruta $code"), "¡Listo!")
 }
 // Armario con las mismas reglas del servidor: desbloquear exige el XP y de cada tipo se lleva uno solo.
 var wardrobeXp = 580
 val wardrobeItems = mutableListOf(
  pe.rupi.mobile.data.model.AccessoryItem("CHULLO_ANDINO", "Chullo de Alpaca", "", "SOMBRERO", 0, true, false),
  pe.rupi.mobile.data.model.AccessoryItem("CORONA_INTI", "Mascapaicha Imperial", "", "SOMBRERO", 350, false, false),
  pe.rupi.mobile.data.model.AccessoryItem("PONCHO_CUSQUENO", "Poncho Cusqueño", "", "VESTIMENTA", 0, true, false),
  pe.rupi.mobile.data.model.AccessoryItem("CAPA_SUPER_RUPI", "Capa de Héroe Andino", "", "VESTIMENTA", 400, false, false)
 )
 override suspend fun getWardrobe() = pe.rupi.mobile.data.model.Wardrobe(wardrobeXp, wardrobeItems.toList())
 override suspend fun unlockAccessory(code: String) {
  val index = wardrobeItems.indexOfFirst { it.code == code }
  require(index >= 0) { "Accesorio no encontrado: $code" }
  val item = wardrobeItems[index]
  require(item.unlocked || wardrobeXp >= item.cost) {
   "Necesitas ${item.cost} XP para desbloquear este accesorio. Tienes $wardrobeXp XP."
  }
  wardrobeItems[index] = item.copy(unlocked = true)
 }
 override suspend fun equipAccessory(code: String, equip: Boolean) {
  val item = wardrobeItems.first { it.code == code }
  require(item.unlocked) { "Debes desbloquear el accesorio antes de equiparlo." }
  for (i in wardrobeItems.indices) {
   val other = wardrobeItems[i]
   if (other.type == item.type) wardrobeItems[i] = other.copy(equipped = equip && other.code == code)
  }
 }

 var routeDetailDelayMs: Long = 0
 override suspend fun getRouteDetail(routeId: String): RouteDetail {
  if (routeDetailDelayMs > 0) kotlinx.coroutines.delay(routeDetailDelayMs)
  return RouteDetail(LearningRouteSummary(routeId, "Ruta"), emptyList(), routeDetailNodes[routeId].orEmpty())
 }
 /** Paradas que devuelve el detalle de cada ruta (por id). */
 var routeDetailNodes: Map<String, List<RouteNode>> = emptyMap()
 val reviewCalls = mutableListOf<Pair<String, String>>()
 var reviewHandler: suspend (String, String) -> NodeReview = { _, _ -> NodeReview(emptyList(), emptyMap()) }
 override suspend fun getNodeReview(routeId: String, nodeId: String): NodeReview {
  reviewCalls.add(routeId to nodeId)
  return reviewHandler(routeId, nodeId)
 }
 // Explorar roadmaps: guarda los filtros recibidos para comprobar los parámetros de query.
 val searchCalls = mutableListOf<RouteSearchFilters>()
 var searchResults: List<RouteSearchResult> = emptyList()
 var searchError: Exception? = null
 val suggestionQueries = mutableListOf<String>()
 var subjectSuggestions: List<String> = listOf("Matemática")
 val enrolledRouteIds = mutableListOf<String>()
 var enrollError: Exception? = null
 override suspend fun searchRoutes(filters: RouteSearchFilters): RouteSearchResponse {
  searchCalls.add(filters)
  searchError?.let { throw it }
  return RouteSearchResponse(filters.query, emptyList(), searchResults, searchResults.size)
 }
 override suspend fun getSubjectSuggestions(query: String, limit: Int): List<String> {
  suggestionQueries.add(query)
  return subjectSuggestions
 }
 override suspend fun enrollInRoute(routeId: String): RouteDetail {
  enrollError?.let { throw it }
  enrolledRouteIds.add(routeId)
  return RouteDetail(LearningRouteSummary(routeId, "Ruta inscrita"), emptyList(), emptyList())
 }
 var diplomaHandler: suspend (String) -> RouteDiploma = { routeId ->
  RouteDiploma(routeId, "Sumas andinas", "Mateo Quispe", "I.E. 38001", "3.° grado", "Matemática", 8, 8, 640,
   "2026-11-30T15:00:00Z", "Gran Gallito de Oro", "Completaste la ruta", listOf("Resuelve problemas de cantidad"), "¡Felicitaciones!")
 }
 override suspend fun getRouteDiploma(routeId: String): RouteDiploma = diplomaHandler(routeId)
 var reinforcementHandler: suspend (String, String) -> Reinforcement = { _, _ ->
  Reinforcement("REFUERZO", "Sumas", 2, 0, 70, listOf(ReinforcementPractice("¿2+2?", "Cuenta con los dedos")),
   listOf(ReinforcementResource("res-1", "Cuadernillo 3", "https://repositorio.minedu.gob.pe/x", "MINEDU", false)))
 }
 val completedResources = mutableListOf<String>()
 var completeReinforcementError: Exception? = null
 override suspend fun refreshReinforcement(routeId: String, nodeId: String): Reinforcement = reinforcementHandler(routeId, nodeId)
 override suspend fun completeReinforcement(routeId: String, nodeId: String, resourceId: String) {
  completeReinforcementError?.let { throw it }
  completedResources.add(resourceId)
 }
 var reminders: List<EvaluationReminder> = emptyList()
 val readReminders = mutableListOf<String>()
 override suspend fun getReminders(routeId: String): List<EvaluationReminder> = reminders
 override suspend fun markReminderRead(routeId: String, reminderId: String) { readReminders.add(reminderId) }
 var schedule: RouteSchedule = RouteSchedule.EMPTY
 override suspend fun getStudentCalendar(routeId: String): RouteSchedule = schedule
 var studyResources: List<OfficialStudyResource> = emptyList()
 override suspend fun getStudyResources(routeId: String): List<OfficialStudyResource> = studyResources
 var packageHandler: suspend (String, String, Boolean) -> DownloadedPackage = { _, _, _ ->
  DownloadedPackage(byteArrayOf(1, 2, 3), "attachment; filename=\"unidad-1.zip\"")
 }
 override suspend fun downloadStudyPackage(routeId: String, key: String, isNode: Boolean): DownloadedPackage =
  packageHandler(routeId, key, isNode)
 override suspend fun startLessonNode(routeId: String, nodeId: String): LessonDetail =
  startLessonHandler(routeId, nodeId)
 override suspend fun answerQuestion(activityId: String, questionId: String, selectedOptionId: String): QuestionFeedback =
  answerQuestionHandler(activityId, questionId, selectedOptionId)
 override suspend fun completeNode(routeId: String, nodeId: String): NodeCompletionResult =
  NodeCompletionResult(20, "¡Bien hecho!", null, false, 0, null)
 override suspend fun getExperience(): ExperienceSummary = ExperienceSummary(100)
 override suspend fun getStreak(): StreakSummary = StreakSummary(3, false)
 /** Pausa de la red simulada para que una carga siga en curso cuando empieza otra. */
 var leaderboardDelayMs: Long = 0
 val leaderboardSorts = mutableListOf<String>()
 var leaderboardPrivacy = LeaderboardPrivacy(true, "puma_lector", LeaderboardPrivacy.ALIAS)
 val privacyUpdates = mutableListOf<LeaderboardPrivacy>()
 var privacyError: Exception? = null
 val leaderboardBoards = mutableListOf<String>()
 override suspend fun getLeaderboard(sort: String, board: String): ClassroomLeaderboard {
  leaderboardBoards += board
  if (leaderboardDelayMs > 0) kotlinx.coroutines.delay(leaderboardDelayMs)
  leaderboardSorts += sort
  return ClassroomLeaderboard("3A", 1, 20, emptyList(), sortBy = sort, myPrivacy = leaderboardPrivacy)
 }
 override suspend fun getLeaderboardPrivacy(): LeaderboardPrivacy = leaderboardPrivacy
 var equippedAccessories: Map<String, String> = emptyMap()
 var equippedCalls = 0
 var equippedError: Exception? = null
 override suspend fun getEquippedAccessories(): Map<String, String> {
  equippedCalls++
  equippedError?.let { throw it }
  return equippedAccessories
 }
 override suspend fun updateLeaderboardPrivacy(privacy: LeaderboardPrivacy): LeaderboardPrivacy {
  privacyError?.let { throw it }
  privacyUpdates += privacy
  leaderboardPrivacy = privacy
  return privacy
 }
 override suspend fun getBadges(): List<StudentBadge> = emptyList()
 override suspend fun askTutor(routeId: String?, message: String, history: List<Pair<String, String>>): String =
  "¡Claro! Vamos paso a paso."
 var tutorConsent = TutorConsent(granted = false, state = "PENDIENTE")
 var consentUpdates = mutableListOf<Triple<Boolean, String, String>>()
 override suspend fun getTutorConsent(): TutorConsent = tutorConsent
 var tutorSupport: TutorSupport = TutorSupport.FALLBACK
 val tutorSupportCalls = mutableListOf<String>()
 override suspend fun getTutorSupport(routeId: String): TutorSupport {
  tutorSupportCalls += routeId
  return tutorSupport
 }
 override suspend fun updateTutorConsent(granted: Boolean, tutorName: String, relation: String): TutorConsent {
  consentUpdates.add(Triple(granted, tutorName, relation))
  tutorConsent = TutorConsent(granted, if (granted) "OTORGADO" else "REVOCADO", tutorName, relation)
  return tutorConsent
 }
 override suspend fun getProfileSummary(): ProfileSummary =
  ProfileSummary("Mateo Quispe", "I.E. 38001", "3.° de primaria", 10, 125, 135, 7, 0, 0, 530)
 override suspend fun getDailyGoalDashboard(): DailyGoalDashboard = DailyGoalDashboard(
  DailyGoalOverview(1, 2, 1, false, "Sigue así", 3, 2, listOf(1, 2, 3, 5), emptyList()),
  ScoreComparison(20, 10, 1, 0, "SUBE", "Subiste hoy")
 )
 override suspend fun updateDailyGoalTarget(target: Int) {}
 override suspend fun getDailyChallenge(): DailyChallenge = dailyChallengeHandler()
 override suspend fun completeDailyChallenge(challengeId: String): DailyChallengeCompletion =
  DailyChallengeCompletion("¡Completado! +30 XP")
 override suspend fun getNotificationsDashboard(): NotificationsDashboard = notificationsDashboard
 override suspend fun saveNotificationPreferences(preferences: StudyPreferences): StudyPreferences {
  savePrefsCalls++
  return preferences.copy(revision = preferences.revision + 1)
 }
 override suspend fun markNotificationAsRead(notificationId: String) {}
 override suspend fun getAiPractice(routeId: String, nodeId: String): AiPracticeStatus =
  AiPracticeStatus(configured = false, reviewedAvailable = false, practice = null)
 override suspend fun generateAiPractice(routeId: String, nodeId: String): String = "LISTO"
 override suspend fun answerAiQuestion(practiceId: String, questionId: String, optionId: String) {}
 override suspend fun reportAiQuestion(practiceId: String, questionId: String, reason: String) {}
 override suspend fun getAiQuestionHint(practiceId: String, questionId: String): QuestionHint =
  QuestionHint("INICIAL", listOf("Paso 1"), "Pista", "Ejemplo", "IA", false)
 var flashcardsDelayMs: Long = 0
 override suspend fun getFlashcards(routeId: String, nodeId: String): FlashcardDeck {
  if (flashcardsDelayMs > 0) kotlinx.coroutines.delay(flashcardsDelayMs)
  return FlashcardDeck("", false, 1L, emptyList())
 }
 override suspend fun postFlashcardAction(routeId: String, nodeId: String, revision: Long, action: String, cardId: String) {}
 override suspend fun getVisualSummary(routeId: String, nodeId: String): VisualSummaryLookup =
  visualSummaryHandler(routeId, nodeId)
 override suspend fun generateVisualSummary(routeId: String, nodeId: String) {}
 override suspend fun downloadVisualSummaryPackage(routeId: String, nodeId: String, resourceId: String): ByteArray =
  byteArrayOf()
 override suspend fun reportVisualSummary(routeId: String, nodeId: String, resourceId: String, reason: String) {}
}

class FakeLocalSummaryDataSource : LocalSummaryDataSource {
 val stored = mutableMapOf<Pair<String, String>, SavedVisualSummary>()
 val deletedKeys = mutableListOf<Pair<String, String>>()
 var invalidKeys = mutableSetOf<Pair<String, String>>()

 override suspend fun listSaved(): SavedSummariesReadResult =
  SavedSummariesReadResult(items = stored.values.toList(), unreadableCount = invalidKeys.size)

 override suspend fun readSaved(routeId: String, nodeId: String): SavedVisualSummary? =
  stored[routeId to nodeId]

 override suspend fun checkSavedCopy(routeId: String, nodeId: String): SavedCopyCheck {
  val key = routeId to nodeId
  if (key in invalidKeys) return SavedCopyCheck.Invalid
  val saved = stored[key] ?: return SavedCopyCheck.Missing
  return SavedCopyCheck.Valid(saved.resource.version)
 }

 override suspend fun saveFromZipPackage(topic: StudyTopic, zipBytes: ByteArray) {}

 override suspend fun deleteSaved(routeId: String, nodeId: String) {
  val key = routeId to nodeId
  stored.remove(key)
  invalidKeys.remove(key)
  deletedKeys.add(key)
 }
}

class FakeSessionAlertsDataSource : SessionAlertsDataSource {
 var restoredClient: RupiApi? = null
 var allowed = true
 var enableCalls = 0
 var disableCalls = 0
 var renewCalls = 0

 override fun restoreSessionClient(): RupiApi? = restoredClient
 override fun areDeviceNotificationsAllowed(): Boolean = allowed
 override fun enableDeviceAlerts(client: RupiApi) {
  enableCalls++
 }
 override fun renewDeviceSession(client: RupiApi) {
  renewCalls++
 }
 override fun disableDeviceAlerts() {
  disableCalls++
 }
}
