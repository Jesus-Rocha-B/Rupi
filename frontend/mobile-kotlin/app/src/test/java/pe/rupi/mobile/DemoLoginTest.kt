package pe.rupi.mobile

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pe.rupi.mobile.data.remote.SessionClientHolder
import pe.rupi.mobile.data.repository.DefaultAuthRepository
import pe.rupi.mobile.data.repository.SessionState
import pe.rupi.mobile.ui.viewmodel.AuthViewModel
import pe.rupi.mobile.ui.viewmodel.LoginErrors

/** Sesión de prueba como LoginView.tsx: `auth/options` → demoAvailable y `POST auth/demo`. */
class DemoLoginTest {

 @get:Rule
 val mainDispatcherRule = MainDispatcherRule()

 @Test
 fun `options y demo con los endpoints de la web`() = runBlocking {
  var role = "ESTUDIANTE"
  MiniHttpServer { _, path ->
   when (path) {
    "/api/v1/auth/options" -> MiniHttpServer.Response(200, """{"demoAvailable":true}""")
    else -> MiniHttpServer.Response(200, """{"id":"x","role":"$role","displayName":"Carlos Rivas"}""")
   }
  }.use { server ->
   val holder = SessionClientHolder()
   val remote = pe.rupi.mobile.data.remote.DefaultRupiRemoteDataSource(holder, kotlinx.coroutines.Dispatchers.Unconfined)
   assertTrue(remote.isDemoAvailable(server.baseUrl))
   remote.loginDemo(server.baseUrl)
   assertNotNull(holder.get())
   holder.clear()
   role = "DOCENTE"
   assertTrue(runCatching { remote.loginDemo(server.baseUrl) }.exceptionOrNull() is pe.rupi.mobile.data.remote.NotStudentAccount)
   assertNull(holder.get())
   assertEquals("GET /api/v1/auth/options", server.requests[0])
   assertEquals("POST /api/v1/auth/demo", server.requests[1])
  }
 }

 @Test
 fun `sin servidor o con error no se ofrece la sesion de prueba`() = runBlocking {
  MiniHttpServer { _, _ -> MiniHttpServer.Response(404, "{}") }.use { server ->
   val remote = server.remote()
   assertFalse(remote.isDemoAvailable(server.baseUrl))
  }
  assertFalse(FakeRupiRemoteDataSource().isDemoAvailable("http://127.0.0.1:1"))
 }

 @Test
 fun `el viewmodel solo entra si el servidor la ofrece`() {
  val remote = FakeRupiRemoteDataSource()
  val auth = DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource())
  val vm = AuthViewModel(auth)
  var entered = 0
  vm.checkDemoOptions("http://10.0.2.2:8080")
  assertFalse(vm.uiState.value.demoAvailable)
  vm.loginDemo("http://10.0.2.2:8080") { entered++ }
  assertEquals(0, remote.demoLogins)

  remote.demoAvailable = true
  vm.checkDemoOptions("http://10.0.2.2:8080")
  assertTrue(vm.uiState.value.demoAvailable)
  vm.loginDemo("http://10.0.2.2:8080") { entered++ }
  assertEquals(1, entered)
  assertEquals(SessionState.Authenticated, auth.sessionState.value)

  remote.demoError = java.io.IOException("sin red")
  vm.loginDemo("http://10.0.2.2:8080") { entered++ }
  assertEquals(LoginErrors.DEMO_FAILED, vm.uiState.value.notice?.text)
  assertEquals(1, entered)
 }
}
