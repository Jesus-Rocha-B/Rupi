package pe.rupi.mobile.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pe.rupi.mobile.data.model.RupiSessionExpired
import pe.rupi.mobile.data.remote.NotStudentAccount
import pe.rupi.mobile.data.remote.RupiHttpException
import pe.rupi.mobile.data.repository.AuthRepository
import pe.rupi.mobile.data.repository.SessionState
import pe.rupi.mobile.ui.state.LoginUiState
import pe.rupi.mobile.ui.state.NoticeMessage
import pe.rupi.mobile.ui.state.NoticeTone

class AuthViewModel(
 private val authRepository: AuthRepository
) : ViewModel() {

 val sessionState: StateFlow<SessionState> = authRepository.sessionState

 private val _uiState = MutableStateFlow(LoginUiState())
 val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

 fun restoreSession(): Boolean = authRepository.restoreInitialSession()

 fun currentUsername(): String? = authRepository.currentUsername()

 fun showSessionNotice(message: String) {
  _uiState.value = _uiState.value.copy(
   isLoading = false,
   notice = NoticeMessage(text = message, tone = NoticeTone.INFO, scrollToTop = true)
  )
  authRepository.consumeUnauthenticatedNotice()
 }

 /**
  * Inicia sesión solo en el servidor configurado. Antes, si fallaba, la app reenviaba usuario y clave
  * por HTTP a varias IPs fijas de la red; ahora nunca sale de la dirección elegida y muestra el error real.
  */
 fun register(server: String, name: String, email: String, alias: String, pass: String, confirmation: String, onCreated: (String) -> Unit) {
  if (_uiState.value.isLoading) return
  if (server.isBlank()) {
   _uiState.value = LoginUiState(notice = errorNotice(LoginErrors.NO_SERVER))
   return
  }
  _uiState.value = _uiState.value.copy(isLoading = true, notice = loadingNotice())
  viewModelScope.launch {
   try {
    val username = authRepository.register(server, name, email, alias, pass, confirmation)
    _uiState.value = _uiState.value.copy(isLoading = false, notice = NoticeMessage("¡Cuenta creada! Escribe tu contraseña para ingresar.", NoticeTone.OK))
    onCreated(username)
   } catch (e: CancellationException) {
    throw e
   } catch (e: Exception) {
    _uiState.value = _uiState.value.copy(isLoading = false, notice = errorNotice(pe.rupi.mobile.data.remote.NetworkErrors.friendlyMessage(e)))
   }
  }
 }

 fun login(serverUrl: String, username: String, password: String, onSuccess: () -> Unit) {
  if (_uiState.value.isLoading) return
  val target = serverUrl.trim().trimEnd('/')
  if (target.isEmpty()) {
   _uiState.value = LoginUiState(isLoading = false, notice = errorNotice(LoginErrors.NO_SERVER))
   return
  }
  _uiState.value = LoginUiState(isLoading = true, notice = loadingNotice())
  viewModelScope.launch {
   try {
    authRepository.login(target, username, password)
    _uiState.value = LoginUiState(isLoading = false, notice = null)
    onSuccess()
   } catch (e: CancellationException) {
    throw e
   } catch (e: Exception) {
    _uiState.value = LoginUiState(isLoading = false, notice = errorNotice(LoginErrors.message(e)))
   }
  }
 }

 /** Pregunta al servidor si ofrece la sesión de prueba, como App.tsx con `fetchSessionOptions`. */
 fun checkDemoOptions(serverUrl: String) {
  val target = serverUrl.trim().trimEnd('/')
  if (target.isEmpty()) return
  viewModelScope.launch {
   val available = try { authRepository.isDemoAvailable(target) } catch (e: CancellationException) { throw e } catch (_: Exception) { false }
   _uiState.value = _uiState.value.copy(demoAvailable = available)
  }
 }

 /** Entra con la sesión de prueba (`POST auth/demo`); solo se ofrece si el servidor la anunció. */
 fun loginDemo(serverUrl: String, onSuccess: () -> Unit) {
  if (_uiState.value.isLoading || !_uiState.value.demoAvailable) return
  val target = serverUrl.trim().trimEnd('/')
  if (target.isEmpty()) return
  _uiState.value = _uiState.value.copy(isLoading = true, notice = loadingNotice())
  viewModelScope.launch {
   try {
    authRepository.loginDemo(target)
    _uiState.value = _uiState.value.copy(isLoading = false, notice = null)
    onSuccess()
   } catch (e: CancellationException) {
    throw e
   } catch (e: Exception) {
    val text = if (e is NotStudentAccount) LoginErrors.message(e) else LoginErrors.DEMO_FAILED
    _uiState.value = _uiState.value.copy(isLoading = false, notice = errorNotice(text))
   }
  }
 }

 fun logout(onLoggedOut: () -> Unit, onError: (String) -> Unit) {
  viewModelScope.launch {
   try {
    authRepository.logout()
    onLoggedOut()
   } catch (e: CancellationException) {
    throw e
   } catch (e: RupiSessionExpired) {
    authRepository.handleSessionExpired(e)
   } catch (e: Exception) {
    onError(pe.rupi.mobile.data.remote.NetworkErrors.friendlyMessage(e))
   }
  }
 }
}

/**
 * Mensajes del inicio de sesión: los mismos que la web (LoginView.tsx) para cada respuesta del
 * servidor, y para cada rol (estudiante, docente con doble factor, administración).
 */
object LoginErrors {
 const val NO_SERVER =
  "Esta versión de la app no tiene configurado el servidor de Rupi. Pide ayuda a tu profe."
 const val CONNECTION = "No pudimos conectar con tu aula. Espera un momento y vuelve a intentar."
 const val CREDENTIALS = "Revisa tu usuario o contraseña con ayuda de tu profe."
 const val LOCKED = "Tu cuenta está bloqueada. Pide a tu profe que solicite el desbloqueo."
 const val ADMIN = "Esta cuenta es de administración. Ingresa desde la consola web en /admin."
 const val TEACHER = "Esta app es para estudiantes. Las cuentas docentes ingresan desde la web de Rupi."
 const val INVALID_SERVER = "La dirección del servidor de Rupi configurada en la app no es válida."
 /** Texto de LoginView.tsx cuando falla la sesión de prueba. */
 const val DEMO_FAILED = "No pudimos conectar con el servidor local de prueba."

 fun message(error: Throwable): String = when (error) {
  is NotStudentAccount -> if (error.role.equals("DOCENTE", ignoreCase = true)) TEACHER else ADMIN
  is RupiHttpException -> fromStatus(error.status, error.retryAfterSeconds)
  is java.io.IOException -> CONNECTION
  is IllegalArgumentException -> INVALID_SERVER
  else -> CONNECTION
 }

 fun fromStatus(status: Int, retryAfterSeconds: Long?): String {
  val wait = retryAfterSeconds?.takeIf { it > 0 }?.let { minutes(it) }
  return when (status) {
   429 -> if (wait != null) "Muchos intentos seguidos. Espera $wait con tu profe y vuelve a probar."
   else "Muchos intentos seguidos. Espera unos minutitos con tu profe para volver a probar."
   423 -> if (wait != null) "Por seguridad, tu cuenta se bloqueó un ratito. Vuelve a probar en $wait o pide ayuda a tu profe."
   else LOCKED
   400, 401 -> CREDENTIALS
   403 -> ADMIN
   // 428: el servidor pide el doble factor (2FA), que solo tienen las cuentas docentes.
   428 -> TEACHER
   else -> CONNECTION
  }
 }

 private fun minutes(seconds: Long): String {
  val value = ((seconds + 59) / 60).coerceAtLeast(1)
  return if (value == 1L) "1 minuto" else "$value minutos"
 }
}
