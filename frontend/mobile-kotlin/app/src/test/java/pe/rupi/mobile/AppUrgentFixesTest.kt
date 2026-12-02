package pe.rupi.mobile

import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import pe.rupi.mobile.data.model.TutorConsent
import pe.rupi.mobile.data.remote.NotStudentAccount
import pe.rupi.mobile.data.remote.RupiHttpException
import pe.rupi.mobile.data.remote.RupiJsonMapper
import pe.rupi.mobile.data.remote.RupiServerConfig
import pe.rupi.mobile.data.repository.DefaultLearningRepository
import pe.rupi.mobile.ui.viewmodel.LoginErrors

/** Pruebas de los 3 arreglos urgentes: permiso del Tutor IA, login seguro y servidor configurable. */
class AppUrgentFixesTest {

 @get:Rule
 val mainDispatcherRule = MainDispatcherRule()

 // --- Servidor configurable -------------------------------------------------------------------

 @Test
 fun `el servidor configurado manda y pierde la barra final`() {
  assertEquals("https://rupi.colegio.pe", RupiServerConfig.resolve(" https://rupi.colegio.pe/ ", debug = false, emulator = false))
  assertEquals("http://192.168.0.11:8081", RupiServerConfig.resolve("http://192.168.0.11:8081", debug = true, emulator = true))
 }

 @Test
 fun `sin configurar solo el emulador en debug tiene servidor`() {
  assertEquals(RupiServerConfig.EMULATOR_SERVER, RupiServerConfig.resolve("", debug = true, emulator = true))
  assertNull(RupiServerConfig.resolve("", debug = true, emulator = false))
  assertNull(RupiServerConfig.resolve(null, debug = false, emulator = true))
 }

 // --- Login: mismos mensajes que la web por cada caso y rol ------------------------------------

 @Test
 fun `credenciales incorrectas dan el aviso de la web y no el de sesion vencida`() {
  assertEquals(LoginErrors.CREDENTIALS, LoginErrors.message(RupiHttpException(401, "x")))
  assertEquals(LoginErrors.CREDENTIALS, LoginErrors.message(RupiHttpException(400, "x")))
 }

 @Test
 fun `bloqueos y limite de intentos dicen cuanto esperar`() {
  assertEquals(
   "Muchos intentos seguidos. Espera 5 minutos con tu profe y vuelve a probar.",
   LoginErrors.message(RupiHttpException(429, "x", retryAfterSeconds = 300))
  )
  assertEquals(
   "Por seguridad, tu cuenta se bloqueó un ratito. Vuelve a probar en 1 minuto o pide ayuda a tu profe.",
   LoginErrors.message(RupiHttpException(423, "x", retryAfterSeconds = 40))
  )
  assertEquals(LoginErrors.LOCKED, LoginErrors.message(RupiHttpException(423, "x")))
 }

 @Test
 fun `docente y administracion reciben su aviso de rol`() {
  assertEquals(LoginErrors.ADMIN, LoginErrors.message(RupiHttpException(403, "x")))
  assertEquals(LoginErrors.TEACHER, LoginErrors.message(RupiHttpException(428, "x")))
  assertEquals(LoginErrors.TEACHER, LoginErrors.message(NotStudentAccount("DOCENTE")))
  assertEquals(LoginErrors.ADMIN, LoginErrors.message(NotStudentAccount("ADMIN")))
 }

 @Test
 fun `fallos de red y direccion invalida no muestran textos de desarrollo`() {
  val network = LoginErrors.message(java.net.ConnectException("failed to connect to /10.0.2.2 (port 8081)"))
  assertEquals(LoginErrors.CONNECTION, network)
  assertFalse(network.contains("8081"))
  assertEquals(LoginErrors.INVALID_SERVER, LoginErrors.message(IllegalArgumentException("Usa HTTPS.")))
 }

 @Test
 fun `el login ya no prueba IPs fijas de la red`() {
  val source = java.io.File("src/main/java/pe/rupi/mobile/ui/viewmodel/AuthViewModel.kt").readText()
  listOf("192.168.0.11", "192.168.0.9", "127.0.0.1:8081", "candidates").forEach {
   assertFalse("AuthViewModel aún contiene $it", source.contains(it))
  }
  val login = java.io.File("src/main/java/pe/rupi/mobile/ui/screens/LoginAndTopicsScreens.kt").readText()
  assertFalse(login.contains("api.rupi.pe"))
 }

 // --- Permiso del apoderado (Tutor IA) ---------------------------------------------------------

 @Test
 fun `el permiso se lee como lo envia el servidor`() {
  val granted = RupiJsonMapper.parseTutorConsent(
   JSONObject("""{"granted":true,"state":"OTORGADO","tutorName":"Rosa Quispe","relation":"Madre / Padre","versionNotice":"v1"}""")
  )
  assertTrue(granted.granted)
  assertEquals("Rosa Quispe", granted.tutorName)
  val pending = RupiJsonMapper.parseTutorConsent(JSONObject("""{"granted":false,"state":"PENDIENTE","tutorName":null}"""))
  assertFalse(pending.granted)
  assertEquals("PENDIENTE", pending.state)
  assertNull(pending.tutorName)
 }

 @Test
 fun `otorgar exige el nombre del apoderado como la web y el servidor`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val repo = DefaultLearningRepository(remote)
  try {
   repo.updateTutorConsent(true, " Al ", "Tutor legal")
   fail("Debía pedir el nombre completo")
  } catch (e: IllegalArgumentException) {
   assertTrue(e.message!!.contains("nombre completo del apoderado"))
  }
  assertTrue(remote.consentUpdates.isEmpty())

  val saved = repo.updateTutorConsent(true, " Rosa Quispe ", "")
  assertTrue(saved.granted)
  assertEquals(Triple(true, "Rosa Quispe", TutorConsent.RELATIONS.first()), remote.consentUpdates.single())

  // Revocar no necesita nombre.
  assertFalse(repo.updateTutorConsent(false, "", "Tutor legal").granted)
 }
}
