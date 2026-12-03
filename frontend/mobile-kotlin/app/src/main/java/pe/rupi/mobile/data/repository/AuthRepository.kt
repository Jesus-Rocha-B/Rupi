package pe.rupi.mobile.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pe.rupi.mobile.data.local.SessionAlertsDataSource
import pe.rupi.mobile.data.model.RupiSessionExpired
import kotlinx.coroutines.withContext
import pe.rupi.mobile.data.remote.RupiApi
import pe.rupi.mobile.data.remote.RupiRemoteDataSource
import pe.rupi.mobile.data.remote.SessionClientHolder

sealed interface SessionState {
 data class Unauthenticated(val notice: String? = null) : SessionState
 data object Authenticated : SessionState
}

/**
 * Repositorio responsable de la autenticación, sesión activa en memoria y cierre por sesión única (HU-43).
 */
interface AuthRepository {
 val sessionState: StateFlow<SessionState>
 fun restoreInitialSession(): Boolean
 suspend fun register(serverUrl: String, name: String, email: String, alias: String, password: String, confirmation: String): String
 suspend fun login(serverUrl: String, username: String, password: String)
 suspend fun isDemoAvailable(serverUrl: String): Boolean
 suspend fun loginDemo(serverUrl: String)
 suspend fun logout()
 suspend fun handleSessionExpired(error: RupiSessionExpired)
 fun consumeUnauthenticatedNotice()
 /** Nombre de usuario de la sesión actual, si se conoce (para /perfil/<alias>). */
 fun currentUsername(): String? = null
}

class DefaultAuthRepository(
 private val remote: RupiRemoteDataSource,
 private val sessionHolder: SessionClientHolder,
 private val alertsDataSource: SessionAlertsDataSource
) : AuthRepository {

 private val _sessionState = MutableStateFlow<SessionState>(SessionState.Unauthenticated())
 override val sessionState: StateFlow<SessionState> = _sessionState.asStateFlow()

 override fun currentUsername(): String? = sessionHolder.get()?.username

 override fun restoreInitialSession(): Boolean {
  if (sessionHolder.get() == null) {
   val restored = alertsDataSource.restoreSessionClient()
   if (restored != null) {
    sessionHolder.set(restored)
    // Abrir la app renueva el vencimiento de la copia guardada (los avisos siguen activos).
    alertsDataSource.renewDeviceSession(restored)
   }
  }
  val authenticated = sessionHolder.get() != null
  _sessionState.value = if (authenticated) {
   SessionState.Authenticated
  } else {
   SessionState.Unauthenticated()
  }
  return authenticated
 }

 override suspend fun register(serverUrl: String, name: String, email: String, alias: String, password: String, confirmation: String): String =
  withContext(Dispatchers.IO) { RupiApi(serverUrl).register(name, email, alias, password, confirmation) }

 override suspend fun login(serverUrl: String, username: String, password: String) {
  val client = remote.login(serverUrl, username, password)
  syncDeviceAlerts(client)
  _sessionState.value = SessionState.Authenticated
 }

 override suspend fun isDemoAvailable(serverUrl: String): Boolean = remote.isDemoAvailable(serverUrl)

 override suspend fun loginDemo(serverUrl: String) {
  val client = remote.loginDemo(serverUrl)
  syncDeviceAlerts(client)
  _sessionState.value = SessionState.Authenticated
 }

 /**
  * Deja el celular como lo pide la cuenta en el servidor: con avisos activos y permiso de Android se
  * guarda la sesión cifrada y se programan; en cualquier otro caso se borra lo que hubiera de otra cuenta.
  */
 private suspend fun syncDeviceAlerts(client: RupiApi) {
  val wantsAlerts = try {
   remote.getNotificationsDashboard().status.preferences.system
  } catch (_: Exception) {
   false
  }
  if (wantsAlerts && alertsDataSource.areDeviceNotificationsAllowed()) {
   try {
    withContext(Dispatchers.IO) { alertsDataSource.enableDeviceAlerts(client) }
    return
   } catch (_: Exception) {
   }
  }
  alertsDataSource.disableDeviceAlerts()
 }

 override suspend fun logout() {
  alertsDataSource.disableDeviceAlerts()
  remote.logout()
  sessionHolder.clear()
  _sessionState.value = SessionState.Unauthenticated()
 }

 override suspend fun handleSessionExpired(error: RupiSessionExpired) {
  alertsDataSource.disableDeviceAlerts()
  sessionHolder.clear()
  _sessionState.value = SessionState.Unauthenticated(
   notice = error.message ?: "Vuelve a iniciar sesión."
  )
 }

 override fun consumeUnauthenticatedNotice() {
  val current = _sessionState.value
  if (current is SessionState.Unauthenticated && current.notice != null) {
   _sessionState.value = SessionState.Unauthenticated(notice = null)
  }
 }
}
