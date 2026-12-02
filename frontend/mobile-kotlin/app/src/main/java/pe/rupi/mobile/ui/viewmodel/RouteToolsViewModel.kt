package pe.rupi.mobile.ui.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pe.rupi.mobile.data.model.LearningRouteSummary
import pe.rupi.mobile.data.model.NodeReview
import pe.rupi.mobile.data.model.ReviewSubjects
import pe.rupi.mobile.data.model.ReviewTopic
import pe.rupi.mobile.data.model.RouteDiploma
import pe.rupi.mobile.data.repository.AuthRepository
import pe.rupi.mobile.data.repository.LearningRepository

/**
 * Estado de una consulta de una pantalla: [key] dice de qué ruta (o parada) son los datos, para no mostrar
 * los de otra ruta mientras llegan los nuevos.
 */
data class LoadState<T>(
 val key: String? = null,
 val isLoading: Boolean = false,
 val data: T? = null,
 val error: String? = null
)

/**
 * Herramientas de una ruta que la web ofrece alrededor del camino: diploma, repaso por parada, refuerzos,
 * recordatorios, calendario y descargas. Cada una tiene su propio estado y su propio trabajo.
 */
class RouteToolsViewModel(
 private val learningRepository: LearningRepository,
 private val authRepository: AuthRepository
) : ViewModel() {

 private val jobs = mutableMapOf<String, Job>()

 private val _diploma = MutableStateFlow(LoadState<RouteDiploma>())
 val diploma: StateFlow<LoadState<RouteDiploma>> = _diploma.asStateFlow()

 /** Diploma de la ruta: el servidor responde 400 si aún faltan paradas, y ese aviso se muestra tal cual. */
 fun loadDiploma(routeId: String, force: Boolean = false) =
  load("diploma", _diploma, routeId, force) { learningRepository.getRouteDiploma(routeId) }

 private val _reviewTopics = MutableStateFlow(LoadState<List<ReviewTopic>>())
 val reviewTopics: StateFlow<LoadState<List<ReviewTopic>>> = _reviewTopics.asStateFlow()

 private val _review = MutableStateFlow(LoadState<NodeReview>())
 val review: StateFlow<LoadState<NodeReview>> = _review.asStateFlow()

 /** Vuelta de preguntas por materia: cada repaso abierto muestra las tres siguientes del banco. */
 private val reviewRounds = mutableMapOf<String, Int>()
 var reviewRound: Int = 0
  private set

 fun loadReviewTopics(routes: List<LearningRouteSummary>, force: Boolean = false) =
  load("reviewTopics", _reviewTopics, "topics", force, ReviewSubjects.TOPICS_ERROR) {
   learningRepository.getReviewTopics(routes)
  }

 fun loadReview(topic: ReviewTopic, force: Boolean = false) {
  val key = "${topic.route.versionRouteId}:${topic.node.id}"
  if (!force && _review.value.key == key && (_review.value.isLoading || _review.value.data != null)) return
  val roundKey = topic.subjectCode
  reviewRound = reviewRounds[roundKey] ?: 0
  reviewRounds[roundKey] = reviewRound + 1
  load("review", _review, key, true, ReviewSubjects.REVIEW_ERROR) {
   learningRepository.getNodeReview(topic.route.versionRouteId, topic.node.id)
  }
 }

 internal fun <T> load(
  name: String,
  flow: MutableStateFlow<LoadState<T>>,
  key: String,
  force: Boolean,
  errorText: String? = null,
  block: suspend () -> T
 ) {
  val current = flow.value
  if (!force && current.key == key && (current.isLoading || current.data != null)) return
  flow.value = LoadState(key = key, isLoading = true, data = if (current.key == key) current.data else null)
  jobs[name]?.cancel()
  jobs[name] = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> if (flow.value.key == key) flow.value = flow.value.copy(isLoading = false, error = errorText ?: msg) }
  ) {
   val data = block()
   if (flow.value.key == key) flow.value = LoadState(key = key, isLoading = false, data = data)
  }
 }

 fun clear() {
  jobs.values.forEach { it.cancel() }
  jobs.clear()
  _diploma.value = LoadState()
  _reviewTopics.value = LoadState()
  _review.value = LoadState()
  reviewRounds.clear()
 }
}
