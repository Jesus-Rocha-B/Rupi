package pe.rupi.mobile

import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pe.rupi.mobile.data.model.ExploreCatalog
import pe.rupi.mobile.data.model.LearningRouteSummary
import pe.rupi.mobile.data.model.RouteSearchFilters
import pe.rupi.mobile.data.model.RouteSearchResult
import pe.rupi.mobile.data.remote.RupiHttpException
import pe.rupi.mobile.data.remote.RupiJsonMapper
import pe.rupi.mobile.data.remote.SessionClientHolder
import pe.rupi.mobile.data.repository.DefaultAuthRepository
import pe.rupi.mobile.data.repository.DefaultLearningRepository
import pe.rupi.mobile.ui.viewmodel.ExploreViewModel

/** Explorar roadmaps con los mismos endpoints y parámetros que ExploreRoadmapsView.tsx. */
class ExploreRoadmapsTest {

 @get:Rule
 val mainDispatcherRule = MainDispatcherRule()

 private fun vm(remote: FakeRupiRemoteDataSource): ExploreViewModel {
  val auth = DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource())
  return ExploreViewModel(DefaultLearningRepository(remote), auth)
 }

 @Test
 fun `los parametros de busqueda son los de la web`() {
  assertEquals("?limit=50", RouteSearchFilters().toQueryString())
  assertEquals(
   "?q=suma+de+fracciones&grade=3&area=MAT&limit=50",
   RouteSearchFilters(query = " suma de fracciones ", grade = 3, area = "MAT").toQueryString()
  )
  assertEquals("?grade=0&limit=50", RouteSearchFilters(grade = 0).toQueryString())
  assertEquals("?q=ni%C3%B1os%26ni%C3%B1as&limit=20", RouteSearchFilters(query = "niños&niñas", limit = 20).toQueryString())
 }

 @Test
 fun `lee el catalogo del servidor`() {
  val json = JSONObject(
   """{"query":"suma","suggestedSubjects":["Matemática",null],"totalResults":1,"routes":[{"versionRouteId":"r-1",
   "routeTitle":"Sumas andinas","description":null,"gradeNumber":2,"gradeName":"2.° grado","areaCode":"MAT",
   "areaName":"Matemática","totalNodes":8,"isEnrolled":true,"enrollmentState":"ACTIVA","category":"COMUNIDAD","authorName":"Prof. Carlos"}]}"""
  )
  val parsed = RupiJsonMapper.parseRouteSearch(json)
  assertEquals(listOf("Matemática"), parsed.suggestedSubjects)
  val route = parsed.routes.single()
  assertEquals("Sumas andinas", route.title)
  assertEquals("", route.description)
  assertTrue(route.isEnrolled)
  assertTrue(route.isCommunity)
  assertEquals(8, route.toSummary().totalNodes)
 }

 @Test
 fun `las pestanas separan oficiales y comunidad como la web`() {
  val official = RouteSearchResult("a", "Oficial", authorName = "Equipo RUPI")
  val community = RouteSearchResult("b", "Comunidad", category = "COMUNIDAD")
  val teacher = RouteSearchResult("c", "Del profe", authorName = "Prof. Ana")
  val all = listOf(official, community, teacher)
  assertEquals(listOf(official, teacher), ExploreCatalog.filterByTab(all, community = false))
  assertEquals(listOf(community, teacher), ExploreCatalog.filterByTab(all, community = true))
  assertEquals(listOf("COM", "MAT", "CYT"), ExploreCatalog.areasFor(false).map { it.first })
  assertEquals(10, ExploreCatalog.areasFor(true).size)
 }

 @Test
 fun `escribir busca 200 ms despues del ultimo cambio y pide sugerencias`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val explore = vm(remote)
  explore.open(community = false)
  assertEquals(1, remote.searchCalls.size)

  explore.setQuery("s")
  explore.setQuery("sum")
  explore.setGrade(3)
  testScheduler.advanceUntilIdle()

  assertEquals(2, remote.searchCalls.size)
  assertEquals(RouteSearchFilters(query = "sum", grade = 3, area = null, limit = 50), remote.searchCalls.last())
  assertEquals(listOf("sum"), remote.suggestionQueries)
  assertEquals(listOf("Matemática"), explore.uiState.value.suggestions)
 }

 @Test
 fun `pasar a Roadmaps RUPI quita una materia que no es oficial`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val explore = vm(remote)
  explore.open(community = true)
  explore.setArea("ART")
  testScheduler.advanceUntilIdle()
  explore.setCommunity(false)
  testScheduler.advanceUntilIdle()
  assertNull(explore.uiState.value.area)
  assertNull(remote.searchCalls.last().area)
 }

 @Test
 fun `si el catalogo falla se muestra el aviso de la web`() = runTest {
  val remote = FakeRupiRemoteDataSource().apply { searchError = java.io.IOException("timeout") }
  val explore = vm(remote)
  explore.open(community = false)
  testScheduler.advanceUntilIdle()
  assertEquals(ExploreCatalog.CATALOG_ERROR, explore.uiState.value.error)
  assertFalse(explore.uiState.value.isLoading)
 }

 @Test
 fun `una ruta nueva se inscribe antes de abrirse y una inscrita se abre directo`() = runTest {
  val remote = FakeRupiRemoteDataSource().apply {
   searchResults = listOf(RouteSearchResult("r-new", "Nueva"), RouteSearchResult("r-mine", "Mía", isEnrolled = true))
  }
  val explore = vm(remote)
  explore.open(community = false)
  testScheduler.advanceUntilIdle()
  val opened = mutableListOf<LearningRouteSummary>()

  explore.openRoute(explore.uiState.value.results[1], emptySet()) { opened += it }
  explore.openRoute(explore.uiState.value.results[0], emptySet()) { opened += it }
  testScheduler.advanceUntilIdle()

  assertEquals(listOf("r-new"), remote.enrolledRouteIds)
  assertEquals(listOf("r-mine", "r-new"), opened.map { it.versionRouteId })
  assertTrue(explore.uiState.value.results.all { it.isEnrolled })
  assertNull(explore.uiState.value.enrollingId)
 }

 @Test
 fun `si la inscripcion falla no se abre la ruta y se muestra el motivo`() = runTest {
  val remote = FakeRupiRemoteDataSource().apply {
   searchResults = listOf(RouteSearchResult("r-new", "Nueva"))
   enrollError = RupiHttpException(409, "Esta ruta no está disponible para tu grado.")
  }
  val explore = vm(remote)
  explore.open(community = false)
  testScheduler.advanceUntilIdle()
  var opened = false
  explore.openRoute(explore.uiState.value.results[0], emptySet()) { opened = true }
  testScheduler.advanceUntilIdle()
  assertFalse(opened)
  assertEquals("Esta ruta no está disponible para tu grado.", explore.uiState.value.error)
 }
}
