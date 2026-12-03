package pe.rupi.mobile.data.remote

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import pe.rupi.mobile.data.model.*
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID

/**
 * Mantiene en memoria la instancia activa del cliente REST autenticado.
 */
class SessionClientHolder {
 @Volatile
 private var current: RupiApi? = null

 fun get(): RupiApi? = current

 fun require(): RupiApi = current ?: throw RupiSessionExpired("Vuelve a iniciar sesión.")

 fun set(client: RupiApi?) {
  current = client
 }

 fun clear() {
  current?.clear()
  current = null
 }
}

/**
 * Fuente de datos remota sobre la API REST de Spring Boot.
 */
interface RupiRemoteDataSource {
 suspend fun login(serverUrl: String, username: String, password: String): RupiApi
 /** true solo si el servidor ofrece la sesión de prueba; cualquier fallo cuenta como "no". */
 suspend fun isDemoAvailable(serverUrl: String): Boolean
 suspend fun loginDemo(serverUrl: String): RupiApi
 suspend fun logout()
 suspend fun getOfficialCatalog(): List<LearningRouteSummary>
 suspend fun enrollOfficialRoute(routeId: String): RouteDetail
 suspend fun getLearningRoutes(): List<LearningRouteSummary>
 suspend fun joinRouteByCode(code: String): JoinRouteResult
 suspend fun getRouteDetail(routeId: String): RouteDetail
 suspend fun searchRoutes(filters: RouteSearchFilters): RouteSearchResponse
 suspend fun getSubjectSuggestions(query: String, limit: Int = 6): List<String>
 suspend fun enrollInRoute(routeId: String): RouteDetail
 suspend fun getRouteDiploma(routeId: String): RouteDiploma
 suspend fun getNodeReview(routeId: String, nodeId: String): NodeReview
 suspend fun refreshReinforcement(routeId: String, nodeId: String): Reinforcement
 suspend fun completeReinforcement(routeId: String, nodeId: String, resourceId: String)
 suspend fun getReminders(routeId: String): List<EvaluationReminder>
 suspend fun markReminderRead(routeId: String, reminderId: String)
 suspend fun getStudentCalendar(routeId: String): RouteSchedule
 suspend fun getStudyResources(routeId: String): List<OfficialStudyResource>
 suspend fun downloadStudyPackage(routeId: String, key: String, isNode: Boolean): DownloadedPackage
 suspend fun startLessonNode(routeId: String, nodeId: String): LessonDetail
 suspend fun answerQuestion(activityId: String, questionId: String, selectedOptionId: String): QuestionFeedback
 suspend fun completeNode(routeId: String, nodeId: String): NodeCompletionResult
 suspend fun getExperience(): ExperienceSummary
 suspend fun getStreak(): StreakSummary
 suspend fun getLeaderboard(sort: String = LeaderboardPrivacy.SORT_XP, board: String = "RUPI"): ClassroomLeaderboard
 suspend fun getLeaderboardPrivacy(): LeaderboardPrivacy
 suspend fun updateLeaderboardPrivacy(privacy: LeaderboardPrivacy): LeaderboardPrivacy
 suspend fun getBadges(): List<StudentBadge>
 suspend fun getProfileSummary(): ProfileSummary
 suspend fun getWardrobe(): Wardrobe
 suspend fun getEquippedAccessories(): Map<String, String>
 suspend fun unlockAccessory(code: String)
 suspend fun equipAccessory(code: String, equip: Boolean)
 suspend fun askTutor(routeId: String?, message: String, history: List<Pair<String, String>>): String
 suspend fun getTutorConsent(): TutorConsent
 suspend fun getTutorSupport(routeId: String): TutorSupport
 suspend fun updateTutorConsent(granted: Boolean, tutorName: String, relation: String): TutorConsent
 suspend fun getDailyGoalDashboard(): DailyGoalDashboard
 suspend fun updateDailyGoalTarget(target: Int)
 suspend fun getDailyChallenge(): DailyChallenge
 suspend fun completeDailyChallenge(challengeId: String): DailyChallengeCompletion
 suspend fun getNotificationsDashboard(): NotificationsDashboard
 suspend fun saveNotificationPreferences(preferences: StudyPreferences): StudyPreferences
 suspend fun markNotificationAsRead(notificationId: String)
 suspend fun getAiPractice(routeId: String, nodeId: String): AiPracticeStatus
 suspend fun generateAiPractice(routeId: String, nodeId: String): String
 suspend fun answerAiQuestion(practiceId: String, questionId: String, optionId: String)
 suspend fun reportAiQuestion(practiceId: String, questionId: String, reason: String)
 suspend fun getAiQuestionHint(practiceId: String, questionId: String): QuestionHint
 suspend fun getFlashcards(routeId: String, nodeId: String): FlashcardDeck
 suspend fun postFlashcardAction(routeId: String, nodeId: String, revision: Long, action: String, cardId: String)
 suspend fun getVisualSummary(routeId: String, nodeId: String): VisualSummaryLookup
 suspend fun generateVisualSummary(routeId: String, nodeId: String)
 suspend fun downloadVisualSummaryPackage(routeId: String, nodeId: String, resourceId: String): ByteArray
 suspend fun reportVisualSummary(routeId: String, nodeId: String, resourceId: String, reason: String)
}

class DefaultRupiRemoteDataSource(
 private val sessionHolder: SessionClientHolder,
 private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : RupiRemoteDataSource {

 companion object {
  /**
   * Valida y codifica un segmento de ruta REST para prevenir path parameter injection (`/`, `?`, `#`, `..`).
   */
  fun safePathSegment(raw: String): String {
   val trimmed = raw.trim()
   val lowered = trimmed.lowercase(Locale.ROOT)
   require(
    trimmed.isNotEmpty() &&
     !trimmed.contains('/') &&
     !trimmed.contains('\\') &&
     !trimmed.contains('?') &&
     !trimmed.contains('#') &&
     !trimmed.contains("..") &&
     !lowered.contains("%2e") &&
     !lowered.contains("%2f") &&
     !lowered.contains("%5c") &&
     trimmed.none { it.code < 0x20 || it.code == 0x7F }
   ) { "Identificador de recurso inválido." }
   return URLEncoder.encode(trimmed, Charsets.UTF_8.name()).replace("+", "%20")
  }
 }

 override suspend fun login(serverUrl: String, username: String, password: String): RupiApi =
  withContext(ioDispatcher) {
   val client = RupiApi(serverUrl)
   client.login(username, password)
   sessionHolder.set(client)
   client
  }

 override suspend fun isDemoAvailable(serverUrl: String): Boolean = withContext(ioDispatcher) {
  try {
   RupiApi(serverUrl).demoAvailable()
  } catch (e: kotlinx.coroutines.CancellationException) {
   throw e
  } catch (_: Exception) {
   false
  }
 }

 override suspend fun loginDemo(serverUrl: String): RupiApi = withContext(ioDispatcher) {
  val client = RupiApi(serverUrl)
  client.loginDemo()
  sessionHolder.set(client)
  client
 }

 override suspend fun logout() {
  withContext(ioDispatcher) {
   try {
    sessionHolder.get()?.request("/api/v1/auth/logout", "POST")
   } finally {
    sessionHolder.clear()
   }
  }
 }

 override suspend fun getOfficialCatalog(): List<LearningRouteSummary> = withContext(ioDispatcher) {
  val entries = JSONArray(sessionHolder.require().request("/api/v1/student/learning-routes/official"))
  List(entries.length()) { index ->
   val item = entries.getJSONObject(index)
   LearningRouteSummary(
    versionRouteId = item.getString("versionRouteId"),
    title = item.getString("routeTitle"),
    gradeName = item.optString("gradeName"),
    areaName = item.optString("areaName"),
    totalNodes = item.getInt("totalNodes")
   )
  }
 }

 override suspend fun enrollOfficialRoute(routeId: String): RouteDetail = withContext(ioDispatcher) {
  val response = sessionHolder.require().request("/api/v1/student/learning-routes/${safePathSegment(routeId)}/enroll", "POST")
  RupiJsonMapper.parseRouteDetail(JSONObject(response))
 }

 override suspend fun getLearningRoutes(): List<LearningRouteSummary> = withContext(ioDispatcher) {
  val client = sessionHolder.require()
  RupiJsonMapper.parseLearningRoutes(JSONObject(client.request("/api/v1/student/learning-routes")))
 }

 override suspend fun joinRouteByCode(code: String): JoinRouteResult = withContext(ioDispatcher) {
  val client = sessionHolder.require()
  val json = JSONObject(
   client.request("/api/v1/student/learning-routes/join-by-code", "POST", JSONObject().put("code", code))
  )
  RupiJsonMapper.parseJoinRouteResult(json)
 }

 override suspend fun getRouteDetail(routeId: String): RouteDetail = withContext(ioDispatcher) {
  val client = sessionHolder.require()
  val safeRoute = safePathSegment(routeId)
  val json = JSONObject(client.request("/api/v1/student/learning-routes/$safeRoute"))
  RupiJsonMapper.parseRouteDetail(json)
 }

 override suspend fun searchRoutes(filters: RouteSearchFilters): RouteSearchResponse = withContext(ioDispatcher) {
  val json = JSONObject(sessionHolder.require().request("/api/v1/student/learning-routes/search${filters.toQueryString()}"))
  RupiJsonMapper.parseRouteSearch(json)
 }

 /** Igual que `fetchSubjectSuggestions` de la web: `?q=...&limit=6`. */
 override suspend fun getSubjectSuggestions(query: String, limit: Int): List<String> = withContext(ioDispatcher) {
  val params = mutableListOf<String>()
  val q = query.trim()
  if (q.isNotEmpty()) params += "q=" + RouteSearchFilters.encode(q)
  if (limit > 0) params += "limit=$limit"
  val qs = if (params.isEmpty()) "" else "?" + params.joinToString("&")
  RupiJsonMapper.parseStringArray(JSONArray(sessionHolder.require().request("/api/v1/student/learning-routes/suggestions$qs")))
 }

 override suspend fun enrollInRoute(routeId: String): RouteDetail = withContext(ioDispatcher) {
  val safeRoute = safePathSegment(routeId)
  RupiJsonMapper.parseRouteDetail(JSONObject(sessionHolder.require().request("/api/v1/student/learning-routes/$safeRoute/enroll", "POST")))
 }

 override suspend fun getRouteDiploma(routeId: String): RouteDiploma = withContext(ioDispatcher) {
  val safeRoute = safePathSegment(routeId)
  RupiJsonMapper.parseRouteDiploma(JSONObject(sessionHolder.require().request("/api/v1/student/learning-routes/$safeRoute/diploma")))
 }

 override suspend fun getNodeReview(routeId: String, nodeId: String): NodeReview = withContext(ioDispatcher) {
  RupiJsonMapper.parseNodeReview(JSONObject(sessionHolder.require().request(nodePath(routeId, nodeId, "review"))))
 }

 override suspend fun refreshReinforcement(routeId: String, nodeId: String): Reinforcement = withContext(ioDispatcher) {
  RupiJsonMapper.parseReinforcement(
   JSONObject(sessionHolder.require().request("${nodePath(routeId, nodeId, "reinforcements")}/refresh", "POST"))
  )
 }

 override suspend fun completeReinforcement(routeId: String, nodeId: String, resourceId: String) {
  withContext(ioDispatcher) {
   val safeResource = safePathSegment(resourceId)
   sessionHolder.require().request("${nodePath(routeId, nodeId, "reinforcements")}/$safeResource/complete", "PUT")
  }
 }

 override suspend fun getReminders(routeId: String): List<EvaluationReminder> = withContext(ioDispatcher) {
  val safeRoute = safePathSegment(routeId)
  RupiJsonMapper.parseReminders(JSONArray(sessionHolder.require().request("/api/v1/student/learning-routes/$safeRoute/reminders")))
 }

 override suspend fun markReminderRead(routeId: String, reminderId: String) {
  withContext(ioDispatcher) {
   val safeRoute = safePathSegment(routeId)
   val safeReminder = safePathSegment(reminderId)
   sessionHolder.require().request("/api/v1/student/learning-routes/$safeRoute/reminders/$safeReminder/read", "PUT")
  }
 }

 /** Como RouteCalendar.tsx: 404 o 403 significan "sin aula con fechas", no un error. */
 override suspend fun getStudentCalendar(routeId: String): RouteSchedule = withContext(ioDispatcher) {
  val safeRoute = safePathSegment(routeId)
  try {
   RupiJsonMapper.parseSchedule(JSONObject(sessionHolder.require().request("/api/v1/student/learning-routes/$safeRoute/calendar")))
  } catch (e: RupiHttpException) {
   if (e.status == 404 || e.status == 403) RouteSchedule.EMPTY else throw e
  }
 }

 override suspend fun getStudyResources(routeId: String): List<OfficialStudyResource> = withContext(ioDispatcher) {
  val safeRoute = safePathSegment(routeId)
  RupiJsonMapper.parseStudyResources(JSONArray(sessionHolder.require().request("/api/v1/student/learning-routes/$safeRoute/study-resources")))
 }

 /** `units/{unidad}/package` o `nodes/{parada}/package`, como `downloadUnitPackage` de la web. */
 override suspend fun downloadStudyPackage(routeId: String, key: String, isNode: Boolean): DownloadedPackage =
  withContext(ioDispatcher) {
   val path = if (isNode) nodePath(routeId, key, "package")
   else "/api/v1/student/learning-routes/${safePathSegment(routeId)}/units/${safePathSegment(key)}/package"
   sessionHolder.require().downloadPackage(path)
  }

 override suspend fun startLessonNode(routeId: String, nodeId: String): LessonDetail = withContext(ioDispatcher) {
  val client = sessionHolder.require()
  val json = JSONObject(client.request(nodePath(routeId, nodeId, "start"), "POST"))
  RupiJsonMapper.parseLessonDetail(json, client::resource)
 }

 override suspend fun answerQuestion(
  activityId: String,
  questionId: String,
  selectedOptionId: String
 ): QuestionFeedback = withContext(ioDispatcher) {
  val client = sessionHolder.require()
  val safeActivity = safePathSegment(activityId)
  val body = JSONObject().put("questionId", questionId).put("selectedOptionId", selectedOptionId)
  val json = JSONObject(client.request("/api/v1/student/activities/$safeActivity/questions/answer", "POST", body))
  RupiJsonMapper.parseQuestionFeedback(json, questionId)
 }

 override suspend fun completeNode(routeId: String, nodeId: String): NodeCompletionResult =
  withContext(ioDispatcher) {
   val client = sessionHolder.require()
   val json = JSONObject(client.request(nodePath(routeId, nodeId, "complete"), "POST"))
   RupiJsonMapper.parseNodeCompletion(json)
  }

 override suspend fun getExperience(): ExperienceSummary = withContext(ioDispatcher) {
  val json = JSONObject(sessionHolder.require().request("/api/v1/student/experience"))
  ExperienceSummary(totalXp = json.optInt("totalXp"))
 }

 override suspend fun getStreak(): StreakSummary = withContext(ioDispatcher) {
  val json = JSONObject(sessionHolder.require().request("/api/v1/student/streak"))
  StreakSummary(days = json.optInt("days"), atRisk = json.optBoolean("atRisk"))
 }

 /** `?sort=XP|RACHA` como fetchClassroomLeaderboard de la web. */
 override suspend fun getLeaderboard(sort: String, board: String): ClassroomLeaderboard = withContext(ioDispatcher) {
  val safeSort = if (sort == LeaderboardPrivacy.SORT_STREAK) LeaderboardPrivacy.SORT_STREAK else LeaderboardPrivacy.SORT_XP
  // `&board=` como la web: RUPI (top global) o el id de un roadmap de comunidad.
  val safeBoard = java.net.URLEncoder.encode(board.ifBlank { "RUPI" }, "UTF-8")
  val json = JSONObject(sessionHolder.require().request("/api/v1/student/leaderboard?sort=$safeSort&board=$safeBoard"))
  RupiJsonMapper.parseAchievements(JSONObject(), JSONObject(), json, JSONArray()).leaderboard
 }

 override suspend fun getLeaderboardPrivacy(): LeaderboardPrivacy = withContext(ioDispatcher) {
  RupiJsonMapper.parseLeaderboardPrivacy(JSONObject(sessionHolder.require().request("/api/v1/student/leaderboard/privacy")))
 }

 override suspend fun updateLeaderboardPrivacy(privacy: LeaderboardPrivacy): LeaderboardPrivacy = withContext(ioDispatcher) {
  val body = JSONObject()
   .put("mostrarEnClasificacion", privacy.mostrarEnClasificacion)
   .put("aliasPublico", privacy.aliasPublico?.trim()?.takeIf { it.isNotEmpty() } ?: JSONObject.NULL)
   .put("mostrarComo", privacy.mostrarComo)
  RupiJsonMapper.parseLeaderboardPrivacy(
   JSONObject(sessionHolder.require().request("/api/v1/student/leaderboard/privacy", "PUT", body))
  )
 }

 override suspend fun getBadges(): List<StudentBadge> = withContext(ioDispatcher) {
  val client = sessionHolder.require()
  val json = try {
   JSONArray(client.request("/api/v1/student/badges/catalog"))
  } catch (e: RupiHttpException) {
   // Solo un servidor anterior sin catálogo (404) cae en las insignias ganadas; cualquier otro error
   // (500, sin red, JSON roto) se muestra en Logros en vez de esconderse tras una lista incompleta.
   if (e.status != 404) throw e
   JSONArray(client.request("/api/v1/student/badges"))
  }
  RupiJsonMapper.parseAchievements(JSONObject(), JSONObject(), JSONObject(), json).badges
 }

 override suspend fun askTutor(routeId: String?, message: String, history: List<Pair<String, String>>): String =
  withContext(ioDispatcher) {
   val turns = JSONArray()
   history.forEach { (role, content) -> turns.put(JSONObject().put("role", role).put("content", content)) }
   val body = JSONObject().put("message", message).put("history", turns)
   if (routeId != null) body.put("routeId", routeId)
   val json = try {
    JSONObject(sessionHolder.require().request("/api/v1/student/tutor/chat", "POST", body))
   } catch (e: RupiHttpException) {
    // 403 = falta el permiso del apoderado (el servidor no envía el texto: include-message: never).
    if (e.status == 403) throw IllegalStateException(TutorConsent.BLOCKED_MESSAGE)
    throw e
   }
   json.optString("reply").ifBlank { throw IllegalStateException("Rupi no puede responder ahora. Inténtalo de nuevo en un momento.") }
  }

 /** HU-15: ante cualquier fallo (red, 4xx/5xx, JSON raro) Rupi guía con pistas, igual que la web. */
 override suspend fun getTutorSupport(routeId: String): TutorSupport = withContext(ioDispatcher) {
  try {
   val query = java.net.URLEncoder.encode(routeId, "UTF-8")
   RupiJsonMapper.parseTutorSupport(JSONObject(sessionHolder.require().request("/api/v1/student/tutor-support?routeId=$query")))
  } catch (e: kotlinx.coroutines.CancellationException) {
   throw e
  } catch (e: RupiSessionExpired) {
   throw e
  } catch (_: Exception) {
   TutorSupport.FALLBACK
  }
 }

 override suspend fun getTutorConsent(): TutorConsent = withContext(ioDispatcher) {
  RupiJsonMapper.parseTutorConsent(JSONObject(sessionHolder.require().request("/api/v1/student/tutor/consent")))
 }

 override suspend fun updateTutorConsent(granted: Boolean, tutorName: String, relation: String): TutorConsent =
  withContext(ioDispatcher) {
   val body = JSONObject().put("granted", granted).put("tutorName", tutorName).put("relation", relation)
   RupiJsonMapper.parseTutorConsent(
    JSONObject(sessionHolder.require().request("/api/v1/student/tutor/consent", "PUT", body))
   )
  }

 override suspend fun getProfileSummary(): ProfileSummary = withContext(ioDispatcher) {
  val json = JSONObject(sessionHolder.require().request("/api/v1/student/dashboard/summary"))
  val student = json.optJSONObject("student") ?: JSONObject()
  val metrics = json.optJSONObject("metrics") ?: JSONObject()
  ProfileSummary(
   studentName = student.optString("studentName"),
   schoolName = student.optString("schoolName"),
   gradeName = student.optString("gradeName"),
   completedLessons = metrics.optInt("totalCompletedLessons"),
   pendingLessons = metrics.optInt("totalPendingLessons"),
   enrolledLessons = metrics.optInt("totalEnrolledLessons"),
   completionPercentage = metrics.optInt("overallCompletionPercentage"),
   lessonsCompletedToday = metrics.optInt("lessonsCompletedToday"),
   streakDays = metrics.optInt("currentStreakDays"),
   totalXp = metrics.optInt("totalXp")
  )
 }

 override suspend fun getDailyGoalDashboard(): DailyGoalDashboard = withContext(ioDispatcher) {
  val client = sessionHolder.require()
  val overviewJson = JSONObject(client.request("/api/v1/student/daily-goal"))
  val comparisonJson = JSONObject(client.request("/api/v1/student/daily-goal/comparison"))
  RupiJsonMapper.parseDailyGoalDashboard(overviewJson, comparisonJson)
 }

 override suspend fun getEquippedAccessories(): Map<String, String> = withContext(ioDispatcher) {
  RupiJsonMapper.parseEquippedAccessories(JSONObject(sessionHolder.require().request("/api/v1/student/accessories/equipped")))
 }

 override suspend fun getWardrobe(): Wardrobe = withContext(ioDispatcher) {
  RupiJsonMapper.parseWardrobe(JSONObject(sessionHolder.require().request("/api/v1/student/accessories")))
 }

 override suspend fun unlockAccessory(code: String) {
  withContext(ioDispatcher) {
   sessionHolder.require().request("/api/v1/student/accessories/${safePathSegment(code)}/unlock", "POST")
  }
 }

 override suspend fun equipAccessory(code: String, equip: Boolean) {
  withContext(ioDispatcher) {
   sessionHolder.require().request("/api/v1/student/accessories/${safePathSegment(code)}/equip?equip=$equip", "PUT")
  }
 }

 override suspend fun updateDailyGoalTarget(target: Int) {
  withContext(ioDispatcher) {
   require(target in 1..20) { "La meta diaria debe estar entre 1 y 20 lecciones." }
   sessionHolder.require().request("/api/v1/student/daily-goal/target?target=$target", "PUT")
  }
 }

 override suspend fun getDailyChallenge(): DailyChallenge = withContext(ioDispatcher) {
  val json = JSONObject(sessionHolder.require().request("/api/v1/student/daily-challenge"))
  RupiJsonMapper.parseDailyChallenge(json)
 }

 override suspend fun completeDailyChallenge(challengeId: String): DailyChallengeCompletion =
  withContext(ioDispatcher) {
   val safeChallenge = safePathSegment(challengeId)
   val json = JSONObject(sessionHolder.require().request("/api/v1/student/daily-challenge/$safeChallenge/complete", "POST"))
   DailyChallengeCompletion(rupiMessage = json.getString("rupiMessage"))
  }

 override suspend fun getNotificationsDashboard(): NotificationsDashboard = withContext(ioDispatcher) {
  val client = sessionHolder.require()
  val statusJson = JSONObject(client.request("/api/v1/student/notifications/preferences"))
  val inboxJson = JSONObject(client.request("/api/v1/student/notifications"))
  RupiJsonMapper.parseNotificationsDashboard(statusJson, inboxJson)
 }

 override suspend fun saveNotificationPreferences(preferences: StudyPreferences): StudyPreferences =
  withContext(ioDispatcher) {
   val body = RupiJsonMapper.preferencesToJson(preferences)
   val json = JSONObject(sessionHolder.require().request("/api/v1/student/notifications/preferences", "PUT", body))
   RupiJsonMapper.parsePreferences(json.getJSONObject("preferences"))
  }

 override suspend fun markNotificationAsRead(notificationId: String) {
  withContext(ioDispatcher) {
   val safeId = safePathSegment(notificationId)
   sessionHolder.require().request("/api/v1/student/notifications/$safeId/read", "PUT")
  }
 }

 private fun nodePath(routeId: String, nodeId: String, suffix: String) =
  "/api/v1/student/learning-routes/${safePathSegment(routeId)}/nodes/${safePathSegment(nodeId)}/$suffix"

 override suspend fun getAiPractice(routeId: String, nodeId: String): AiPracticeStatus = withContext(ioDispatcher) {
  val json = JSONObject(sessionHolder.require().request(nodePath(routeId, nodeId, "ai-quiz")))
  RupiJsonMapper.parseAiPracticeStatus(json)
 }

 override suspend fun generateAiPractice(routeId: String, nodeId: String): String = withContext(ioDispatcher) {
  val client = sessionHolder.require()
  val json = JSONObject(
   client.request(nodePath(routeId, nodeId, "ai-quiz"), "POST", JSONObject().put("requestId", client.requestId(nodeId)))
  )
  val status = json.optString("status")
  if (status != "GENERANDO") client.pending.remove(nodeId)
  status
 }

 override suspend fun answerAiQuestion(practiceId: String, questionId: String, optionId: String) {
  withContext(ioDispatcher) {
   val safePractice = safePathSegment(practiceId)
   sessionHolder.require().request(
    "/api/v1/student/ai-quizzes/$safePractice/answers",
    "POST",
    JSONObject().put("questionId", questionId).put("optionId", optionId)
   )
  }
 }

 override suspend fun reportAiQuestion(practiceId: String, questionId: String, reason: String) {
  withContext(ioDispatcher) {
   val safePractice = safePathSegment(practiceId)
   sessionHolder.require().request(
    "/api/v1/student/ai-quizzes/$safePractice/reports",
    "POST",
    JSONObject().put("questionId", questionId).put("reason", reason)
   )
  }
 }

 override suspend fun getAiQuestionHint(practiceId: String, questionId: String): QuestionHint =
  withContext(ioDispatcher) {
   val safePractice = safePathSegment(practiceId)
   val safeQuestion = safePathSegment(questionId)
   val json = JSONObject(
    sessionHolder.require().request("/api/v1/student/ai-quizzes/$safePractice/questions/$safeQuestion/hint", "POST")
   )
   RupiJsonMapper.parseQuestionHint(json)
  }

 override suspend fun getFlashcards(routeId: String, nodeId: String): FlashcardDeck = withContext(ioDispatcher) {
  val json = JSONObject(sessionHolder.require().request(nodePath(routeId, nodeId, "flashcards")))
  RupiJsonMapper.parseFlashcardDeck(json)
 }

 override suspend fun postFlashcardAction(
  routeId: String,
  nodeId: String,
  revision: Long,
  action: String,
  cardId: String
 ) {
  withContext(ioDispatcher) {
   val body = JSONObject()
    .put("requestId", UUID.randomUUID().toString())
    .put("revision", revision)
    .put("action", action)
    .put("cardId", cardId)
   sessionHolder.require().request(nodePath(routeId, nodeId, "flashcards"), "POST", body)
  }
 }

 override suspend fun getVisualSummary(routeId: String, nodeId: String): VisualSummaryLookup =
  withContext(ioDispatcher) {
   val json = JSONObject(sessionHolder.require().request(nodePath(routeId, nodeId, "visual-summary")))
   RupiJsonMapper.parseVisualSummaryResponse(json)
  }

 override suspend fun generateVisualSummary(routeId: String, nodeId: String) {
  withContext(ioDispatcher) {
   sessionHolder.require().request(
    nodePath(routeId, nodeId, "visual-summary"),
    "POST",
    JSONObject().put("requestId", UUID.randomUUID().toString())
   )
  }
 }

 override suspend fun downloadVisualSummaryPackage(routeId: String, nodeId: String, resourceId: String): ByteArray =
  withContext(ioDispatcher) {
   val safeResource = safePathSegment(resourceId)
   sessionHolder.require().download("${nodePath(routeId, nodeId, "visual-summary")}/$safeResource/package")
  }

 override suspend fun reportVisualSummary(routeId: String, nodeId: String, resourceId: String, reason: String) {
  withContext(ioDispatcher) {
   val safeResource = safePathSegment(resourceId)
   sessionHolder.require().request(
    "${nodePath(routeId, nodeId, "visual-summary")}/$safeResource/report",
    "POST",
    JSONObject().put("reason", reason)
   )
  }
 }
}
