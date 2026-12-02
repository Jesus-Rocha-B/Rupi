package pe.rupi.mobile.ui.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pe.rupi.mobile.data.model.JoinRouteResult
import pe.rupi.mobile.data.model.TutorConsent
import pe.rupi.mobile.data.model.TutorSupport
import pe.rupi.mobile.data.repository.AuthRepository
import pe.rupi.mobile.data.repository.LearningRepository
import pe.rupi.mobile.ui.state.TopicsUiState

class TopicsViewModel(
 private val learningRepository: LearningRepository,
 private val authRepository: AuthRepository
) : ViewModel() {

 private var activeJob: Job? = null
 private var tutorJob: Job? = null
 private var consentJob: Job? = null

 private val _uiState = MutableStateFlow(TopicsUiState())
 val uiState: StateFlow<TopicsUiState> = _uiState.asStateFlow()

 fun loadRoutes(force: Boolean = false) {
  val current = _uiState.value
  if (current.isLoading || (!force && current.routesLoaded)) return
  _uiState.value = current.copy(isLoading = true, notice = loadingNotice())
  activeJob?.cancel()
  activeJob = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> _uiState.value = _uiState.value.copy(isLoading = false, notice = errorNotice(msg)) }
  ) {
   val items = learningRepository.getLearningRoutes()
   _uiState.value = TopicsUiState(isLoading = false, routes = items, routesLoaded = true, notice = null)
  }
 }

 fun joinByCode(rawCode: String, onJoined: (JoinRouteResult) -> Unit) {
  if (_uiState.value.isLoading) return
  val trimmed = rawCode.trim().uppercase()
  if (trimmed.isEmpty()) {
   _uiState.value = _uiState.value.copy(notice = errorNotice("Escribe el código que te dio tu profe."))
   return
  }
  _uiState.value = _uiState.value.copy(isLoading = true, notice = loadingNotice())
  activeJob?.cancel()
  activeJob = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> _uiState.value = _uiState.value.copy(isLoading = false, notice = errorNotice(msg)) }
  ) {
   val joined = learningRepository.joinRouteByCode(trimmed)
   _uiState.value = _uiState.value.copy(isLoading = false, routesLoaded = false, notice = null)
   onJoined(joined)
  }
 }

 /**
  * Pregunta al tutor Rupi por el servidor (con la sesión del estudiante). No toca el estado de la
  * pantalla de rutas: la respuesta o el error llegan solo por los callbacks.
  */
 fun askTutor(
  routeId: String?,
  message: String,
  history: List<Pair<String, String>>,
  onReply: (String) -> Unit,
  onError: (String) -> Unit
 ) {
  tutorJob?.cancel()
  tutorJob = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> onError(msg) }
  ) {
   onReply(learningRepository.askTutor(routeId, message, history))
  }
 }

 /** Modo de ayuda (pistas o explicación) que eligió el docente para el aula de esta ruta. */
 fun loadTutorSupport(routeId: String, onResult: (TutorSupport) -> Unit) {
  if (!TutorSupport.canAsk(routeId)) return
  launchSessionAware(authRepository = authRepository, onError = { onResult(TutorSupport.FALLBACK) }) {
   onResult(learningRepository.getTutorSupport(routeId))
  }
 }

 /** Lee el permiso del apoderado (igual que la web al abrir el chat y Mi Perfil). */
 fun loadTutorConsent(onResult: (TutorConsent) -> Unit, onError: (String) -> Unit = {}) {
  // Lectura independiente: la abren el chat y Mi Perfil a la vez sin cancelarse entre sí.
  launchSessionAware(authRepository = authRepository, onError = onError) {
   onResult(learningRepository.getTutorConsent())
  }
 }

 /** Otorga o revoca el permiso con el nombre y parentesco del apoderado (`PUT /student/tutor/consent`). */
 fun updateTutorConsent(
  granted: Boolean,
  tutorName: String,
  relation: String,
  onResult: (TutorConsent) -> Unit,
  onError: (String) -> Unit
 ) {
  consentJob?.cancel()
  consentJob = launchSessionAware(authRepository = authRepository, onError = onError) {
   onResult(learningRepository.updateTutorConsent(granted, tutorName, relation))
  }
 }

 fun invalidateCache() {
  _uiState.value = _uiState.value.copy(routesLoaded = false)
 }

 fun showError(message: String) {
  _uiState.value = _uiState.value.copy(isLoading = false, notice = errorNotice(message))
 }

 fun clear() {
  activeJob?.cancel()
  activeJob = null
  tutorJob?.cancel()
  tutorJob = null
  consentJob?.cancel()
  consentJob = null
  _uiState.value = TopicsUiState()
 }
}
