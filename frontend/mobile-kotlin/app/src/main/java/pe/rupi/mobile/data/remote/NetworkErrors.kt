package pe.rupi.mobile.data.remote

import org.json.JSONException

/**
 * Mensajes amables ante fallos de red, igual que `friendlyErrorMessage` de la web (services/http.ts):
 * la persona nunca ve textos técnicos como "failed to connect to /10.0.2.2" o "timeout".
 * Los mensajes propios del servidor (detail/message) se respetan tal cual.
 */
object NetworkErrors {
 const val CONNECTION_MESSAGE = "No pudimos conectar con Rupi. Revisa tu conexión e inténtalo de nuevo."

 fun friendlyMessage(error: Throwable, fallback: String = CONNECTION_MESSAGE): String = when {
  error is java.io.IOException -> CONNECTION_MESSAGE
  error is RupiHttpException && RupiApi.isRetryableStatus(error.status) -> CONNECTION_MESSAGE
  // Respuesta que no es JSON (una página de error de un proxy, por ejemplo): también es un fallo de conexión.
  error is JSONException -> CONNECTION_MESSAGE
  else -> error.message?.trim().takeUnless { it.isNullOrEmpty() } ?: fallback
 }
}
