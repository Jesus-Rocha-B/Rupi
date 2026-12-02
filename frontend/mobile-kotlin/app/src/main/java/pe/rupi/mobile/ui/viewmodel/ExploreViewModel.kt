package pe.rupi.mobile.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pe.rupi.mobile.data.model.ExploreCatalog
import pe.rupi.mobile.data.model.LearningRouteSummary
import pe.rupi.mobile.data.model.RouteSearchFilters
import pe.rupi.mobile.data.model.RouteSearchResult
import pe.rupi.mobile.data.model.RupiSessionExpired
import pe.rupi.mobile.data.repository.AuthRepository
import pe.rupi.mobile.data.repository.LearningRepository

/** Estado de Explorar roadmaps (catálogo con búsqueda, filtros, sugerencias e inscripción). */
data class ExploreUiState(
 val community: Boolean = false,
 val query: String = "",
 val grade: Int? = null,
 val area: String? = null,
 val isLoading: Boolean = false,
 val loaded: Boolean = false,
 val results: List<RouteSearchResult> = emptyList(),
 val suggestions: List<String> = emptyList(),
 val enrollingId: String? = null,
 val error: String? = null
) {
 val visibleRoutes: List<RouteSearchResult>
  get() = ExploreCatalog.filterByTab(results, community)

 val hasActiveFilters: Boolean
  get() = grade != null || area != null
}

/**
 * Explorar roadmaps como ExploreRoadmapsView.tsx: el catálogo se vuelve a pedir 200 ms después del último
 * cambio de texto o filtro (`student/learning-routes/search?q=&grade=&area=&limit=50`), las sugerencias de
 * materias salen de `student/learning-routes/suggestions?q=&limit=6` y una ruta nueva se inscribe con
 * `POST student/learning-routes/{id}/enroll` antes de abrirla.
 */
class ExploreViewModel(
 private val learningRepository: LearningRepository,
 private val authRepository: AuthRepository
) : ViewModel() {

 companion object {
  const val DEBOUNCE_MS = 200L
 }

 private val _uiState = MutableStateFlow(ExploreUiState())
 val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

 private var searchJob: Job? = null
 private var suggestionsJob: Job? = null
 private var enrollJob: Job? = null

 fun open(community: Boolean) {
  _uiState.value = _uiState.value.copy(community = community)
  if (!_uiState.value.loaded && !_uiState.value.isLoading) search(immediate = true)
 }

 fun setCommunity(community: Boolean) {
  val state = _uiState.value
  if (state.community == community) return
  // En Roadmaps RUPI solo hay tres materias oficiales: otra materia elegida en Comunidad se quita.
  val keepArea = community || state.area == null || state.area in ExploreCatalog.OFFICIAL_AREA_CODES
  _uiState.value = state.copy(community = community, area = if (keepArea) state.area else null)
  if (!keepArea) search()
 }

 fun setQuery(query: String) {
  if (query == _uiState.value.query) return
  _uiState.value = _uiState.value.copy(query = query, suggestions = if (query.isBlank()) emptyList() else _uiState.value.suggestions)
  search()
  loadSuggestions(query)
 }

 fun setGrade(grade: Int?) {
  if (grade == _uiState.value.grade) return
  _uiState.value = _uiState.value.copy(grade = grade)
  search()
 }

 fun setArea(area: String?) {
  if (area == _uiState.value.area) return
  _uiState.value = _uiState.value.copy(area = area)
  search()
 }

 fun retry() = search(immediate = true)

 private fun search(immediate: Boolean = false) {
  searchJob?.cancel()
  _uiState.value = _uiState.value.copy(isLoading = true, error = null)
  searchJob = viewModelScope.launch {
   if (!immediate) delay(DEBOUNCE_MS)
   val state = _uiState.value
   val filters = RouteSearchFilters(query = state.query.trim(), grade = state.grade, area = state.area, limit = 50)
   try {
    val response = learningRepository.searchRoutes(filters)
    _uiState.value = _uiState.value.copy(isLoading = false, loaded = true, results = response.routes, error = null)
   } catch (e: CancellationException) {
    throw e
   } catch (e: RupiSessionExpired) {
    authRepository.handleSessionExpired(e)
   } catch (_: Exception) {
    _uiState.value = _uiState.value.copy(isLoading = false, error = ExploreCatalog.CATALOG_ERROR)
   }
  }
 }

 /** Sugerencias de materias mientras se escribe; si falla la red se queda en silencio, como la web. */
 private fun loadSuggestions(query: String) {
  suggestionsJob?.cancel()
  val trimmed = query.trim()
  if (trimmed.isEmpty()) return
  suggestionsJob = viewModelScope.launch {
   delay(DEBOUNCE_MS)
   try {
    val suggestions = learningRepository.getSubjectSuggestions(trimmed)
    _uiState.value = _uiState.value.copy(suggestions = suggestions)
   } catch (e: CancellationException) {
    throw e
   } catch (e: RupiSessionExpired) {
    authRepository.handleSessionExpired(e)
   } catch (_: Exception) {
   }
  }
 }

 /**
  * Abre un roadmap del catálogo. Si el estudiante aún no está inscrito, lo inscribe primero y marca la tarjeta
  * como inscrita. Si la inscripción falla se muestra el aviso (la web abre igual la ruta; aquí no se abre una
  * ruta que el servidor no dejaría ver).
  */
 fun openRoute(route: RouteSearchResult, enrolledIds: Set<String>, onOpen: (LearningRouteSummary) -> Unit) {
  if (_uiState.value.enrollingId != null) return
  if (route.isEnrolled || route.versionRouteId in enrolledIds) {
   onOpen(route.toSummary())
   return
  }
  _uiState.value = _uiState.value.copy(enrollingId = route.versionRouteId, error = null)
  enrollJob?.cancel()
  enrollJob = launchSessionAware(
   authRepository = authRepository,
   onError = { msg -> _uiState.value = _uiState.value.copy(enrollingId = null, error = msg) }
  ) {
   val detail = learningRepository.enrollInRoute(route.versionRouteId)
   _uiState.value = _uiState.value.copy(
    enrollingId = null,
    results = _uiState.value.results.map { if (it.versionRouteId == route.versionRouteId) it.copy(isEnrolled = true) else it }
   )
   val summary = detail.route
   onOpen(
    if (summary.versionRouteId.isBlank()) route.toSummary()
    else summary.copy(category = route.category, authorName = route.authorName)
   )
  }
 }

 fun clear() {
  searchJob?.cancel()
  suggestionsJob?.cancel()
  enrollJob?.cancel()
  _uiState.value = ExploreUiState()
 }
}
