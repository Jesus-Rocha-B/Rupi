package pe.rupi.mobile.data.remote

/**
 * Dirección del servidor Rupi que usa la app. Ya no está escrita en el código: sale de la propiedad
 * de Gradle `rupiServerUrl` (ver README de la app) y llega como `BuildConfig.RUPI_SERVER_URL`.
 *
 * - Si está configurada, se usa esa (por ejemplo `https://rupi.colegio.edu.pe` o, en desarrollo con
 *   un celular real, `http://192.168.0.11:8081`, la IP de la PC con el backend).
 * - Si no está configurada y es una compilación de depuración en el emulador, se usa `10.0.2.2:8081`
 *   (así llama el emulador de Android a la PC donde corre el backend).
 * - En cualquier otro caso no hay servidor: la app lo dice al intentar ingresar, sin probar otras IPs.
 */
object RupiServerConfig {
 const val EMULATOR_SERVER = "http://10.0.2.2:8081"

 fun resolve(configured: String?, debug: Boolean, emulator: Boolean): String? {
  val value = configured?.trim()?.trimEnd('/').orEmpty()
  return when {
   value.isNotEmpty() -> value
   debug && emulator -> EMULATOR_SERVER
   else -> null
  }
 }
}
