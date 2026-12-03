package pe.rupi.mobile

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsetsController
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import pe.rupi.mobile.data.model.RouteNodeState
import pe.rupi.mobile.data.repository.SessionState
import pe.rupi.mobile.ui.components.EquippedLook
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.screens.mountLoginScreen
import pe.rupi.mobile.ui.screens.mountTopicsScreen
import pe.rupi.mobile.ui.screens.renderAchievementsBody
import pe.rupi.mobile.ui.screens.renderAiPracticeBody
import pe.rupi.mobile.ui.screens.StudentIdentity
import pe.rupi.mobile.ui.screens.TutorSession
import pe.rupi.mobile.ui.screens.TutorConsentActions
import pe.rupi.mobile.ui.screens.TutorConsentStore
import pe.rupi.mobile.ui.screens.refreshStudentGreetings
import pe.rupi.mobile.ui.screens.renderProfileBadges
import pe.rupi.mobile.ui.screens.renderQuestsLive
import pe.rupi.mobile.ui.screens.renderProfileNotices
import pe.rupi.mobile.ui.screens.renderProfileSummary
import pe.rupi.mobile.ui.screens.renderDailyChallengeBody
import pe.rupi.mobile.ui.screens.renderDailyGoalBody
import pe.rupi.mobile.ui.screens.renderFlashcardsBody
import pe.rupi.mobile.ui.screens.renderLessonBody
import pe.rupi.mobile.ui.screens.renderNotificationsBody
import pe.rupi.mobile.ui.screens.renderRouteDetailBody
import pe.rupi.mobile.ui.screens.renderSavedSummariesBody
import pe.rupi.mobile.ui.screens.renderWardrobeBody
import pe.rupi.mobile.ui.screens.renderCompletedBody
import pe.rupi.mobile.ui.screens.renderRoadmapsBody
import pe.rupi.mobile.ui.screens.IncaEventCard
import pe.rupi.mobile.ui.screens.IncaEventStatus
import pe.rupi.mobile.ui.screens.renderSavedSummaryDetailBody
import pe.rupi.mobile.ui.screens.renderCaminoRoadmap
import pe.rupi.mobile.ui.screens.renderVisualSummaryBody
import pe.rupi.mobile.ui.screens.showHintDialog
import pe.rupi.mobile.ui.state.NavDestination
import pe.rupi.mobile.ui.state.NoticeMessage
import pe.rupi.mobile.ui.state.NoticeTone
import pe.rupi.mobile.ui.state.NotificationEffect
import pe.rupi.mobile.ui.viewmodel.AuthViewModel
import pe.rupi.mobile.ui.viewmodel.ExploreViewModel
import pe.rupi.mobile.ui.viewmodel.GamificationViewModel
import pe.rupi.mobile.ui.viewmodel.NavigationViewModel
import pe.rupi.mobile.ui.viewmodel.NotificationsViewModel
import pe.rupi.mobile.ui.viewmodel.RouteLessonViewModel
import pe.rupi.mobile.ui.viewmodel.StudyResourcesViewModel
import pe.rupi.mobile.ui.viewmodel.TopicsViewModel

/**
 * Capa View principal en arquitectura MVVM + Repository.
 * Observa StateFlow/SharedFlow de los ViewModels y delega toda lógica de negocio y red.
 */
class MainActivity : ComponentActivity() {

 private val container by lazy { (application as RupiApplication).container }
 private val navigationVm: NavigationViewModel by viewModels { container.viewModelFactory }
 private val authVm: AuthViewModel by viewModels { container.viewModelFactory }
 private val topicsVm: TopicsViewModel by viewModels { container.viewModelFactory }
 private val routeLessonVm: RouteLessonViewModel by viewModels { container.viewModelFactory }
 private val gamificationVm: GamificationViewModel by viewModels { container.viewModelFactory }
 private val notificationsVm: NotificationsViewModel by viewModels { container.viewModelFactory }
 private val studyResourcesVm: StudyResourcesViewModel by viewModels { container.viewModelFactory }
 private val exploreVm: ExploreViewModel by viewModels { container.viewModelFactory }
 private val routeToolsVm: pe.rupi.mobile.ui.viewmodel.RouteToolsViewModel by viewModels { container.viewModelFactory }
 private var exploreViews: pe.rupi.mobile.ui.screens.ExploreViews? = null
 private var reviewLibraryViews: pe.rupi.mobile.ui.screens.ReviewLibraryViews? = null
 private var reviewProgress = pe.rupi.mobile.ui.screens.ReviewPracticeProgress()
 private var calendarSelection = pe.rupi.mobile.ui.screens.CalendarSelection()
 private var downloadsByNode = false

 private var voice: RupiVoice? = null
 private lateinit var scaffold: ScreenScaffold

 private var mountedDestination: NavDestination? = null
 private var topicsRoutesContainer: LinearLayout? = null
 private var topicsTab: Int = 0
 private var wardrobeTab: Int = 0
 private var incaEventCard: android.view.View? = null
 private var roadmapsCommunity: Boolean = false
 private var profileNoticesHost: android.widget.LinearLayout? = null
 private var profileBadgesHost: android.widget.LinearLayout? = null
 private var questsHost: android.widget.LinearLayout? = null
 private var challengeHost: android.widget.LinearLayout? = null
 private var profileSummaryHost: android.widget.LinearLayout? = null
 private var lastRenderedRoutesLoaded: Boolean = false
 private var lastRenderedRoutes: Any? = null
 private var lastRenderedRouteDetail: Any? = null
 private var lastRenderedLessonSignature: Any? = null
 private var lessonStepIndex: Int = 0
 private var lessonStepKey: String? = null
 private var lastRenderedAchievements: Any? = null
 /** Enlace de la web pendiente de abrir (llega antes de iniciar sesión o antes de cargar las rutas). */
 private var pendingDeepLink: pe.rupi.mobile.data.model.DeepLink? = null
 private var pendingReviewSlug: String? = null
 private var pendingChallengeDate: String? = null

 private fun captureDeepLink(intent: android.content.Intent?): Boolean {
  val data = intent?.data ?: return false
  val link = pe.rupi.mobile.data.model.DeepLinks.fromUri(data.scheme, data.host, data.encodedPath, BuildConfig.RUPI_DEEP_LINK_HOST)
   ?: return false
  pendingDeepLink = link
  return true
 }

 /** Abre el enlace pendiente cuando ya hay sesión y rutas; si falta algo, espera a que llegue. */
 private fun resolveDeepLink() {
  val link = pendingDeepLink ?: return
  if (authVm.sessionState.value !is SessionState.Authenticated) {
   if (link != pe.rupi.mobile.data.model.DeepLink.Login && navigationVm.current is NavDestination.Login) {
    scaffold.showLocalNotice(pe.rupi.mobile.data.model.DeepLinks.LOGIN_FIRST)
   }
   if (link == pe.rupi.mobile.data.model.DeepLink.Login) pendingDeepLink = null
   return
  }
  val routes = topicsVm.uiState.value
  val needsRoutes = link is pe.rupi.mobile.data.model.DeepLink.Camino && link.ref.isNotEmpty() ||
   link is pe.rupi.mobile.data.model.DeepLink.Review
  if (needsRoutes && !routes.routesLoaded) {
   if (!routes.isLoading) topicsVm.loadRoutes()
   return
  }
  pendingDeepLink = null
  pendingAutoResumeRoute = false
  when (link) {
   pe.rupi.mobile.data.model.DeepLink.Login -> Unit
   is pe.rupi.mobile.data.model.DeepLink.Camino -> {
    topicsTab = 0
    if (link.ref.isEmpty()) {
     navigationVm.resetTo(NavDestination.Topics)
    } else {
     val route = pe.rupi.mobile.data.model.DeepLinks.findRoute(routes.routes, link.ref)
     navigationVm.resetTo(NavDestination.Topics)
     if (route != null) {
      saveLastRouteId(route.versionRouteId)
      routeLessonVm.loadRouteDetail(route, force = true)
      renderTopicsRoutes()
     } else {
      scaffold.showLocalNotice(pe.rupi.mobile.data.model.DeepLinks.ROUTE_NOT_FOUND, NoticeTone.ERROR)
     }
    }
   }
   is pe.rupi.mobile.data.model.DeepLink.Profile -> {
    topicsTab = 4
    navigationVm.resetTo(NavDestination.Topics)
    if (pe.rupi.mobile.data.model.DeepLinks.isForeignProfile(link.alias, authVm.currentUsername())) {
     scaffold.showLocalNotice(pe.rupi.mobile.data.model.DeepLinks.PROFILE_NOT_FOUND, NoticeTone.ERROR)
    }
   }
   is pe.rupi.mobile.data.model.DeepLink.DailyChallenge -> {
    navigationVm.resetTo(NavDestination.Topics)
    pendingChallengeDate = link.date.takeIf { it.isNotEmpty() }
    lastRenderedChallengeSignature = null
    gamificationVm.loadDailyChallenge(force = true)
    navigationVm.navigateTo(NavDestination.DailyChallenge)
   }
   is pe.rupi.mobile.data.model.DeepLink.Review -> {
    navigationVm.resetTo(NavDestination.Topics)
    pendingReviewSlug = link.slug.takeIf { it.isNotEmpty() }
    openReviewLibrary()
    resolveReviewSlug()
   }
  }
 }

 /** /repaso/<slug>: cuando cargan los temas se abre el de ese slug (la primera ruta que lo tenga gana). */
 private fun resolveReviewSlug() {
  val slug = pendingReviewSlug ?: return
  val state = routeToolsVm.reviewTopics.value
  if (state.isLoading) return
  val topics = state.data ?: if (state.error != null) emptyList() else return
  pendingReviewSlug = null
  val topic = topics.firstOrNull { it.slug == slug }
  if (topic != null) openReview(topic)
  else if (state.error == null) scaffold.showLocalNotice(pe.rupi.mobile.data.model.DeepLinks.REVIEW_NOT_FOUND, NoticeTone.ERROR)
 }

 /** /reto-diario/<fecha>: solo existe el reto de hoy; otra fecha (o una inválida) se avisa como la web. */
 private fun checkChallengeDate(challenge: pe.rupi.mobile.data.model.DailyChallenge?) {
  val requested = pendingChallengeDate ?: return
  if (challenge == null) return
  pendingChallengeDate = null
  val loaded = pe.rupi.mobile.data.model.DeepLinks.challengeDateFromIso(challenge.date)
  if (pe.rupi.mobile.data.model.DeepLinks.normalizeChallengeDate(requested) != loaded) {
   scaffold.showLocalNotice(pe.rupi.mobile.data.model.DeepLinks.CHALLENGE_NOT_FOUND, NoticeTone.ERROR)
  }
 }

 override fun onNewIntent(intent: android.content.Intent) {
  super.onNewIntent(intent)
  setIntent(intent)
  if (captureDeepLink(intent)) resolveDeepLink()
 }

 private var demoSlot: android.widget.LinearLayout? = null
 private var demoServer: String = ""

 /** Botón de sesión de prueba (LoginView.tsx): aparece solo cuando `auth/options` dice demoAvailable. */
 private fun renderDemoSlot() {
  val slot = demoSlot ?: return
  slot.removeAllViews()
  if (!authVm.uiState.value.demoAvailable) return
  scaffold.into(slot) {
   muted("Acceso de prueba local (solo desarrollo, sin datos personales)")
   button("Estudiante (Carlos Rivas)", enabled = !authVm.uiState.value.isLoading, kind = RupiUi.Kind.STICKER) {
    authVm.loginDemo(demoServer) { afterLogin(demoServer, "estudiante.demo") }
   }.apply { contentDescription = "Acceder con sesión de prueba local de estudiante" }
  }
 }

 private fun afterLogin(serverText: String, username: String) {
  // El evento se guarda con el usuario que confirma el servidor: entrar con el correo o con el alias
  // es la misma cuenta y no debe perder el evento ganado.
  pe.rupi.mobile.ui.screens.IncaSkin.identify(this, serverText, authVm.currentUsername() ?: username)
  topicsVm.invalidateCache()
  topicsVm.loadRoutes(force = true)
  navigationVm.resetTo(NavDestination.Topics)
  resolveDeepLink()
 }
 private val leaderboardDraft = pe.rupi.mobile.ui.screens.LeaderboardPrivacyDraft()
 private val leaderboardActions by lazy {
  pe.rupi.mobile.ui.screens.LeaderboardActions(
   draft = leaderboardDraft,
   onSort = { gamificationVm.setLeaderboardSort(it) },
   onBoard = { gamificationVm.setLeaderboardBoard(it) },
   onTogglePrivacy = {
    leaderboardDraft.panelOpen = !leaderboardDraft.panelOpen
    if (leaderboardDraft.panelOpen) gamificationVm.loadLeaderboardPrivacy()
    redrawAchievements()
   },
   onSavePrivacy = { gamificationVm.saveLeaderboardPrivacy(it) },
   onRedraw = { redrawAchievements() }
  )
 }

 private fun redrawAchievements() {
  if (navigationVm.current != NavDestination.Achievements) return
  val state = gamificationVm.achievementsState.value
  lastRenderedAchievements = state
  renderAchievementsBody(scaffold, state, { backToTopics() }, leaderboardActions)
 }
 private var lastRenderedDailyGoal: Any? = null
 private var lastRenderedChallengeSignature: Any? = null
 private var lastRenderedNotifications: Any? = null
 private var lastRenderedAiPractice: Any? = null
 private var lastRenderedFlashcards: Any? = null
 private var lastFlashcardsError: String? = null
 private var lastRenderedVisualSummary: Any? = null
 private var lastRenderedSavedSummaries: Any? = null
 // Si la skin del evento inca cambió desde el último dibujo del perfil, hay que redibujarlo al volver.
 private var lastProfileSkinEquipped: Boolean? = null
 private var pendingAutoResumeRoute: Boolean = false

 private var networkLostDuringView = false
 private var connectivityRegistered = false

 private val notificationPermissionLauncher = registerForActivityResult(
  ActivityResultContracts.RequestPermission()
 ) { granted ->
  notificationsVm.onSystemPermissionResult(granted)
 }

 private val networkCallback = object : ConnectivityManager.NetworkCallback() {
  override fun onAvailable(network: Network) {
   runOnUiThread {
    val dest = navigationVm.current
    if (dest is NavDestination.VisualSummary) {
     val isOffline = studyResourcesVm.visualSummaryState.value.lookup?.offline == true
     if (networkLostDuringView || isOffline) {
      networkLostDuringView = false
      studyResourcesVm.refreshVisualSummaryOnReconnect(dest.topic)
     }
    }
   }
  }

  override fun onLost(network: Network) {
   networkLostDuringView = true
  }
 }

 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  styleSystemBars()
  voice = RupiVoice(this)
  scaffold = ScreenScaffold(this, voice)

  onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
   override fun handleOnBackPressed() {
    if (scaffold.isBusy) return
    if (!navigationVm.navigateUp()) {
     finish()
    }
   }
  })

  val authenticated = authVm.restoreSession()
  val openNotifications = intent.getBooleanExtra("notifications", false)
  val fromLink = savedInstanceState == null && captureDeepLink(intent)
  pendingAutoResumeRoute = savedInstanceState == null && !openNotifications && !fromLink
  navigationVm.initialize(authenticated = authenticated, openNotifications = openNotifications)

  observeState()
  if (fromLink) resolveDeepLink()
 }

 override fun onStart() {
  super.onStart()
  registerConnectivityObserver()
 }

 override fun onStop() {
  unregisterConnectivityObserver()
  super.onStop()
 }

 override fun onResume() {
  super.onResume()
  // Equipar la skin ocurre en otra pantalla (el evento inca): al volver se refleja en el perfil.
  val equipped = pe.rupi.mobile.ui.screens.IncaSkin.has(this, "equipped")
  if (lastProfileSkinEquipped != null && lastProfileSkinEquipped != equipped &&
   navigationVm.current is NavDestination.Topics
  ) {
   profileSummaryHost?.let { renderProfileSummary(scaffold, it, gamificationVm.profileState.value, ::openWardrobe) }
   lastProfileSkinEquipped = equipped
  }
  // Al volver del evento inca, su tarjeta (y la lista de completados) reflejan el resultado.
  incaEventCard?.let { IncaEventCard.bind(this, it) }
  if (navigationVm.current is NavDestination.Completed) showCompleted()
  syncIncaEvent()
 }

 /**
  * Trae el avance del evento desde el servidor (lo mismo que ve la web con esta cuenta) y redibuja la tarjeta
  * de Misiones, completados y el perfil. Sin sesión o sin red se queda con la última copia conocida.
  */
 private var incaSyncJob: kotlinx.coroutines.Job? = null
 private fun syncIncaEvent() {
  val container = (application as RupiApplication).container
  if (container.sessionHolder.get() == null || incaSyncJob?.isActive == true) return
  incaSyncJob = lifecycleScope.launch {
   val before = pe.rupi.mobile.ui.screens.IncaSkin.has(this@MainActivity, "equipped")
   try {
    pe.rupi.mobile.ui.screens.IncaEventSync.refresh(this@MainActivity, container.eventsRemote)
   } catch (e: kotlinx.coroutines.CancellationException) {
    throw e
   } catch (_: Exception) {
    return@launch
   }
   incaEventCard?.let { IncaEventCard.bind(this@MainActivity, it) }
   if (navigationVm.current is NavDestination.Completed) showCompleted()
   val now = pe.rupi.mobile.ui.screens.IncaSkin.has(this@MainActivity, "equipped")
   val known = gamificationVm.equipped.value?.get("SKIN") == pe.rupi.mobile.ui.screens.IncaSkin.REWARD_CODE
   // Lo equipado en memoria debe coincidir con el servidor; si no, una lectura vieja quitaría la skin.
   if (gamificationVm.equipped.value != null && known != now) gamificationVm.loadEquipped()
   if (before != now) {
    if (navigationVm.current is NavDestination.Topics) {
     profileSummaryHost?.let { renderProfileSummary(scaffold, it, gamificationVm.profileState.value, ::openWardrobe) }
    }
   }
  }
 }

 override fun onDestroy() {
  voice?.shutdown()
  super.onDestroy()
 }

 private fun observeState() {
  lifecycleScope.launch {
   repeatOnLifecycle(Lifecycle.State.STARTED) {
    launch {
     authVm.sessionState.collect { session ->
      if (session is SessionState.Unauthenticated) {
       pendingAutoResumeRoute = true
       val current = navigationVm.current
       if (current !is NavDestination.Login &&
        current !is NavDestination.SavedSummaries &&
        current !is NavDestination.SavedSummaryDetail
       ) {
        clearAllFeatureViewModels()
        navigationVm.resetTo(NavDestination.Login)
       }
       session.notice?.let { msg -> authVm.showSessionNotice(msg) }
      }
     }
    }

    launch {
     navigationVm.backStack.collect { stack ->
      val destination = stack.lastOrNull() ?: NavDestination.Login
      renderDestination(destination)
     }
    }

    launch {
     authVm.uiState.collect { state ->
      if (navigationVm.current is NavDestination.Login) {
       scaffold.isBusy = state.isLoading
       scaffold.updateNotice(state.notice)
       renderDemoSlot()
      }
     }
    }

    launch {
     topicsVm.uiState.collect { state ->
      if (state.routesLoaded && pendingDeepLink != null) resolveDeepLink()
      when (navigationVm.current) {
       is NavDestination.Topics -> {
        scaffold.isBusy = state.isLoading
        scaffold.updateNotice(state.notice)
        val containerLayout = topicsRoutesContainer
        if (containerLayout != null &&
         (lastRenderedRoutesLoaded != state.routesLoaded || lastRenderedRoutes != state.routes || state.routes.isEmpty())
        ) {
         lastRenderedRoutesLoaded = state.routesLoaded
         lastRenderedRoutes = state.routes
         renderTopicsRoutes()
        }
       }
       NavDestination.Roadmaps -> {
        scaffold.isBusy = false
        showRoadmaps()
       }
       NavDestination.Explore -> {
        scaffold.isBusy = state.isLoading
        scaffold.updateNotice(state.notice)
       }
       NavDestination.Completed -> {
        scaffold.isBusy = false
        showCompleted()
       }
       else -> Unit
      }
     }
    }

    launch {
     routeLessonVm.routeDetailState.collect { state ->
      when (navigationVm.current) {
       is NavDestination.Topics -> {
        scaffold.isBusy = state.isLoading
        scaffold.updateNotice(state.notice)
        if (lastRenderedRouteDetail !== state.detail) {
         lastRenderedRouteDetail = state.detail
         renderTopicsRoutes()
        }
       }
       is NavDestination.Downloads -> showDownloads((navigationVm.current as NavDestination.Downloads).route)
       is NavDestination.RouteDetail -> {
        scaffold.isBusy = state.isLoading
        scaffold.updateNotice(state.notice)
        if (lastRenderedRouteDetail !== state.detail) {
         lastRenderedRouteDetail = state.detail
         renderRouteDetailBody(
          context = this@MainActivity,
          scaffold = scaffold,
          state = state,
          onBackToTopics = { backToTopics() },
          onOpenNode = { route, node ->
           routeLessonVm.openLesson(route, node, force = true)
           navigationVm.navigateTo(NavDestination.Lesson(route, node))
          },
          onBlockedNode = { routeLessonVm.showBlockedNodeNotice() },
          extras = routeExtras
         )
        }
       }
       else -> Unit
      }
     }
    }

    launch {
     routeLessonVm.lessonState.collect { state ->
      if (navigationVm.current is NavDestination.Lesson) {
       scaffold.isBusy = state.isLoading
       scaffold.updateNotice(state.notice)
       val signature = Triple(state.lesson, state.answers, state.completionResult)
       if (lastRenderedLessonSignature != signature) {
        lastRenderedLessonSignature = signature
        renderLessonScreen(state)
       }
      }
     }
    }

    launch {
     routeToolsVm.diploma.collect { state ->
      val dest = navigationVm.current
      if (dest is NavDestination.Diploma) {
       scaffold.isBusy = state.isLoading
       showDiploma(dest.route)
      }
     }
    }

    launch {
     routeToolsVm.reviewTopics.collect { state ->
      val views = reviewLibraryViews
      if (navigationVm.current is NavDestination.ReviewLibrary && views != null) {
       pe.rupi.mobile.ui.screens.renderReviewLibrary(scaffold, views, state)
      }
      if (navigationVm.current is NavDestination.ReviewLibrary) resolveReviewSlug()
     }
    }

    launch {
     routeToolsVm.review.collect {
      val dest = navigationVm.current
      if (dest is NavDestination.Review) showReview(dest.topic)
     }
    }

    launch {
     kotlinx.coroutines.flow.combine(routeToolsVm.reinforcement, routeToolsVm.savingResource) { a, b -> a to b }.collect {
      val dest = navigationVm.current
      if (dest is NavDestination.Reinforcement) showReinforcement(dest.route, dest.node)
     }
    }

    launch {
     kotlinx.coroutines.flow.combine(routeToolsVm.calendar, routeToolsVm.reminders, routeToolsVm.readingReminder) { a, b, c -> Triple(a, b, c) }.collect {
      val dest = navigationVm.current
      if (dest is NavDestination.Calendar) showCalendar(dest.route)
     }
    }

    // Como la web, los recordatorios se vuelven a consultar cada minuto mientras el calendario está abierto.
    launch {
     while (true) {
      kotlinx.coroutines.delay(60_000)
      val dest = navigationVm.current
      if (dest is NavDestination.Calendar) routeToolsVm.loadReminders(dest.route.versionRouteId)
     }
    }

    launch {
     kotlinx.coroutines.flow.combine(routeToolsVm.downloads, routeToolsVm.studyResources) { a, b -> a to b }.collect {
      val dest = navigationVm.current
      if (dest is NavDestination.Downloads) showDownloads(dest.route)
     }
    }

    launch {
     exploreVm.uiState.collect { state ->
      val views = exploreViews
      if (navigationVm.current is NavDestination.Explore && views != null) {
       pe.rupi.mobile.ui.screens.renderExploreResults(scaffold, views, state, exploreActions())
      }
     }
    }

    launch {
     gamificationVm.dailyGoalState.collect { state ->
      if (navigationVm.current is NavDestination.Topics) {
       questsHost?.let { renderQuestsCard(it, state) }
      }
     }
    }

    launch {
     topicsVm.uiState.collect {
      when (navigationVm.current) {
       is NavDestination.Completed -> showCompleted()
       is NavDestination.Roadmaps -> showRoadmaps()
       else -> Unit
      }
     }
    }

    launch {
     gamificationVm.achievementsState.collect { if (navigationVm.current is NavDestination.Completed) showCompleted() }
    }

    launch {
     gamificationVm.wardrobeState.collect { state ->
      // Lo que Rupi lleva puesto se dibuja en el perfil aunque el armario no esté abierto; manda
      // `accessories/equipped` y el armario solo cubre mientras esa lectura no ha llegado.
      if (gamificationVm.equipped.value == null) state.wardrobe?.let { EquippedLook.update(it.equippedByType) }
      state.wardrobe?.let { pe.rupi.mobile.ui.screens.IncaSkin.applyEquipped(this@MainActivity, it.equippedByType) }
      when (navigationVm.current) {
       is NavDestination.Wardrobe -> {
        scaffold.isBusy = state.isLoading || state.busyCode != null
        scaffold.updateNotice(state.notice)
        showWardrobe(state)
       }
       is NavDestination.Topics ->
        profileSummaryHost?.let { renderProfileSummary(scaffold, it, gamificationVm.profileState.value, ::openWardrobe) }
       else -> Unit
      }
     }
    }

    launch {
     gamificationVm.equipped.collect { equipped ->
      if (equipped == null) return@collect
      EquippedLook.update(equipped)
      pe.rupi.mobile.ui.screens.IncaSkin.applyEquipped(this@MainActivity, equipped)
      when (navigationVm.current) {
       is NavDestination.Wardrobe -> showWardrobe()
       is NavDestination.Topics ->
        profileSummaryHost?.let { renderProfileSummary(scaffold, it, gamificationVm.profileState.value, ::openWardrobe) }
       else -> Unit
      }
     }
    }

    launch {
     gamificationVm.achievementsState.collect { state ->
      if (navigationVm.current is NavDestination.Topics) {
       profileBadgesHost?.let { renderBadgesCard(it, state) }
      }
     }
    }

    launch {
     notificationsVm.uiState.collect { state ->
      if (navigationVm.current is NavDestination.Topics) {
       profileNoticesHost?.let { renderNoticesCard(it, state) }
      }
     }
    }

    // El perfil actualiza sus avisos cada minuto, como la web (la pantalla de preferencias no se
    // refresca sola para no borrar lo que el estudiante está editando).
    launch {
     while (true) {
      kotlinx.coroutines.delay(60_000)
      if (navigationVm.current is NavDestination.Topics && topicsTab == 4) {
       notificationsVm.load(force = true)
      }
     }
    }

    launch {
     gamificationVm.profileState.collect { state ->
      // Nombre y grado reales del estudiante: saludos, tutor y agrupado de rutas dependen de ellos.
      val nameBefore = StudentIdentity.firstName
      val schoolBefore = StudentIdentity.schoolName
      val gradeBefore = StudentIdentity.gradeName
      state.summary?.let { StudentIdentity.update(it) }
      if (navigationVm.current is NavDestination.Topics) {
       profileSummaryHost?.let { renderProfileSummary(scaffold, it, state, ::openWardrobe) }
       lastProfileSkinEquipped = pe.rupi.mobile.ui.screens.IncaSkin.has(this@MainActivity, "equipped")
       state.summary?.let { scaffold.updateShellStats(it.streakDays, it.totalXp) }
       if (state.summary != null) {
        refreshStudentGreetings()
        if (gradeBefore != StudentIdentity.gradeName || schoolBefore != StudentIdentity.schoolName || nameBefore != StudentIdentity.firstName) renderTopicsRoutes()
       }
      }
     }
    }

    launch {
     gamificationVm.achievementsState.collect { state ->
      when (navigationVm.current) {
       is NavDestination.Achievements -> {
        scaffold.isBusy = state.isLoading
        scaffold.updateNotice(state.notice)
        if (lastRenderedAchievements !== state) {
         lastRenderedAchievements = state
         renderAchievementsBody(scaffold, state, { backToTopics() }, leaderboardActions)
        }
       }
       NavDestination.Completed -> {
        scaffold.isBusy = false
        showCompleted()
       }
       else -> Unit
      }
     }
    }

    launch {
     gamificationVm.dailyGoalState.collect { state ->
      if (navigationVm.current is NavDestination.DailyGoal) {
       scaffold.isBusy = state.isLoading
       scaffold.updateNotice(state.notice)
       if (lastRenderedDailyGoal !== state.dashboard) {
        lastRenderedDailyGoal = state.dashboard
        renderDailyGoalBody(
         context = this@MainActivity,
         scaffold = scaffold,
         state = state,
         onBackToTopics = { backToTopics() },
         onRefresh = { gamificationVm.loadDailyGoal(force = true) },
         onSelectTarget = { target -> gamificationVm.updateDailyTarget(target) }
        )
       }
      }
     }
    }

    launch {
     gamificationVm.dailyChallengeState.collect { state ->
      if (navigationVm.current is NavDestination.Topics) {
       challengeHost?.let { renderChallengeCard(it, state) }
      }
      if (navigationVm.current is NavDestination.DailyChallenge) {
       scaffold.isBusy = state.isLoading
       scaffold.updateNotice(state.notice)
       val signature = Triple(state.challenge, state.answers, state.completion)
       if (lastRenderedChallengeSignature != signature) {
        lastRenderedChallengeSignature = signature
        renderDailyChallengeBody(
         context = this@MainActivity,
         scaffold = scaffold,
         state = state,
         onBackToTopics = { backToTopics() },
         onSubmitAnswer = { activityVersionId, questionId, optionId ->
          gamificationVm.submitChallengeAnswer(activityVersionId, questionId, optionId)
         },
         onCompleteChallenge = { challengeId ->
          gamificationVm.completeChallenge(challengeId)
         }
        )
       }
       checkChallengeDate(state.challenge)
      }
     }
    }

    launch {
     notificationsVm.uiState.collect { state ->
      if (navigationVm.current is NavDestination.Notifications) {
       scaffold.isBusy = state.isLoading
       scaffold.updateNotice(state.notice)
       if (lastRenderedNotifications !== state.dashboard) {
        lastRenderedNotifications = state.dashboard
        renderNotificationsBody(
         context = this@MainActivity,
         scaffold = scaffold,
         state = state,
         onRefresh = { notificationsVm.load(force = true) },
         onSavePreferences = { prefs ->
          val hasPerm = Build.VERSION.SDK_INT < 33 ||
           checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
          notificationsVm.savePreferences(prefs, hasSystemNotificationPermission = hasPerm)
         },
         onMarkAsRead = { id -> notificationsVm.markAsRead(id) }
        )
       }
      }
     }
    }

    launch {
     notificationsVm.effects.collect { effect ->
      when (effect) {
       NotificationEffect.RequestSystemPermission -> {
        if (Build.VERSION.SDK_INT >= 33) {
         notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
       }
      }
     }
    }

    launch {
     studyResourcesVm.aiPracticeState.collect { state ->
      if (navigationVm.current is NavDestination.AiPractice) {
       scaffold.isBusy = state.isLoading
       scaffold.updateNotice(state.notice)
       if (lastRenderedAiPractice !== state.status) {
        lastRenderedAiPractice = state.status
        renderAiPracticeBody(
         context = this@MainActivity,
         scaffold = scaffold,
         state = state,
         onBackToLesson = { navigationVm.navigateUp() },
         onRefresh = { topic -> studyResourcesVm.loadAiPractice(topic, force = true) },
         onOpenFlashcards = { topic ->
          studyResourcesVm.loadFlashcards(topic, force = true)
          navigationVm.navigateTo(NavDestination.Flashcards(topic))
         },
         onStartPractice = { topic -> studyResourcesVm.requestAiPractice(topic) },
         onSubmitAnswer = { topic, practiceId, qId, optId ->
          studyResourcesVm.answerAiQuestion(topic, practiceId, qId, optId)
         },
         onRequestHint = { practiceId, qId ->
          studyResourcesVm.requestAiQuestionHint(practiceId, qId)
         },
         onReportQuestion = { topic, practiceId, qId, reason ->
          studyResourcesVm.reportAiQuestion(topic, practiceId, qId, reason)
         }
        )
       }
      }
     }
    }

    launch {
     studyResourcesVm.hintEffect.collect { hint ->
      showHintDialog(this@MainActivity, hint, voice) {
       studyResourcesVm.showTtsMissingNoticeOnCurrentScreen()
      }
     }
    }

    launch {
     studyResourcesVm.flashcardsState.collect { state ->
      if (navigationVm.current is NavDestination.Flashcards) {
       scaffold.isBusy = state.isLoading
       scaffold.updateNotice(state.notice)
       // También se vuelve a dibujar cuando no hay mazo y cambia el error, para mostrar "Recuperar mi repaso".
       val flashcardsError = if (state.deck == null && !state.isLoading) state.notice?.text else null
       if (lastRenderedFlashcards !== state.deck || flashcardsError != lastFlashcardsError) {
        lastRenderedFlashcards = state.deck
        lastFlashcardsError = flashcardsError
        renderFlashcardsBody(
         scaffold = scaffold,
         lessonState = routeLessonVm.lessonState.value,
         state = state,
         onBackToTopic = { navigationVm.navigateUp() },
         onRefresh = { topic -> studyResourcesVm.loadFlashcards(topic, force = true) },
         onAction = { topic, rev, action, cardId ->
          studyResourcesVm.sendFlashcardAction(topic, rev, action, cardId)
         }
        )
       }
      }
     }
    }

    launch {
     studyResourcesVm.visualSummaryState.collect { state ->
      if (navigationVm.current is NavDestination.VisualSummary) {
       scaffold.isBusy = state.isLoading
       scaffold.updateNotice(state.notice)
       if (lastRenderedVisualSummary !== state.lookup) {
        lastRenderedVisualSummary = state.lookup
        renderVisualSummaryBody(
         context = this@MainActivity,
         scaffold = scaffold,
         state = state,
         onBackToTopic = { navigationVm.navigateUp() },
         onRefresh = { topic -> studyResourcesVm.loadVisualSummary(topic, force = true) },
         onGenerate = { topic -> studyResourcesVm.generateVisualSummary(topic) },
         onSaveOffline = { topic, resId -> studyResourcesVm.downloadVisualSummaryForOffline(topic, resId) },
         onReport = { topic, resId, reason -> studyResourcesVm.reportVisualSummary(topic, resId, reason) }
        )
       }
      }
     }
    }

    launch {
     studyResourcesVm.savedSummariesState.collect { state ->
      if (navigationVm.current is NavDestination.SavedSummaries) {
       scaffold.isBusy = state.isLoading
       scaffold.updateNotice(state.notice)
       if (lastRenderedSavedSummaries !== state.result) {
        lastRenderedSavedSummaries = state.result
        renderSavedSummariesBody(
         scaffold = scaffold,
         state = state,
         onBack = { navigationVm.navigateUp() },
         onOpenSaved = { saved -> navigationVm.navigateTo(NavDestination.SavedSummaryDetail(saved)) },
         guides = offlineGuides(),
         onOpenGuide = { guide -> pe.rupi.mobile.ui.screens.OfflineGuideActivity.open(this@MainActivity, guide.id) },
         onDeleteGuide = ::confirmDeleteGuide
        )
       }
      }
     }
    }
   }
  }
 }

 private fun renderDestination(destination: NavDestination) {
  voice?.stop()
  if (mountedDestination == destination) return
  mountedDestination = destination
  networkLostDuringView = false
  topicsRoutesContainer = null
  exploreViews = null
  reviewLibraryViews = null

  when (destination) {
   NavDestination.Login -> {
    mountLoginScreen(
     onRegister = authVm::register,
     scaffold = scaffold,
     onLogin = { serverText, username, secret ->
      authVm.login(serverText, username, secret) { afterLogin(serverText, username) }
     },
     onOpenSavedSummaries = {
      studyResourcesVm.loadSavedSummaries()
      navigationVm.navigateTo(NavDestination.SavedSummaries)
     },
     onDemoSlotReady = { slot, server ->
      demoSlot = slot
      demoServer = server
      renderDemoSlot()
      authVm.checkDemoOptions(server)
     }
    )
    scaffold.updateNotice(authVm.uiState.value.notice)
   }

   NavDestination.Topics -> {
    lastRenderedRoutesLoaded = false
    lastRenderedRoutes = null
    topicsRoutesContainer = mountTopicsScreen(
     scaffold = scaffold,
     onOpenReviewLibrary = ::openReviewLibrary,
     onOpenDailyChallenge = {
      gamificationVm.loadDailyChallenge(force = true)
      navigationVm.navigateTo(NavDestination.DailyChallenge)
     },
     onOpenDailyGoal = {
      gamificationVm.loadDailyGoal(force = true)
      navigationVm.navigateTo(NavDestination.DailyGoal)
     },
     onOpenAchievements = {
      gamificationVm.loadAchievements(force = true)
      navigationVm.navigateTo(NavDestination.Achievements)
     },
     onJoinByCode = { code ->
      topicsVm.joinByCode(code) { joined ->
       routeLessonVm.loadRouteDetail(joined.route, welcomeNotice = joined.message, force = true)
       navigationVm.navigateTo(NavDestination.RouteDetail(joined.route))
      }
     },
     onOpenNotifications = {
      notificationsVm.load(force = true)
      navigationVm.navigateTo(NavDestination.Notifications)
     },
     onOpenSavedSummaries = {
      studyResourcesVm.loadSavedSummaries()
      navigationVm.navigateTo(NavDestination.SavedSummaries)
     },
     onOpenCompleted = { openCompleted() },
     onOpenRoadmaps = { community -> openRoadmaps(community) },
     onEventCardReady = { incaEventCard = it },
     onLogout = {
      authVm.logout(
       onLoggedOut = {
        clearAllFeatureViewModels()
        navigationVm.resetTo(NavDestination.Login)
       },
       onError = { msg -> topicsVm.showError(msg) }
      )
     },
     onProfileReady = { host ->
      profileSummaryHost = host
      val profile = gamificationVm.profileState.value
      renderProfileSummary(scaffold, host, profile, ::openWardrobe)
      profile.summary?.let { scaffold.updateShellStats(it.streakDays, it.totalXp) }
     },
     onProfileSelected = {
      gamificationVm.loadProfile(force = true)
      gamificationVm.loadWardrobe(force = true)
      gamificationVm.loadAchievements(force = true)
      notificationsVm.load(force = true)
     },
     onQuestsReady = { host ->
      questsHost = host
      renderQuestsCard(host, gamificationVm.dailyGoalState.value)
     },
     onQuestsSelected = {
      gamificationVm.loadDailyGoal(force = true)
      gamificationVm.loadDailyChallenge(force = true)
      syncIncaEvent()
     },
     onChallengeReady = { host ->
      challengeHost = host
      renderChallengeCard(host, gamificationVm.dailyChallengeState.value)
     },
     routesProvider = { topicsVm.uiState.value.routes },
     onAskTutor = { routeId, message, history, onReply, onError ->
      topicsVm.askTutor(routeId, message, history, onReply, onError)
     },
     onLoadTutorSupport = { routeId, onResult -> topicsVm.loadTutorSupport(routeId, onResult) },
     tutorConsentActions = null,
     onBadgesReady = { host ->
      profileBadgesHost = host
      renderBadgesCard(host, gamificationVm.achievementsState.value)
     },
     onNoticesReady = { host ->
      profileNoticesHost = host
      renderNoticesCard(host, notificationsVm.uiState.value)
     },
     initialTab = topicsTab,
     onTabChanged = { topicsTab = it }
    )
    gamificationVm.loadProfile()
    gamificationVm.loadWardrobe()
    gamificationVm.loadAchievements()
    gamificationVm.loadDailyGoal()
    notificationsVm.load()
    val tState = topicsVm.uiState.value
    if (!tState.routesLoaded && !tState.isLoading) {
     topicsVm.loadRoutes()
    } else if (tState.routesLoaded) {
     topicsRoutesContainer?.let {
      lastRenderedRoutesLoaded = tState.routesLoaded
      lastRenderedRoutes = tState.routes
      renderTopicsRoutes()
     }
    }
    scaffold.updateNotice(tState.notice)
   }

   NavDestination.Achievements -> {
    scaffold.mountPage("Mis logros")
    gamificationVm.loadAchievements()
    val state = gamificationVm.achievementsState.value
    lastRenderedAchievements = state
    leaderboardDraft.panelOpen = false
    renderAchievementsBody(scaffold, state, { backToTopics() }, leaderboardActions)
    scaffold.updateNotice(state.notice)
   }

   NavDestination.DailyGoal -> {
    scaffold.mountPage("Mi meta de hoy")
    gamificationVm.loadDailyGoal()
    val state = gamificationVm.dailyGoalState.value
    lastRenderedDailyGoal = state.dashboard
    renderDailyGoalBody(
     context = this,
     scaffold = scaffold,
     state = state,
     onBackToTopics = { backToTopics() },
     onRefresh = { gamificationVm.loadDailyGoal(force = true) },
     onSelectTarget = { target -> gamificationVm.updateDailyTarget(target) }
    )
    scaffold.updateNotice(state.notice)
   }

   NavDestination.DailyChallenge -> {
    scaffold.mountPage("Reto del día")
    gamificationVm.loadDailyChallenge()
    val state = gamificationVm.dailyChallengeState.value
    lastRenderedChallengeSignature = Triple(state.challenge, state.answers, state.completion)
    renderDailyChallengeBody(
     context = this,
     scaffold = scaffold,
     state = state,
     onBackToTopics = { backToTopics() },
     onSubmitAnswer = { activityVersionId, questionId, optionId ->
      gamificationVm.submitChallengeAnswer(activityVersionId, questionId, optionId)
     },
     onCompleteChallenge = { challengeId -> gamificationVm.completeChallenge(challengeId) }
    )
    scaffold.updateNotice(state.notice)
   }

   NavDestination.Roadmaps -> {
    scaffold.mountPage("Roadmaps")
    showRoadmaps()
   }

   is NavDestination.Diploma -> {
    scaffold.mountPage("Mi diploma")
    routeToolsVm.loadDiploma(destination.route.versionRouteId)
    showDiploma(destination.route)
   }

   NavDestination.ReviewLibrary -> {
    routeToolsVm.loadReviewTopics(topicsVm.uiState.value.routes)
    reviewLibraryViews = pe.rupi.mobile.ui.screens.mountReviewLibrary(
     scaffold = scaffold,
     state = routeToolsVm.reviewTopics.value,
     onOpen = { topic -> openReview(topic) },
     onRetry = { routeToolsVm.loadReviewTopics(topicsVm.uiState.value.routes, force = true) }
    )
   }

   is NavDestination.Review -> {
    scaffold.mountPage("Repaso")
    routeToolsVm.loadReview(destination.topic)
    showReview(destination.topic)
   }

   is NavDestination.Reinforcement -> {
    scaffold.mountPage("Un ratito para practicar")
    if (routeToolsVm.reinforcement.value.key != "${destination.route.versionRouteId}:${destination.node.id}") {
     routeToolsVm.loadReinforcement(destination.route.versionRouteId, destination.node.id)
    }
    showReinforcement(destination.route, destination.node)
   }

   is NavDestination.Downloads -> {
    scaffold.mountPage("Mochila escolar")
    routeToolsVm.loadStudyResources(destination.route.versionRouteId)
    if (downloadsDetailFor(destination.route) == null) routeLessonVm.loadRouteDetail(destination.route)
    showDownloads(destination.route)
   }

   is NavDestination.Calendar -> {
    scaffold.mountPage("Calendario")
    routeToolsVm.loadCalendar(destination.route.versionRouteId)
    routeToolsVm.loadReminders(destination.route.versionRouteId)
    showCalendar(destination.route)
   }

   NavDestination.Explore -> {
    exploreViews = pe.rupi.mobile.ui.screens.mountExploreScreen(scaffold, exploreVm.uiState.value, exploreActions())
    exploreVm.open(roadmapsCommunity)
   }

   NavDestination.Completed -> {
    scaffold.mountPage("Mis completados")
    showCompleted()
   }

   NavDestination.Wardrobe -> {
    scaffold.mountPage("Vestuario de Rupi")
    val state = gamificationVm.wardrobeState.value
    scaffold.isBusy = state.isLoading || state.busyCode != null
    showWardrobe(state)
    scaffold.updateNotice(state.notice)
   }

   NavDestination.Notifications -> {
    scaffold.mountPage("Mi ritmo de estudio")
    notificationsVm.load()
    val state = notificationsVm.uiState.value
    lastRenderedNotifications = state.dashboard
    renderNotificationsBody(
     context = this,
     scaffold = scaffold,
     state = state,
     onRefresh = { notificationsVm.load(force = true) },
     onSavePreferences = { prefs ->
      val hasPerm = Build.VERSION.SDK_INT < 33 ||
       checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
      notificationsVm.savePreferences(prefs, hasSystemNotificationPermission = hasPerm)
     },
     onMarkAsRead = { id -> notificationsVm.markAsRead(id) }
    )
    scaffold.updateNotice(state.notice)
   }

   is NavDestination.RouteDetail -> {
    saveLastRouteId(destination.route.versionRouteId)
    scaffold.mountPage(destination.route.title)
    routeLessonVm.loadRouteDetail(destination.route)
    val state = routeLessonVm.routeDetailState.value
    lastRenderedRouteDetail = state.detail
    renderRouteDetailBody(
     context = this,
     scaffold = scaffold,
     state = state,
     onBackToTopics = { backToTopics() },
     onOpenNode = { route, node ->
      routeLessonVm.openLesson(route, node, force = true)
      navigationVm.navigateTo(NavDestination.Lesson(route, node))
     },
     onBlockedNode = { routeLessonVm.showBlockedNodeNotice() },
     extras = routeExtras
    )
    scaffold.updateNotice(state.notice)
   }

   is NavDestination.Lesson -> {
    scaffold.mountPage(destination.node.title)
    routeLessonVm.openLesson(destination.route, destination.node)
    val state = routeLessonVm.lessonState.value
    lastRenderedLessonSignature = Triple(state.lesson, state.answers, state.completionResult)
    renderLessonScreen(state)
    scaffold.updateNotice(state.notice)
   }

   is NavDestination.AiPractice -> {
    scaffold.mountPage(destination.topic.title)
    studyResourcesVm.loadAiPractice(destination.topic)
    val state = studyResourcesVm.aiPracticeState.value
    lastRenderedAiPractice = state.status
    renderAiPracticeBody(
     context = this,
     scaffold = scaffold,
     state = state,
     onBackToLesson = { navigationVm.navigateUp() },
     onRefresh = { topic -> studyResourcesVm.loadAiPractice(topic, force = true) },
     onOpenFlashcards = { topic ->
      studyResourcesVm.loadFlashcards(topic, force = true)
      navigationVm.navigateTo(NavDestination.Flashcards(topic))
     },
     onStartPractice = { topic -> studyResourcesVm.requestAiPractice(topic) },
     onSubmitAnswer = { topic, pId, qId, oId -> studyResourcesVm.answerAiQuestion(topic, pId, qId, oId) },
     onRequestHint = { pId, qId -> studyResourcesVm.requestAiQuestionHint(pId, qId) },
     onReportQuestion = { topic, pId, qId, reason -> studyResourcesVm.reportAiQuestion(topic, pId, qId, reason) }
    )
    scaffold.updateNotice(state.notice)
   }

   is NavDestination.Flashcards -> {
    scaffold.mountPage("Repasar con tarjetas")
    studyResourcesVm.loadFlashcards(destination.topic)
    val state = studyResourcesVm.flashcardsState.value
    lastRenderedFlashcards = state.deck
    renderFlashcardsBody(
     scaffold = scaffold,
     lessonState = routeLessonVm.lessonState.value,
     state = state,
     onBackToTopic = { navigationVm.navigateUp() },
     onRefresh = { topic -> studyResourcesVm.loadFlashcards(topic, force = true) },
     onAction = { topic, rev, action, cardId ->
      studyResourcesVm.sendFlashcardAction(topic, rev, action, cardId)
     }
    )
    scaffold.updateNotice(state.notice)
   }

   is NavDestination.VisualSummary -> {
    scaffold.mountPage("Ver resumen visual")
    studyResourcesVm.loadVisualSummary(destination.topic)
    val state = studyResourcesVm.visualSummaryState.value
    lastRenderedVisualSummary = state.lookup
    renderVisualSummaryBody(
     context = this,
     scaffold = scaffold,
     state = state,
     onBackToTopic = { navigationVm.navigateUp() },
     onRefresh = { topic -> studyResourcesVm.loadVisualSummary(topic, force = true) },
     onGenerate = { topic -> studyResourcesVm.generateVisualSummary(topic) },
     onSaveOffline = { topic, resId -> studyResourcesVm.downloadVisualSummaryForOffline(topic, resId) },
     onReport = { topic, resId, reason -> studyResourcesVm.reportVisualSummary(topic, resId, reason) }
    )
    scaffold.updateNotice(state.notice)
   }

   NavDestination.SavedSummaries -> {
    scaffold.mountPage("Mis descargas")
    studyResourcesVm.loadSavedSummaries()
    val state = studyResourcesVm.savedSummariesState.value
    lastRenderedSavedSummaries = state.result
    renderSavedSummariesBody(
     scaffold = scaffold,
     state = state,
     onBack = { navigationVm.navigateUp() },
     onOpenSaved = { saved -> navigationVm.navigateTo(NavDestination.SavedSummaryDetail(saved)) },
     guides = offlineGuides(),
     onOpenGuide = { guide -> pe.rupi.mobile.ui.screens.OfflineGuideActivity.open(this, guide.id) },
     onDeleteGuide = ::confirmDeleteGuide
    )
   }

   is NavDestination.SavedSummaryDetail -> {
    scaffold.mountPage("Copia descargada")
    renderSavedSummaryDetailBody(
     context = this,
     scaffold = scaffold,
     saved = destination.summary,
     isAuthenticated = authVm.sessionState.value is SessionState.Authenticated,
     onBackToSavedList = { navigationVm.navigateUp() },
     onVerifyOnline = { topic ->
      studyResourcesVm.loadVisualSummary(topic, force = true)
      navigationVm.navigateTo(NavDestination.VisualSummary(topic))
     }
    )
   }
  }
 }

 private fun backToTopics() {
  if (!navigationVm.popTo { it is NavDestination.Topics }) {
   navigationVm.resetTo(NavDestination.Topics)
  }
 }

 private fun renderTopicsRoutes() {
  val container = topicsRoutesContainer ?: return
  val state = topicsVm.uiState.value
  if (!state.routesLoaded) return
  val activeRoute = pickLastOrActiveRoute(state.routes) ?: state.routes.firstOrNull()
  val detailState = routeLessonVm.routeDetailState.value
  if (activeRoute != null) {
   saveLastRouteId(activeRoute.versionRouteId)
   val loadedForActive = detailState.detail != null &&
    (detailState.route?.versionRouteId == activeRoute.versionRouteId ||
     detailState.detail.route.versionRouteId == activeRoute.versionRouteId)
   if (!loadedForActive && !detailState.isLoading) {
    routeLessonVm.loadRouteDetail(activeRoute)
   }
  }
  renderCaminoRoadmap(
   scaffold = scaffold,
   routesContainer = container,
   topicsState = state,
   routeDetailState = detailState,
   activeRoute = activeRoute,
   onOpenRoadmaps = { community -> openRoadmaps(community) },
   onRetryCatalog = { topicsVm.loadCatalog() },
   onStartOfficial = { route -> topicsVm.openOfficial(route, ::selectActiveRoute) },
   onOpenNode = { route, node: pe.rupi.mobile.data.model.RouteNode ->
    routeLessonVm.openLesson(route, node, force = true)
    navigationVm.navigateTo(NavDestination.Lesson(route, node))
   },
   onBlockedNode = { routeLessonVm.showBlockedNodeNotice() },
   extras = routeExtras,
   onOpenCalendar = ::openCalendar,
   onOpenDownloads = ::openDownloads
  )
 }

 /** Herramientas de la ruta bajo el resumen del camino (diploma cuando está completa, y las que siguen). */
 private val routeExtras: pe.rupi.mobile.ui.screens.RouteExtras = { route, detail ->
  val summary = detail.route
  if (summary.isCompleted) {
   button("Ver mi diploma", kind = RupiUi.Kind.SUN, iconRes = R.drawable.ic_award) {
    openDiploma(route.copy(completedNodes = summary.completedNodes, totalNodes = summary.totalNodes))
   }
  }
 }

 private fun openReinforcement(route: pe.rupi.mobile.data.model.LearningRouteSummary, node: pe.rupi.mobile.data.model.RouteNode) {
  routeToolsVm.loadReinforcement(route.versionRouteId, node.id)
  navigationVm.navigateTo(NavDestination.Reinforcement(route, node))
 }

 private fun showReinforcement(route: pe.rupi.mobile.data.model.LearningRouteSummary, node: pe.rupi.mobile.data.model.RouteNode) {
  val key = "${route.versionRouteId}:${node.id}"
  val state = routeToolsVm.reinforcement.value.takeIf { it.key == key } ?: pe.rupi.mobile.ui.viewmodel.LoadState()
  scaffold.isBusy = state.isLoading
  pe.rupi.mobile.ui.screens.renderReinforcementBody(
   scaffold = scaffold,
   node = node,
   state = state,
   saving = routeToolsVm.savingResource.value,
   onRetry = { routeToolsVm.loadReinforcement(route.versionRouteId, node.id) },
   onOpenResource = { url -> openExternalLink(url) },
   onComplete = { id -> routeToolsVm.completeReinforcement(route.versionRouteId, node.id, id) },
   onBack = { navigationVm.navigateUp() }
  )
 }

 private fun openDownloads(route: pe.rupi.mobile.data.model.LearningRouteSummary) {
  downloadsByNode = false
  routeToolsVm.loadStudyResources(route.versionRouteId, force = true)
  navigationVm.navigateTo(NavDestination.Downloads(route))
 }

 private fun downloadsDetailFor(route: pe.rupi.mobile.data.model.LearningRouteSummary): pe.rupi.mobile.data.model.RouteDetail? {
  val state = routeLessonVm.routeDetailState.value
  val detail = state.detail ?: return null
  return detail.takeIf {
   state.route?.versionRouteId == route.versionRouteId || detail.route.versionRouteId == route.versionRouteId
  }
 }

 private fun showDownloads(route: pe.rupi.mobile.data.model.LearningRouteSummary) {
  val id = route.versionRouteId
  pe.rupi.mobile.ui.screens.renderDownloadsBody(
   scaffold = scaffold,
   detail = downloadsDetailFor(route),
   byNode = downloadsByNode,
   statuses = routeToolsVm.downloads.value,
   resources = routeToolsVm.studyResources.value.takeIf { it.key == id } ?: pe.rupi.mobile.ui.viewmodel.LoadState(),
   onScope = { byNode -> downloadsByNode = byNode; showDownloads(route) },
   onDownload = { item ->
    routeToolsVm.download(id, route.title, item) { name, bytes -> saveDownloadedPackage(id, route.title, item, name, bytes) }
   },
   onOpenLink = { url -> openExternalLink(url) },
   onRetryResources = { routeToolsVm.loadStudyResources(id, force = true) },
   onOpenGuide = { item ->
    val guideId = pe.rupi.mobile.data.local.OfflinePackages.idFor(id, item.key, item.isNode)
    pe.rupi.mobile.ui.screens.OfflineGuideActivity.open(this, guideId)
   },
   hasGuide = { item -> offlineGuideIds().contains(pe.rupi.mobile.data.local.OfflinePackages.idFor(id, item.key, item.isNode)) }
  )
 }

 /**
  * Guarda el paquete de la Mochila dentro de Rupi (para leerlo en «Mis descargas» sin internet) y también el
  * ZIP en Descargas, para pasarlo a una computadora o imprimirlo. Basta con que una de las dos copias quede.
  */
 private suspend fun saveDownloadedPackage(
  routeId: String,
  routeTitle: String,
  item: pe.rupi.mobile.data.model.DownloadItem,
  fileName: String,
  bytes: ByteArray
 ): String {
  val packages = (application as RupiApplication).container.offlinePackages
  val inApp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
   runCatching { packages.save(routeId, item.key, item.isNode, item.title, routeTitle, bytes) }.isSuccess
  }
  val publicCopy = try {
   PackageSaver.save(applicationContext, fileName, bytes)
  } catch (e: java.io.IOException) {
   if (!inApp) throw e
   null
  } catch (e: IllegalStateException) {
   if (!inApp) throw java.io.IOException(e.message, e)
   null
  }
  return when {
   inApp && publicCopy != null -> "Mis descargas y en $publicCopy"
   inApp -> "Mis descargas"
   else -> publicCopy ?: "Descargas"
  }
 }

 private fun offlineGuides(): List<pe.rupi.mobile.data.local.OfflinePackage> =
  (application as RupiApplication).container.offlinePackages.list()

 private fun offlineGuideIds(): Set<String> = offlineGuides().map { it.id }.toSet()

 private fun confirmDeleteGuide(guide: pe.rupi.mobile.data.local.OfflinePackage) {
  android.app.AlertDialog.Builder(this)
   .setTitle("¿Borrar esta guía?")
   .setMessage("«${guide.title}» se quitará de este dispositivo. Puedes volver a descargarla desde la Mochila cuando tengas internet.")
   .setNegativeButton("Cancelar", null)
   .setPositiveButton("Borrar") { _, _ ->
    (application as RupiApplication).container.offlinePackages.delete(guide.id)
    if (navigationVm.current is NavDestination.SavedSummaries) {
     renderSavedSummariesBody(
      scaffold = scaffold,
      state = studyResourcesVm.savedSummariesState.value,
      onBack = { navigationVm.navigateUp() },
      onOpenSaved = { saved -> navigationVm.navigateTo(NavDestination.SavedSummaryDetail(saved)) },
      guides = offlineGuides(),
      onOpenGuide = { item -> pe.rupi.mobile.ui.screens.OfflineGuideActivity.open(this, item.id) },
      onDeleteGuide = ::confirmDeleteGuide
     )
    }
   }
   .show()
 }

 private fun openCalendar(route: pe.rupi.mobile.data.model.LearningRouteSummary) {
  calendarSelection = pe.rupi.mobile.ui.screens.CalendarSelection()
  routeToolsVm.loadCalendar(route.versionRouteId, force = true)
  routeToolsVm.loadReminders(route.versionRouteId)
  navigationVm.navigateTo(NavDestination.Calendar(route))
 }

 private fun showCalendar(route: pe.rupi.mobile.data.model.LearningRouteSummary) {
  val id = route.versionRouteId
  val calendar = routeToolsVm.calendar.value.takeIf { it.key == id } ?: pe.rupi.mobile.ui.viewmodel.LoadState()
  scaffold.isBusy = calendar.isLoading && calendar.data == null
  pe.rupi.mobile.ui.screens.renderCalendarBody(
   scaffold = scaffold,
   route = route,
   calendar = calendar,
   reminders = routeToolsVm.reminders.value.takeIf { it.key == id } ?: pe.rupi.mobile.ui.viewmodel.LoadState(),
   reading = routeToolsVm.readingReminder.value,
   selection = calendarSelection,
   onRetry = { routeToolsVm.loadCalendar(id, force = true); routeToolsVm.loadReminders(id) },
   onMarkRead = { reminderId -> routeToolsVm.markReminderRead(id, reminderId) },
   onChanged = { showCalendar(route) }
  )
 }

 private fun openReviewLibrary() {
  // Los temas se calculan con las rutas ya inscritas: se vuelven a pedir por si hubo avance.
  routeToolsVm.loadReviewTopics(topicsVm.uiState.value.routes, force = true)
  navigationVm.navigateTo(NavDestination.ReviewLibrary)
 }

 private fun openReview(topic: pe.rupi.mobile.data.model.ReviewTopic) {
  reviewProgress = pe.rupi.mobile.ui.screens.ReviewPracticeProgress()
  routeToolsVm.loadReview(topic, force = true)
  navigationVm.navigateTo(NavDestination.Review(topic))
 }

 private fun showReview(topic: pe.rupi.mobile.data.model.ReviewTopic) {
  val key = "${topic.route.versionRouteId}:${topic.node.id}"
  val state = routeToolsVm.review.value
  scaffold.isBusy = state.isLoading && state.key == key
  pe.rupi.mobile.ui.screens.renderReviewPractice(
   scaffold = scaffold,
   topic = topic,
   state = state.takeIf { it.key == key } ?: pe.rupi.mobile.ui.viewmodel.LoadState(),
   round = routeToolsVm.reviewRound,
   progress = reviewProgress,
   onRetry = { reviewProgress = pe.rupi.mobile.ui.screens.ReviewPracticeProgress(); routeToolsVm.loadReview(topic, force = true) },
   onBack = { navigationVm.navigateUp() }
  )
 }

 private fun openDiploma(route: pe.rupi.mobile.data.model.LearningRouteSummary) {
  routeToolsVm.loadDiploma(route.versionRouteId, force = true)
  navigationVm.navigateTo(NavDestination.Diploma(route))
 }

 private fun showDiploma(route: pe.rupi.mobile.data.model.LearningRouteSummary) {
  pe.rupi.mobile.ui.screens.renderDiplomaBody(
   scaffold = scaffold,
   route = route,
   state = routeToolsVm.diploma.value.takeIf { it.key == route.versionRouteId } ?: pe.rupi.mobile.ui.viewmodel.LoadState(),
   onRetry = { routeToolsVm.loadDiploma(route.versionRouteId, force = true) },
   onBack = { navigationVm.navigateUp() }
  )
 }

 private fun renderLessonScreen(state: pe.rupi.mobile.ui.state.LessonUiState) {
  val key = "${state.route?.versionRouteId}:${state.node?.id}"
  if (lessonStepKey != key) {
   lessonStepKey = key
   lessonStepIndex = 0
  }
  renderLessonBody(
   context = this,
   scaffold = scaffold,
   state = state,
   stepIndex = lessonStepIndex,
   onStepChange = { newStep ->
    lessonStepIndex = newStep
    renderLessonScreen(routeLessonVm.lessonState.value)
   },
   onBackToRoute = { route ->
    routeLessonVm.loadRouteDetail(route, force = false)
    if (!navigationVm.popTo { it is NavDestination.RouteDetail }) {
     navigationVm.popTo { it is NavDestination.Topics }
    }
   },
   onOpenExternalLink = { link -> openExternalLink(link) },
   onSubmitAnswer = { activityId, questionId, optionId ->
    val r = state.route ?: return@renderLessonBody
    val n = state.node ?: return@renderLessonBody
    routeLessonVm.submitLessonAnswer(r, n, activityId, questionId, optionId)
   },
   onCompleteNode = {
    val r = state.route ?: return@renderLessonBody
    val n = state.node ?: return@renderLessonBody
    routeLessonVm.completeLessonNode(r, n) { topicsVm.invalidateCache() }
   },
   onOpenNextNode = { route, next ->
    lessonStepKey = null
    lessonStepIndex = 0
    routeLessonVm.openLesson(route, next, force = true)
    navigationVm.replaceTop(NavDestination.Lesson(route, next))
   },
   onOpenAiPractice = {
    val route = state.route ?: return@renderLessonBody
    val node = state.node ?: return@renderLessonBody
    TutorSession.openStop(route, node, state.lesson)
    topicsTab = 1
    navigationVm.resetTo(NavDestination.Topics)
   },
   onOpenFlashcards = { topic ->
    studyResourcesVm.loadFlashcards(topic, force = true)
    navigationVm.navigateTo(NavDestination.Flashcards(topic))
   },
   onOpenDiploma = { route -> openDiploma(route) }
  )
 }

 private fun selectActiveRoute(route: pe.rupi.mobile.data.model.LearningRouteSummary) {
  saveLastRouteId(route.versionRouteId)
  topicsTab = 0
  routeLessonVm.loadRouteDetail(route, force = true)
  navigationVm.popTo { it is NavDestination.Topics }
 }

 private fun renderQuestsCard(host: android.widget.LinearLayout, state: pe.rupi.mobile.ui.state.DailyGoalUiState) {
  renderQuestsLive(
   scaffold = scaffold,
   host = host,
   state = state,
   onOpenGoal = {
    gamificationVm.loadDailyGoal(force = true)
    navigationVm.navigateTo(NavDestination.DailyGoal)
   },
   onRetry = { gamificationVm.loadDailyGoal(force = true) }
  )
 }

 private fun renderChallengeCard(host: android.widget.LinearLayout, state: pe.rupi.mobile.ui.state.DailyChallengeUiState) {
  pe.rupi.mobile.ui.screens.renderQuestsChallenge(
   scaffold = scaffold,
   host = host,
   state = state,
   onOpen = {
    gamificationVm.loadDailyChallenge(force = true)
    navigationVm.navigateTo(NavDestination.DailyChallenge)
   },
   onRetry = { gamificationVm.loadDailyChallenge(force = true) }
  )
 }

 private fun renderBadgesCard(host: android.widget.LinearLayout, state: pe.rupi.mobile.ui.state.AchievementsUiState) {
  renderProfileBadges(scaffold, host, state) {
   gamificationVm.loadAchievements(force = true)
   navigationVm.navigateTo(NavDestination.Achievements)
  }
 }

 private fun renderNoticesCard(host: android.widget.LinearLayout, state: pe.rupi.mobile.ui.state.NotificationsUiState) {
  renderProfileNotices(
   scaffold = scaffold,
   host = host,
   state = state,
   onOpenAll = {
    notificationsVm.load(force = true)
    navigationVm.navigateTo(NavDestination.Notifications)
   },
   onRetry = { notificationsVm.load(force = true) }
  )
 }

 private fun openRoadmaps(community: Boolean) {
  roadmapsCommunity = community
  topicsVm.loadCatalog()
  topicsVm.loadRoutes()
  navigationVm.navigateTo(NavDestination.Roadmaps)
 }

 private fun showRoadmaps() {
  val state = topicsVm.uiState.value
  scaffold.isBusy = state.isLoading
  scaffold.updateNotice(state.notice)
  renderRoadmapsBody(
   catalog = state.catalog,
   catalogError = state.catalogError,
   retryCatalog = { topicsVm.loadCatalog(); topicsVm.loadRoutes() },
   scaffold = scaffold,
   routes = if (state.routesLoaded) state.routes else null,
   community = roadmapsCommunity,
   onBack = { navigationVm.navigateUp() },
   onSection = { community -> roadmapsCommunity = community; showRoadmaps() },
   onOpenRoute = { route ->
    if (state.routes.any { it.versionRouteId == route.versionRouteId }) selectActiveRoute(route)
    else topicsVm.openOfficial(route, ::selectActiveRoute)
   },
   onExplore = { navigationVm.navigateTo(NavDestination.Explore) },
   onOpenDiploma = { route -> openDiploma(route) },
   onJoinByCode = { code ->
    topicsVm.joinByCode(code) { joined ->
     routeLessonVm.loadRouteDetail(joined.route, welcomeNotice = joined.message, force = true)
     navigationVm.navigateTo(NavDestination.RouteDetail(joined.route))
    }
   }
  )
 }

 private fun exploreActions() = pe.rupi.mobile.ui.screens.ExploreActions(
  onTab = { community -> roadmapsCommunity = community; exploreVm.setCommunity(community) },
  onQuery = { exploreVm.setQuery(it) },
  onGrade = { exploreVm.setGrade(it) },
  onArea = { exploreVm.setArea(it) },
  onRetry = { exploreVm.retry() },
  onOpenRoute = { result ->
   val enrolled = topicsVm.uiState.value.routes.map { it.versionRouteId }.toSet()
   exploreVm.openRoute(result, enrolled) { route ->
    topicsVm.invalidateCache()
    topicsVm.loadRoutes(force = true)
    selectActiveRoute(route)
   }
  },
  onJoinByCode = { code ->
   topicsVm.joinByCode(code) { joined ->
    routeLessonVm.loadRouteDetail(joined.route, welcomeNotice = joined.message, force = true)
    navigationVm.navigateTo(NavDestination.RouteDetail(joined.route))
   }
  }
 )

 private fun openCompleted() {
  navigationVm.navigateTo(NavDestination.Completed)
  topicsVm.loadRoutes(force = true)
  gamificationVm.loadAchievements(force = true)
 }

 private fun saveLastRouteId(routeId: String) {
  getSharedPreferences("rupi_last_route", MODE_PRIVATE)
   .edit()
   .putString("last_route_id", routeId)
   .apply()
 }

 private fun pickLastOrActiveRoute(routes: List<pe.rupi.mobile.data.model.LearningRouteSummary>): pe.rupi.mobile.data.model.LearningRouteSummary? {
  val savedId = getSharedPreferences("rupi_last_route", MODE_PRIVATE).getString("last_route_id", null)
  if (!savedId.isNullOrBlank()) {
   routes.firstOrNull { it.versionRouteId == savedId }?.let { return it }
  }
  return routes.firstOrNull { it.completedNodes > 0 && !it.isCompleted }
 }

 private fun showCompleted() {
  val routesState = topicsVm.uiState.value
  renderCompletedBody(
   scaffold = scaffold,
   event = IncaEventStatus.of(this),
   routes = if (routesState.routesLoaded) routesState.routes else null,
   badges = gamificationVm.achievementsState.value.overview?.badges,
   onBack = { navigationVm.navigateUp() },
   onOpenEvent = { startActivity(android.content.Intent(this, pe.rupi.mobile.ui.screens.IncaEventActivity::class.java)) },
   onOpenRoute = { route -> selectActiveRoute(route) },
   onOpenBadges = {
    gamificationVm.loadAchievements(force = true)
    navigationVm.navigateTo(NavDestination.Achievements)
   }
  )
 }

 private fun openWardrobe() {
  gamificationVm.loadWardrobe(force = true)
  navigationVm.navigateTo(NavDestination.Wardrobe)
 }

 private fun showWardrobe(state: pe.rupi.mobile.ui.state.WardrobeUiState = gamificationVm.wardrobeState.value) {
  val skin = pe.rupi.mobile.ui.screens.IncaSkin
  renderWardrobeBody(
   scaffold = scaffold,
   state = state,
   tab = wardrobeTab,
   incaWon = skin.has(this, "won") || state.wardrobe?.items?.any { it.code == skin.REWARD_CODE && it.unlocked } == true,
   incaEquipped = skin.has(this, "equipped"),
   onBack = { navigationVm.navigateUp() },
   onTab = { wardrobeTab = it; showWardrobe() },
   onUnlock = { code -> gamificationVm.unlockAccessory(code) },
   onEquip = { code, equip -> gamificationVm.equipAccessory(code, equip) },
   // La skin se equipa en el servidor como cualquier accesorio: así la web y la tabla de aula la ven igual.
   onIncaEquip = { equip -> gamificationVm.equipAccessory(skin.REWARD_CODE, equip) },
   onRefresh = { gamificationVm.loadWardrobe(force = true) },
   equipped = gamificationVm.equipped.value
  )
 }

 private fun clearAllFeatureViewModels() {
  topicsTab = 0
  StudentIdentity.clear()
  EquippedLook.clear()
  TutorSession.clear()
  TutorConsentStore.clear()
  topicsVm.clear()
  routeLessonVm.clear()
  gamificationVm.clear()
  notificationsVm.clear()
  studyResourcesVm.clear()
  exploreVm.clear()
  routeToolsVm.clear()
 }

 private fun openExternalLink(link: String) {
  val safeUrl = ExternalLinkPolicy.sanitizeExternalUrl(link)
  if (safeUrl == null) {
   scaffold.showLocalNotice("Enlace bloqueado por seguridad: solo se permiten direcciones HTTPS válidas.", NoticeTone.ERROR)
   return
  }
  try {
   val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
    addCategory(Intent.CATEGORY_BROWSABLE)
    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
   }
   startActivity(intent)
  } catch (_: ActivityNotFoundException) {
   scaffold.showLocalNotice("No hay una app para abrir este enlace en el teléfono.", NoticeTone.ERROR)
  }
 }

 private fun registerConnectivityObserver() {
  if (connectivityRegistered) return
  val cm = getSystemService(CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
  cm.registerDefaultNetworkCallback(networkCallback)
  connectivityRegistered = true
 }

 private fun unregisterConnectivityObserver() {
  if (!connectivityRegistered) return
  val cm = getSystemService(CONNECTIVITY_SERVICE) as? ConnectivityManager
  cm?.unregisterNetworkCallback(networkCallback)
  connectivityRegistered = false
 }

 @Suppress("DEPRECATION")
 private fun styleSystemBars() {
  window.statusBarColor = Color.WHITE
  val decor = window.decorView
  if (Build.VERSION.SDK_INT >= 30) {
   val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
   decor.windowInsetsController?.setSystemBarsAppearance(mask, mask)
  } else {
   decor.systemUiVisibility =
    View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
  }
 }
}
