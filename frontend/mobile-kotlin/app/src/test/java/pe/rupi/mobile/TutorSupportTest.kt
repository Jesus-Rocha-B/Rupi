package pe.rupi.mobile

import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pe.rupi.mobile.data.model.TutorSupport
import pe.rupi.mobile.data.remote.SessionClientHolder
import pe.rupi.mobile.data.repository.DefaultAuthRepository
import pe.rupi.mobile.data.repository.DefaultLearningRepository
import pe.rupi.mobile.ui.viewmodel.TopicsViewModel

/** HU-15: modo del tutor por aula, como fetchTutorSupport y la nota de RupiTutorChat.tsx. */
class TutorSupportTest {

 @get:Rule
 val mainDispatcherRule = MainDispatcherRule()

 private val routeId = "11111111-2222-3333-4444-555555555555"

 @Test
 fun `textos de la nota iguales a la web`() {
  assertEquals("Rupi te da pistas para que tú encuentres la respuesta.", TutorSupport.FALLBACK.note)
  assertEquals(
   "Rupi te explica paso a paso y te muestra el resultado. Lo eligió tu docente para 3.° A.",
   TutorSupport(TutorSupport.DIRECT, "3.° A", "AULA").note
  )
  assertTrue(TutorSupport.canAsk(routeId))
  assertFalse(TutorSupport.canAsk("general"))
  assertFalse(TutorSupport.canAsk(null))
 }

 @Test
 fun `consulta tutor-support con routeId y cae en pistas ante errores`() = runTest {
  var status = 200
  var body = """{"mode":"EXPLICACION_DIRECTA","classroomName":"4.° B","source":"AULA"}"""
  MiniHttpServer { _, _ -> MiniHttpServer.Response(status, body) }.use { server ->
   val remote = server.remote()
   assertEquals(TutorSupport(TutorSupport.DIRECT, "4.° B", "AULA"), remote.getTutorSupport(routeId))
   body = """{"mode":"OTRO","classroomName":null,"source":"AULA"}"""
   assertEquals(TutorSupport.FALLBACK, remote.getTutorSupport(routeId))
   status = 500
   assertEquals(TutorSupport.FALLBACK, remote.getTutorSupport(routeId))
   assertEquals("GET /api/v1/student/tutor-support?routeId=$routeId", server.requests.first())
  }
 }

 @Test
 fun `el viewmodel solo pregunta por rutas con id valido`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  remote.tutorSupport = TutorSupport(TutorSupport.DIRECT, "5.° A", "AULA")
  val vm = TopicsViewModel(DefaultLearningRepository(remote), DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource()))
  var result: TutorSupport? = null
  vm.loadTutorSupport("general") { result = it }
  assertNull(result)
  vm.loadTutorSupport(routeId) { result = it }
  assertEquals(remote.tutorSupport, result)
  assertEquals(listOf(routeId), remote.tutorSupportCalls)
 }
}
