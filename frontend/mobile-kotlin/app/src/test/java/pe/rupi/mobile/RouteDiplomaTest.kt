package pe.rupi.mobile

import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pe.rupi.mobile.data.remote.RupiHttpException
import pe.rupi.mobile.data.remote.RupiJsonMapper
import pe.rupi.mobile.data.remote.SessionClientHolder
import pe.rupi.mobile.data.repository.DefaultAuthRepository
import pe.rupi.mobile.data.repository.DefaultLearningRepository
import pe.rupi.mobile.ui.viewmodel.RouteToolsViewModel

/** Diploma de ruta (`GET student/learning-routes/{id}/diploma`). */
class RouteDiplomaTest {

 @get:Rule
 val mainDispatcherRule = MainDispatcherRule()

 private fun vm(remote: FakeRupiRemoteDataSource) = RouteToolsViewModel(
  DefaultLearningRepository(remote),
  DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource())
 )

 @Test
 fun `lee el diploma con su insignia y competencias`() {
  val json = JSONObject(
   """{"versionRouteId":"r-1","routeTitle":"Sumas andinas","studentName":"Mateo Quispe","schoolName":"I.E. 38001",
   "gradeNumber":3,"gradeName":"3.° grado","areaName":"Matemática","totalCompletedNodes":8,"totalNodes":8,
   "totalExperienceEarned":640,"completedAt":"2026-11-30T15:04:05Z",
   "graduationBadge":{"code":"GRAD","name":"Gran Gallito de Oro","description":"Completaste la ruta","icon":"award"},
   "competencies":[{"code":"C1","name":"Resuelve problemas de cantidad"},{"code":"C2","name":null}],
   "rupiHonorMessage":"¡Felicitaciones!"}"""
  )
  val diploma = RupiJsonMapper.parseRouteDiploma(json)
  assertEquals("Mateo Quispe", diploma.studentName)
  assertEquals("Gran Gallito de Oro", diploma.badgeName)
  assertEquals(listOf("Resuelve problemas de cantidad"), diploma.competencies)
  assertEquals("30/11/2026", diploma.completedOnText())
  assertEquals(640, diploma.totalExperience)
 }

 @Test
 fun `el diploma se carga para la ruta pedida`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val tools = vm(remote)
  tools.loadDiploma("r-9")
  val state = tools.diploma.value
  assertEquals("r-9", state.key)
  assertEquals("r-9", state.data?.versionRouteId)
  assertFalse(state.isLoading)
 }

 @Test
 fun `si faltan paradas se muestra el aviso del servidor`() = runTest {
  val remote = FakeRupiRemoteDataSource().apply {
   diplomaHandler = { throw RupiHttpException(400, "Aún no has completado todas las paradas de la ruta para obtener tu diploma escolar.") }
  }
  val tools = vm(remote)
  tools.loadDiploma("r-1")
  assertEquals(
   "Aún no has completado todas las paradas de la ruta para obtener tu diploma escolar.",
   tools.diploma.value.error
  )
  assertNull(tools.diploma.value.data)
 }
}
