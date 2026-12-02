package pe.rupi.mobile

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import pe.rupi.mobile.data.model.DailyChallenge
import pe.rupi.mobile.data.model.LearningRouteSummary
import pe.rupi.mobile.data.model.QuestionFeedback
import pe.rupi.mobile.data.model.RouteNode
import pe.rupi.mobile.data.model.RouteNodeState
import pe.rupi.mobile.data.model.RupiSessionExpired
import pe.rupi.mobile.data.model.NotificationInbox
import pe.rupi.mobile.data.model.NotificationPreferencesStatus
import pe.rupi.mobile.data.model.NotificationsDashboard
import pe.rupi.mobile.data.model.StudyPreferences
import pe.rupi.mobile.data.remote.SessionClientHolder
import pe.rupi.mobile.data.repository.DefaultAuthRepository
import pe.rupi.mobile.data.repository.DefaultGamificationRepository
import pe.rupi.mobile.data.repository.DefaultLearningRepository
import pe.rupi.mobile.data.repository.DefaultNotificationRepository
import pe.rupi.mobile.data.repository.DefaultStudyResourcesRepository
import pe.rupi.mobile.data.repository.SessionState
import pe.rupi.mobile.ui.viewmodel.GamificationViewModel
import pe.rupi.mobile.ui.viewmodel.NotificationsViewModel
import pe.rupi.mobile.ui.viewmodel.RouteLessonViewModel
import pe.rupi.mobile.ui.viewmodel.StudyResourcesViewModel
import pe.rupi.mobile.ui.viewmodel.TopicsViewModel

class MvvmViewModelsTest {

 @get:Rule
 val mainDispatcherRule = MainDispatcherRule()

 @Test
 fun `NotificationsViewModel exige categoria marcada antes de activar avisos en Android`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val alerts = FakeSessionAlertsDataSource()
  val sessionHolder = SessionClientHolder()
  val authRepo = DefaultAuthRepository(remote, sessionHolder, alerts)
  val notifRepo = DefaultNotificationRepository(remote, sessionHolder, alerts, mainDispatcherRule.testDispatcher)
  val vm = NotificationsViewModel(notifRepo, authRepo)

  vm.savePreferences(
   StudyPreferences(
    dailyGoal = 2,
    goals = false,
    evaluations = false,
    system = true,
    remindAt = "18:00",
    quietFrom = "21:00",
    quietUntil = "07:00",
    revision = 1L
   ),
   hasSystemNotificationPermission = true
  )

  assertEquals(0, remote.savePrefsCalls)
  assertTrue(vm.uiState.value.notice?.text?.contains("marca también qué avisos quieres") == true)
 }

 @Test
 fun `RouteLessonViewModel maneja 401 HU-43 propagando RupiSessionExpired a AuthRepository`() = runTest {
  val remote = FakeRupiRemoteDataSource().apply {
   startLessonHandler = { _, _ -> throw RupiSessionExpired("Tu cuenta se abrió en la web", otherDevice = true) }
  }
  val alerts = FakeSessionAlertsDataSource()
  val sessionHolder = SessionClientHolder()
  val authRepo = DefaultAuthRepository(remote, sessionHolder, alerts)
  val learningRepo = DefaultLearningRepository(remote)
  val vm = RouteLessonViewModel(learningRepo, authRepo)

  vm.openLesson(
   LearningRouteSummary("r-1", "Matemática"),
   RouteNode("n-1", "Sumas", 1, RouteNodeState.DISPONIBLE)
  )

  val session = authRepo.sessionState.value
  assertTrue(session is SessionState.Unauthenticated)
  assertEquals("Tu cuenta se abrió en la web", (session as SessionState.Unauthenticated).notice)
  assertTrue(alerts.disableCalls >= 1)
 }

 @Test
 fun `RouteLessonViewModel conserva respuestas de la parada y las limpia al cambiar de nodo`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val alerts = FakeSessionAlertsDataSource()
  val sessionHolder = SessionClientHolder()
  val authRepo = DefaultAuthRepository(remote, sessionHolder, alerts)
  val vm = RouteLessonViewModel(DefaultLearningRepository(remote), authRepo)
  val route = LearningRouteSummary("r-1", "Comunicación")
  val node1 = RouteNode("n-1", "Lectura 1", 1, RouteNodeState.DISPONIBLE)
  val node2 = RouteNode("n-2", "Lectura 2", 2, RouteNodeState.DISPONIBLE)

  vm.openLesson(route, node1)
  remote.answerQuestionHandler = { _, question, option ->
   pe.rupi.mobile.data.model.QuestionFeedback(question, option == "opt-a", "opt-a", "")
  }
  vm.submitLessonAnswer(route, node1, "act-1", "q-1", "opt-b")
  val firstTry = vm.lessonState.value.answers.getValue("q-1")
  assertFalse(firstTry.isCorrect)
  assertEquals("opt-b", firstTry.selectedOptionId)
  vm.submitLessonAnswer(route, node1, "act-1", "q-1", "opt-a")
  assertTrue(vm.lessonState.value.answers.getValue("q-1").isCorrect)
  assertEquals("opt-a", vm.lessonState.value.answers.getValue("q-1").selectedOptionId)

  vm.openLesson(route, node2)
  assertFalse(vm.lessonState.value.answers.containsKey("q-1"))
  assertEquals("n-2", vm.lessonState.value.node?.id)
 }

 @Test
 fun `GamificationViewModel no pierde los logros si se pide la meta diaria mientras cargan`() = runTest {
  val remote = FakeRupiRemoteDataSource().apply { leaderboardDelayMs = 100 }
  val authRepo = DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource())
  val vm = GamificationViewModel(DefaultGamificationRepository(remote), authRepo)

  // Es lo que hace la pantalla principal al abrirse: pide los logros y enseguida la meta del día.
  vm.loadAchievements()
  vm.loadDailyGoal()
  testScheduler.advanceUntilIdle()

  assertFalse("Los logros no deben quedarse cargando para siempre", vm.achievementsState.value.isLoading)
  assertTrue("Los logros deben terminar de cargar", vm.achievementsState.value.overview != null)
  assertTrue("La meta diaria también debe cargar", vm.dailyGoalState.value.dashboard != null)
 }

 @Test
 fun `GamificationViewModel reinicia respuestas si cambia el dia del reto`() = runTest {
  var day = "2026-11-11"
  val remote = FakeRupiRemoteDataSource().apply {
   dailyChallengeHandler = {
    DailyChallenge(
     id = "ch-$day",
     date = day,
     activityVersionId = "av-$day",
     skill = "COMPRENSION_LECTORA",
     estimatedMinutes = 5,
     experienceReward = 30,
     title = "Reto $day",
     description = "Desc",
     readingText = "Texto",
     isCompleted = false,
     answeredToday = emptyMap(),
     questions = emptyList()
    )
   }
  }
  val authRepo = DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource())
  val vm = GamificationViewModel(DefaultGamificationRepository(remote), authRepo)

  vm.loadDailyChallenge()
  vm.submitChallengeAnswer("av-2026-11-11", "q-day1", "opt-1")
  assertTrue(vm.dailyChallengeState.value.answers.containsKey("q-day1"))

  day = "2026-11-12"
  vm.loadDailyChallenge(force = true)
  assertNull(vm.dailyChallengeState.value.answers["q-day1"])
  assertEquals("2026-11-12", vm.dailyChallengeState.value.activeDay)
 }

 @Test
 fun `TopicsViewModel rechaza codigo en blanco sin invocar repositorio`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val authRepo = DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource())
  val learningRepo = DefaultLearningRepository(remote)
  val vm = TopicsViewModel(learningRepo, authRepo)

  var joinedCalled = false
  vm.joinByCode("   ") { joinedCalled = true }

  assertFalse(joinedCalled)
  assertTrue(vm.uiState.value.notice?.text?.contains("Escribe el código") == true)
 }

 @Test
 fun `GamificationViewModel valida rango de meta diaria entre 1 y 20`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val authRepo = DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource())
  val gamificationRepo = DefaultGamificationRepository(remote)
  val vm = GamificationViewModel(gamificationRepo, authRepo)

  vm.updateDailyTarget(0)
  assertTrue(vm.dailyGoalState.value.notice?.text?.contains("entre 1 y 20") == true)

  vm.updateDailyTarget(25)
  assertTrue(vm.dailyGoalState.value.notice?.text?.contains("entre 1 y 20") == true)
 }

 @Test
 fun `RouteLessonViewModel rechaza comprobacion si alternativa esta en blanco`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val authRepo = DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource())
  val learningRepo = DefaultLearningRepository(remote)
  val vm = RouteLessonViewModel(learningRepo, authRepo)

  val route = LearningRouteSummary("r-1", "Matemática")
  val node = RouteNode("n-1", "Sumas", 1, RouteNodeState.DISPONIBLE)

  vm.submitLessonAnswer(route, node, "act-1", "q-1", "")
  assertTrue(vm.lessonState.value.notice?.text?.contains("Elige una alternativa") == true)
 }

 @Test
 fun `StudyResourcesViewModel reinicia todos los estados en clear`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val authRepo = DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource())
  val repo = DefaultStudyResourcesRepository(remote, FakeLocalSummaryDataSource())
  val vm = StudyResourcesViewModel(repo, authRepo)

  vm.showTtsMissingNoticeOnCurrentScreen()
  assertTrue(vm.aiPracticeState.value.notice != null)
  assertTrue(vm.flashcardsState.value.notice != null)
  assertTrue(vm.visualSummaryState.value.notice != null)
  assertTrue(vm.savedSummariesState.value.notice != null)

  vm.clear()
  assertNull(vm.aiPracticeState.value.notice)
  assertNull(vm.flashcardsState.value.notice)
  assertNull(vm.visualSummaryState.value.notice)
  assertNull(vm.savedSummariesState.value.notice)
 }

 private fun dashboardConAvisos(system: Boolean) = NotificationsDashboard(
  status = NotificationPreferencesStatus(1, StudyPreferences(2, true, true, system, "18:00", "21:00", "07:00", 1L)),
  inbox = NotificationInbox(quiet = false, system = system, items = emptyList())
 )

 @Test
 fun `al iniciar sesion se reactivan los avisos si el servidor los tiene activos`() = runTest {
  val remote = FakeRupiRemoteDataSource().apply { notificationsDashboard = dashboardConAvisos(true) }
  val alerts = FakeSessionAlertsDataSource()
  val auth = DefaultAuthRepository(remote, SessionClientHolder(), alerts)

  auth.login("http://10.0.2.2:8081", "estudiante.demo", "x")

  assertEquals(1, alerts.enableCalls)
  assertEquals(0, alerts.disableCalls)
  assertEquals(SessionState.Authenticated, auth.sessionState.value)
 }

 @Test
 fun `al iniciar sesion se borra lo guardado si la cuenta no quiere avisos o falta el permiso`() = runTest {
  val sinAvisos = FakeSessionAlertsDataSource()
  DefaultAuthRepository(FakeRupiRemoteDataSource().apply { notificationsDashboard = dashboardConAvisos(false) }, SessionClientHolder(), sinAvisos)
   .login("http://10.0.2.2:8081", "otro", "x")
  assertEquals(0, sinAvisos.enableCalls)
  assertEquals(1, sinAvisos.disableCalls)

  val sinPermiso = FakeSessionAlertsDataSource().apply { allowed = false }
  DefaultAuthRepository(FakeRupiRemoteDataSource().apply { notificationsDashboard = dashboardConAvisos(true) }, SessionClientHolder(), sinPermiso)
   .login("http://10.0.2.2:8081", "otro", "x")
  assertEquals(0, sinPermiso.enableCalls)
  assertEquals(1, sinPermiso.disableCalls)
 }

 @Test
 fun `al abrir la app con sesion guardada se renueva su vencimiento`() = runTest {
  val alerts = FakeSessionAlertsDataSource().apply { restoredClient = pe.rupi.mobile.data.remote.RupiApi("http://10.0.2.2:8081") }
  val auth = DefaultAuthRepository(FakeRupiRemoteDataSource(), SessionClientHolder(), alerts)

  assertTrue(auth.restoreInitialSession())
  assertEquals(1, alerts.renewCalls)
 }

 @Test
 fun `StudyResourcesViewModel no deja las tarjetas cargando si se abre otro recurso mientras cargan`() = runTest {
  val remote = FakeRupiRemoteDataSource().apply { flashcardsDelayMs = 100 }
  val authRepo = DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource())
  val vm = StudyResourcesViewModel(DefaultStudyResourcesRepository(remote, FakeLocalSummaryDataSource()), authRepo)
  val topic = pe.rupi.mobile.data.model.StudyTopic("r1", "n1", "Parada", "Ruta")

  // El niño abre las tarjetas y, antes de que carguen, pasa al resumen visual.
  vm.loadFlashcards(topic, force = true)
  vm.loadVisualSummary(topic, force = true)
  testScheduler.advanceUntilIdle()

  assertFalse("Las tarjetas no deben quedarse cargando para siempre", vm.flashcardsState.value.isLoading)
  assertTrue("Las tarjetas deben terminar de cargar", vm.flashcardsState.value.deck != null)
  assertFalse(vm.visualSummaryState.value.isLoading)
 }

 @Test
 fun `RouteLessonViewModel no deja el detalle de la ruta cargando si se abre una leccion mientras carga`() = runTest {
  val remote = FakeRupiRemoteDataSource().apply { routeDetailDelayMs = 100 }
  val authRepo = DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource())
  val vm = RouteLessonViewModel(DefaultLearningRepository(remote), authRepo)
  val route = LearningRouteSummary("r-1", "Ruta")
  val node = RouteNode("n-1", "Parada", 1, RouteNodeState.DISPONIBLE)

  // El niño abre la ruta y, antes de que cargue su camino, toca una parada.
  vm.loadRouteDetail(route, force = true)
  vm.openLesson(route, node, force = true)
  testScheduler.advanceUntilIdle()

  assertFalse("El camino no debe quedarse cargando para siempre", vm.routeDetailState.value.isLoading)
  assertTrue("El camino debe terminar de cargar", vm.routeDetailState.value.detail != null)
  assertTrue("La lección debe cargar", vm.lessonState.value.lesson != null)
 }

 private fun gamificationVm(remote: FakeRupiRemoteDataSource) = GamificationViewModel(
  DefaultGamificationRepository(remote),
  DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource())
 )

 @Test
 fun `el armario carga lo del servidor y deja un solo accesorio puesto por tipo`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val vm = gamificationVm(remote)

  vm.loadWardrobe()
  testScheduler.advanceUntilIdle()
  assertEquals(580, vm.wardrobeState.value.wardrobe?.totalXp)
  assertTrue(vm.wardrobeState.value.wardrobe!!.equippedByType.isEmpty())

  vm.equipAccessory("CHULLO_ANDINO", true)
  testScheduler.advanceUntilIdle()
  vm.equipAccessory("PONCHO_CUSQUENO", true)
  testScheduler.advanceUntilIdle()
  assertEquals(
   mapOf("SOMBRERO" to "CHULLO_ANDINO", "VESTIMENTA" to "PONCHO_CUSQUENO"),
   vm.wardrobeState.value.wardrobe!!.equippedByType
  )

  vm.equipAccessory("CHULLO_ANDINO", false)
  testScheduler.advanceUntilIdle()
  assertEquals(mapOf("VESTIMENTA" to "PONCHO_CUSQUENO"), vm.wardrobeState.value.wardrobe!!.equippedByType)
  assertNull(vm.wardrobeState.value.busyCode)
 }

 @Test
 fun `desbloquear con XP suficiente funciona y sin XP muestra lo que dice el servidor`() = runTest {
  val remote = FakeRupiRemoteDataSource().apply { wardrobeXp = 100 }
  val vm = gamificationVm(remote)
  vm.loadWardrobe()
  testScheduler.advanceUntilIdle()

  vm.unlockAccessory("CORONA_INTI")
  testScheduler.advanceUntilIdle()
  assertTrue(vm.wardrobeState.value.notice?.text?.contains("Necesitas 350 XP") == true)
  assertFalse(vm.wardrobeState.value.wardrobe!!.items.first { it.code == "CORONA_INTI" }.unlocked)
  assertNull(vm.wardrobeState.value.busyCode)

  remote.wardrobeXp = 580
  vm.unlockAccessory("CORONA_INTI")
  testScheduler.advanceUntilIdle()
  assertTrue(vm.wardrobeState.value.wardrobe!!.items.first { it.code == "CORONA_INTI" }.unlocked)
  assertNull(vm.wardrobeState.value.notice)
 }

 @Test
 fun `no se puede equipar un accesorio bloqueado y clear vacia el armario`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val vm = gamificationVm(remote)
  vm.loadWardrobe()
  testScheduler.advanceUntilIdle()

  vm.equipAccessory("CAPA_SUPER_RUPI", true)
  testScheduler.advanceUntilIdle()
  assertTrue(vm.wardrobeState.value.notice?.text?.contains("desbloquear") == true)
  assertTrue(vm.wardrobeState.value.wardrobe!!.equippedByType.isEmpty())

  vm.clear()
  assertNull(vm.wardrobeState.value.wardrobe)
 }
}
