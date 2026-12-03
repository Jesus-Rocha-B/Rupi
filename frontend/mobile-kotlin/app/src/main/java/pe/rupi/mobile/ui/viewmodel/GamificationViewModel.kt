package pe.rupi.mobile.ui.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pe.rupi.mobile.data.model.DailyChallengeCompletion
import pe.rupi.mobile.data.model.LeaderboardPrivacy
import pe.rupi.mobile.data.remote.RupiHttpException
import pe.rupi.mobile.ui.state.NoticeMessage
import pe.rupi.mobile.ui.state.NoticeTone
import pe.rupi.mobile.data.repository.AuthRepository
import pe.rupi.mobile.data.repository.GamificationRepository
import pe.rupi.mobile.ui.state.AchievementsUiState
import pe.rupi.mobile.ui.state.DailyChallengeUiState
import pe.rupi.mobile.ui.state.DailyGoalUiState
import pe.rupi.mobile.ui.state.ProfileUiState
import pe.rupi.mobile.ui.state.WardrobeUiState

class GamificationViewModel(
 private val gamificationRepository: GamificationRepository,
 private val authRepository: AuthRepository
) : ViewModel() {

 // Un trabajo por cada carga: si compartieran uno solo, pedir la meta diaria cancelaba los logros que
 // aún estaban cargando y su estado se quedaba en "cargando" para siempre.
 private var achievementsJob: Job? = null
 private var profileJob: Job? = null
 private var dailyGoalJob: Job? = null
 private var challengeJob: Job? = null
 private var wardrobeJob: Job? = null
 private var leaderboardJob: Job? = null
 private var privacyJob: Job? = null
 private var equippedJob: Job? = null

 private val _equipped = MutableStateFlow<Map<String, String>?>(null)
 /** Lo que Rupi lleva puesto según `student/accessories/equipped`; null hasta la primera lectura. */
 val equipped: StateFlow<Map<String, String>?> = _equipped.asStateFlow()

 /**
  * Lee lo equipado con el endpoint liviano, como useEquippedAccessories.ts. Si falla se conserva lo último
  * conocido (la web también ignora el error) y el perfil sigue usando lo que diga el armario.
  */
 fun loadEquipped() {
  equippedJob?.cancel()
  equippedJob = launchSessionAware(authRepository = authRepository, onError = { }) {
   _equipped.value = gamificationRepository.getEquippedAccessories()
  }
 }

 private val _achievementsState = MutableStateFlow(AchievementsUiState())
 val achievementsState: StateFlow<AchievementsUiState> = _achievementsState.asStateFlow()

 private val _profileState = MutableStateFlow(ProfileUiState())
 val profileState: StateFlow<ProfileUiState> = _profileState.asStateFlow()

 private val _wardrobeState = MutableStateFlow(WardrobeUiState())
 val wardrobeState: StateFlow<WardrobeUiState> = _wardrobeState.asStateFlow()

 private val _dailyGoalState = MutableStateFlow(DailyGoalUiState())
 val dailyGoalState: StateFlow<DailyGoalUiState> = _dailyGoalState.asStateFlow()

 private val _dailyChallengeState = MutableStateFlow(DailyChallengeUiState())
 val dailyChallengeState: StateFlow<DailyChallengeUiState> = _dailyChallengeState.asStateFlow()

 fun loadAchievements(force: Boolean = false) {
  val current = _achievementsState.value
  if (current.isLoading || (!force && current.overview != null)) return
  _achievementsState.value = current.copy(isLoading = true, notice = loadingNotice())
  achievementsJob?.cancel()
  achievementsJob = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> _achievementsState.value = _achievementsState.value.copy(isLoading = false, notice = errorNotice(msg)) }
  ) {
   val overview = gamificationRepository.getAchievements(_achievementsState.value.sort, _achievementsState.value.board)
   _achievementsState.value = _achievementsState.value.copy(isLoading = false, overview = overview, notice = null, leaderboardError = null)
  }
 }

 /** Cambia el orden de la tabla (Por Puntos XP / Por Racha de Estudio) y la vuelve a pedir con `?sort=`. */
 fun setLeaderboardSort(sort: String) {
  val current = _achievementsState.value
  if (current.sort == sort && !current.leaderboardLoading) return
  _achievementsState.value = current.copy(sort = sort)
  refreshLeaderboard()
 }

 /** Cambia de tablero (Rupi o un roadmap de comunidad) y vuelve a pedir la tabla con `&board=`. */
 fun setLeaderboardBoard(board: String) {
  val current = _achievementsState.value
  if (current.board == board && !current.leaderboardLoading) return
  _achievementsState.value = current.copy(board = board)
  refreshLeaderboard()
 }

 private fun refreshLeaderboard(afterSave: NoticeMessage? = null) {
  val sort = _achievementsState.value.sort
  val boardId = _achievementsState.value.board
  _achievementsState.value = _achievementsState.value.copy(leaderboardLoading = true, leaderboardError = null)
  leaderboardJob?.cancel()
  leaderboardJob = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> _achievementsState.value = _achievementsState.value.copy(leaderboardLoading = false, leaderboardError = msg) }
  ) {
   val board = gamificationRepository.getLeaderboard(sort, boardId)
   val state = _achievementsState.value
   _achievementsState.value = state.copy(
    leaderboardLoading = false,
    overview = state.overview?.copy(leaderboard = board),
    privacyMessage = afterSave ?: state.privacyMessage
   )
  }
 }

 /** Si el servidor no mandó `myPrivacy` con la tabla, se consulta aparte (GET /leaderboard/privacy). */
 fun loadLeaderboardPrivacy() {
  val overview = _achievementsState.value.overview ?: return
  if (overview.leaderboard.myPrivacy != null) return
  privacyJob?.cancel()
  privacyJob = launchSessionAware(
   authRepository = authRepository,
   onError = { _achievementsState.value = _achievementsState.value.copy(privacyMessage = NoticeMessage(LeaderboardPrivacy.PRIVACY_LOAD_ERROR, NoticeTone.ERROR)) }
  ) {
   val privacy = gamificationRepository.getLeaderboardPrivacy()
   val state = _achievementsState.value
   _achievementsState.value = state.copy(
    overview = state.overview?.let { it.copy(leaderboard = it.leaderboard.copy(myPrivacy = privacy)) }
   )
  }
 }

 /** Guarda visibilidad, nombre o seudónimo y recarga la tabla, como handleSavePrivacy de la web. */
 fun saveLeaderboardPrivacy(privacy: LeaderboardPrivacy, onSaved: (LeaderboardPrivacy) -> Unit = {}) {
  val current = _achievementsState.value
  if (current.privacySaving) return
  LeaderboardPrivacy.aliasProblem(privacy.aliasPublico)?.let {
   _achievementsState.value = current.copy(privacyMessage = NoticeMessage(it, NoticeTone.ERROR))
   return
  }
  _achievementsState.value = current.copy(privacySaving = true, privacyMessage = null)
  privacyJob?.cancel()
  privacyJob = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> _achievementsState.value = _achievementsState.value.copy(privacySaving = false, privacyMessage = NoticeMessage(msg, NoticeTone.ERROR)) }
  ) {
   val saved = try {
    gamificationRepository.updateLeaderboardPrivacy(privacy)
   } catch (e: RupiHttpException) {
    // El servidor no envía su texto (include-message: never): se usa el mismo mensaje según el código.
    val text = when (e.status) {
     409 -> LeaderboardPrivacy.ALIAS_TAKEN
     400 -> LeaderboardPrivacy.ALIAS_INVALID
     else -> LeaderboardPrivacy.SAVE_ERROR
    }
    _achievementsState.value = _achievementsState.value.copy(privacySaving = false, privacyMessage = NoticeMessage(text, NoticeTone.ERROR))
    return@launchSessionAware
   }
   val state = _achievementsState.value
   _achievementsState.value = state.copy(
    privacySaving = false,
    overview = state.overview?.let { it.copy(leaderboard = it.leaderboard.copy(myPrivacy = saved)) }
   )
   onSaved(saved)
   refreshLeaderboard(afterSave = NoticeMessage(LeaderboardPrivacy.SAVED, NoticeTone.OK))
  }
 }

 /** Carga el resumen del perfil; conserva el último valor visible mientras se actualiza. */
 fun loadProfile(force: Boolean = false) {
  val current = _profileState.value
  if (current.isLoading || (!force && current.summary != null)) return
  _profileState.value = current.copy(isLoading = true, notice = null)
  profileJob?.cancel()
  profileJob = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> _profileState.value = _profileState.value.copy(isLoading = false, notice = errorNotice(msg)) }
  ) {
   _profileState.value = ProfileUiState(isLoading = false, summary = gamificationRepository.getProfileSummary(), notice = null)
  }
 }

 fun loadDailyGoal(force: Boolean = false) {
  val current = _dailyGoalState.value
  if (current.isLoading || (!force && current.dashboard != null)) return
  _dailyGoalState.value = current.copy(isLoading = true, notice = loadingNotice())
  dailyGoalJob?.cancel()
  dailyGoalJob = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> _dailyGoalState.value = _dailyGoalState.value.copy(isLoading = false, notice = errorNotice(msg)) }
  ) {
   val dashboard = gamificationRepository.getDailyGoalDashboard()
   _dailyGoalState.value = DailyGoalUiState(isLoading = false, dashboard = dashboard, notice = null)
  }
 }

 fun updateDailyTarget(target: Int) {
  val current = _dailyGoalState.value
  if (current.isLoading) return
  if (target !in 1..20) {
   _dailyGoalState.value = current.copy(notice = errorNotice("La meta diaria debe estar entre 1 y 20 lecciones."))
   return
  }
  _dailyGoalState.value = current.copy(isLoading = true, notice = loadingNotice())
  dailyGoalJob?.cancel()
  dailyGoalJob = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> _dailyGoalState.value = _dailyGoalState.value.copy(isLoading = false, notice = errorNotice(msg)) }
  ) {
   gamificationRepository.updateDailyGoalTarget(target)
   val dashboard = gamificationRepository.getDailyGoalDashboard()
   _dailyGoalState.value = DailyGoalUiState(isLoading = false, dashboard = dashboard, notice = null)
  }
 }

 fun loadDailyChallenge(
  completion: DailyChallengeCompletion? = null,
  force: Boolean = false
 ) {
  val current = _dailyChallengeState.value
  if (current.isLoading) return
  if (!force && current.challenge != null && completion == null) return
  _dailyChallengeState.value = current.copy(isLoading = true, notice = loadingNotice())
  challengeJob = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> _dailyChallengeState.value = _dailyChallengeState.value.copy(isLoading = false, notice = errorNotice(msg)) }
  ) {
   val challenge = gamificationRepository.getDailyChallenge()
   val prev = _dailyChallengeState.value
   val baseAnswers = if (challenge.date != prev.activeDay) emptyMap() else prev.answers
   val mergedAnswers = baseAnswers.toMutableMap().apply {
    challenge.answeredToday.forEach { (qid, fb) -> putIfAbsent(qid, fb) }
   }
   _dailyChallengeState.value = DailyChallengeUiState(
    isLoading = false,
    challenge = challenge,
    answers = mergedAnswers,
    activeDay = challenge.date,
    completion = completion ?: prev.completion,
    notice = null
   )
  }
 }

 fun submitChallengeAnswer(activityVersionId: String, questionId: String, selectedOptionId: String) {
  val current = _dailyChallengeState.value
  if (current.isLoading) return
  _dailyChallengeState.value = current.copy(isLoading = true, notice = loadingNotice())
  challengeJob = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> _dailyChallengeState.value = _dailyChallengeState.value.copy(isLoading = false, notice = errorNotice(msg)) }
  ) {
   val feedback = gamificationRepository.answerChallengeQuestion(activityVersionId, questionId, selectedOptionId)
   val updatedAnswers = _dailyChallengeState.value.answers + (questionId to feedback)
   val refreshed = gamificationRepository.getDailyChallenge()
   val merged = updatedAnswers.toMutableMap().apply {
    refreshed.answeredToday.forEach { (qid, fb) -> putIfAbsent(qid, fb) }
   }
   _dailyChallengeState.value = _dailyChallengeState.value.copy(
    isLoading = false,
    challenge = refreshed,
    answers = merged,
    activeDay = refreshed.date,
    notice = null
   )
  }
 }

 fun completeChallenge(challengeId: String) {
  val current = _dailyChallengeState.value
  if (current.isLoading) return
  _dailyChallengeState.value = current.copy(isLoading = true, notice = loadingNotice())
  challengeJob = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> _dailyChallengeState.value = _dailyChallengeState.value.copy(isLoading = false, notice = errorNotice(msg)) }
  ) {
   val completion = gamificationRepository.completeDailyChallenge(challengeId)
   val refreshed = gamificationRepository.getDailyChallenge()
   _dailyChallengeState.value = _dailyChallengeState.value.copy(
    isLoading = false,
    challenge = refreshed,
    completion = completion,
    notice = null
   )
  }
 }

 /** Trae el armario del servidor (accesorios, XP y qué lleva puesto Rupi). */
 fun loadWardrobe(force: Boolean = false) {
  val current = _wardrobeState.value
  if (current.isLoading || (!force && current.wardrobe != null)) return
  _wardrobeState.value = current.copy(isLoading = true, notice = null)
  loadEquipped()
  wardrobeJob?.cancel()
  wardrobeJob = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> _wardrobeState.value = _wardrobeState.value.copy(isLoading = false, busyCode = null, notice = errorNotice(msg)) }
  ) {
   val wardrobe = gamificationRepository.getWardrobe()
   _wardrobeState.value = WardrobeUiState(isLoading = false, wardrobe = wardrobe)
  }
 }

 /** Desbloquea un accesorio (el servidor comprueba el XP) y vuelve a leer el armario. */
 fun unlockAccessory(code: String) = changeWardrobe(code) { gamificationRepository.unlockAccessory(code) }

 /** Equipa o quita un accesorio; el servidor deja uno solo por tipo, igual que en la web. */
 fun equipAccessory(code: String, equip: Boolean) = changeWardrobe(code) { gamificationRepository.equipAccessory(code, equip) }

 private fun changeWardrobe(code: String, action: suspend () -> Unit) {
  val current = _wardrobeState.value
  if (current.isLoading || current.busyCode != null) return
  _wardrobeState.value = current.copy(busyCode = code, notice = null)
  wardrobeJob?.cancel()
  wardrobeJob = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> _wardrobeState.value = _wardrobeState.value.copy(isLoading = false, busyCode = null, notice = errorNotice(msg)) }
  ) {
   action()
   val wardrobe = gamificationRepository.getWardrobe()
   _wardrobeState.value = WardrobeUiState(isLoading = false, wardrobe = wardrobe)
   // Igual que el evento rupi:accessories-changed de la web: tras equipar se vuelve a leer lo puesto.
   loadEquipped()
  }
 }

 fun clear() {
  achievementsJob?.cancel(); achievementsJob = null
  profileJob?.cancel(); profileJob = null
  dailyGoalJob?.cancel(); dailyGoalJob = null
  challengeJob?.cancel(); challengeJob = null
  wardrobeJob?.cancel(); wardrobeJob = null
  leaderboardJob?.cancel(); leaderboardJob = null
  privacyJob?.cancel(); privacyJob = null
  equippedJob?.cancel(); equippedJob = null
  _equipped.value = null

  _achievementsState.value = AchievementsUiState()
  _profileState.value = ProfileUiState()
  _dailyGoalState.value = DailyGoalUiState()
  _dailyChallengeState.value = DailyChallengeUiState()
  _wardrobeState.value = WardrobeUiState()
 }
}
