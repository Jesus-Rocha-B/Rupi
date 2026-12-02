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
import pe.rupi.mobile.data.model.EvaluationReminder
import pe.rupi.mobile.data.model.Reinforcement
import pe.rupi.mobile.data.model.RouteSchedule
import pe.rupi.mobile.data.model.DownloadItem
import pe.rupi.mobile.data.model.DownloadStatus
import pe.rupi.mobile.data.model.OfficialStudyResource
import pe.rupi.mobile.data.model.UnitDownloads
import pe.rupi.mobile.data.remote.PackageIntegrityException
import pe.rupi.mobile.data.remote.RupiHttpException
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

 private val _reinforcement = MutableStateFlow(LoadState<Reinforcement>())
 val reinforcement: StateFlow<LoadState<Reinforcement>> = _reinforcement.asStateFlow()
 private val _savingResource = MutableStateFlow<String?>(null)
 val savingResource: StateFlow<String?> = _savingResource.asStateFlow()

 /** Consulta el refuerzo de la parada; lo ya marcado como practicado se conserva, como en la web. */
 fun loadReinforcement(routeId: String, nodeId: String) {
  val key = "$routeId:$nodeId"
  val previous = _reinforcement.value.takeIf { it.key == key }?.data
  load("reinforcement", _reinforcement, key, true, Reinforcement.LOAD_ERROR) {
   val fresh = learningRepository.refreshReinforcement(routeId, nodeId)
   fresh.copy(resources = fresh.resources.map { r ->
    r.copy(completed = r.completed || previous?.resources?.any { it.id == r.id && it.completed } == true)
   })
  }
 }

 fun completeReinforcement(routeId: String, nodeId: String, resourceId: String) {
  if (_savingResource.value != null) return
  val key = "$routeId:$nodeId"
  _savingResource.value = resourceId
  jobs["reinforcementSave"]?.cancel()
  jobs["reinforcementSave"] = launchSessionAware(
   authRepository = authRepository,
   onError = {
    _savingResource.value = null
    if (_reinforcement.value.key == key) _reinforcement.value = _reinforcement.value.copy(error = Reinforcement.SAVE_ERROR)
   }
  ) {
   learningRepository.completeReinforcement(routeId, nodeId, resourceId)
   _savingResource.value = null
   val state = _reinforcement.value
   if (state.key == key) {
    _reinforcement.value = state.copy(
     error = null,
     data = state.data?.copy(resources = state.data.resources.map { if (it.id == resourceId) it.copy(completed = true) else it })
    )
   }
  }
 }

 private val _calendar = MutableStateFlow(LoadState<RouteSchedule>())
 val calendar: StateFlow<LoadState<RouteSchedule>> = _calendar.asStateFlow()
 private val _reminders = MutableStateFlow(LoadState<List<EvaluationReminder>>())
 val reminders: StateFlow<LoadState<List<EvaluationReminder>>> = _reminders.asStateFlow()
 private val _readingReminder = MutableStateFlow<String?>(null)
 val readingReminder: StateFlow<String?> = _readingReminder.asStateFlow()

 fun loadCalendar(routeId: String, force: Boolean = false) =
  load("calendar", _calendar, routeId, force, RouteSchedule.LOAD_ERROR) { learningRepository.getStudentCalendar(routeId) }

 /** Recordatorios de evaluaciones. Un aviso que ya marcaste como leído no vuelve a aparecer como nuevo. */
 fun loadReminders(routeId: String) {
  val previous = _reminders.value.takeIf { it.key == routeId }?.data
  load("reminders", _reminders, routeId, true, EvaluationReminder.LOAD_ERROR) {
   learningRepository.getReminders(routeId).map { item ->
    item.copy(read = item.read || previous?.any { it.id == item.id && it.read } == true)
   }
  }
 }

 fun markReminderRead(routeId: String, reminderId: String) {
  if (_readingReminder.value != null) return
  _readingReminder.value = reminderId
  jobs["reminderRead"]?.cancel()
  jobs["reminderRead"] = launchSessionAware(
   authRepository = authRepository,
   onError = {
    _readingReminder.value = null
  _studyResources.value = LoadState()
  _downloads.value = emptyMap()
    if (_reminders.value.key == routeId) _reminders.value = _reminders.value.copy(error = EvaluationReminder.READ_ERROR)
    loadReminders(routeId)
   }
  ) {
   learningRepository.markReminderRead(routeId, reminderId)
   _readingReminder.value = null
   val state = _reminders.value
   if (state.key == routeId) {
    _reminders.value = state.copy(error = null, data = state.data?.map { if (it.id == reminderId) it.copy(read = true) else it })
   }
  }
 }

 private val _studyResources = MutableStateFlow(LoadState<List<OfficialStudyResource>>())
 val studyResources: StateFlow<LoadState<List<OfficialStudyResource>>> = _studyResources.asStateFlow()
 private val _downloads = MutableStateFlow<Map<String, DownloadStatus>>(emptyMap())
 val downloads: StateFlow<Map<String, DownloadStatus>> = _downloads.asStateFlow()

 fun loadStudyResources(routeId: String, force: Boolean = false) =
  load("studyResources", _studyResources, routeId, force, UnitDownloads.RESOURCES_ERROR) { learningRepository.getStudyResources(routeId) }

 /**
  * Descarga una unidad o parada y la guarda con [save] (devuelve dónde quedó). Los mensajes de error son los
  * de UnitDownloadPanel.tsx: 404/409 muestran el texto del servidor y un archivo que no coincide con su SHA-256
  * no se guarda.
  */
 fun download(routeId: String, routeTitle: String, item: DownloadItem, save: suspend (fileName: String, bytes: ByteArray) -> String) {
  val statusKey = (if (item.isNode) "node:" else "unit:") + item.key
  if (_downloads.value[statusKey] == DownloadStatus.Loading) return
  _downloads.value = _downloads.value + (statusKey to DownloadStatus.Loading)
  jobs["download:$statusKey"]?.cancel()
  jobs["download:$statusKey"] = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> _downloads.value = _downloads.value + (statusKey to DownloadStatus.Failed(msg)) }
  ) {
   val status = try {
    val pack = learningRepository.downloadStudyPackage(routeId, item.key, item.isNode)
    val name = UnitDownloads.fileName(pack.contentDisposition, "rupi-$routeTitle-${item.title}")
    DownloadStatus.Done(name, save(name, pack.bytes))
   } catch (e: PackageIntegrityException) {
    DownloadStatus.Failed(UnitDownloads.INCOMPLETE)
   } catch (e: java.net.SocketTimeoutException) {
    DownloadStatus.Failed(UnitDownloads.TIMEOUT)
   } catch (e: RupiHttpException) {
    DownloadStatus.Failed(if (e.status == 404 || e.status == 409) e.message ?: UnitDownloads.GENERIC else UnitDownloads.GENERIC)
   } catch (e: java.io.IOException) {
    DownloadStatus.Failed(UnitDownloads.GENERIC)
   }
   _downloads.value = _downloads.value + (statusKey to status)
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
  _reinforcement.value = LoadState()
  _savingResource.value = null
  _calendar.value = LoadState()
  _reminders.value = LoadState()
  _readingReminder.value = null
 }
}
