package pe.rupi.mobile

import org.json.JSONException
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import pe.rupi.mobile.data.model.RupiSessionExpired
import pe.rupi.mobile.data.remote.NetworkErrors
import pe.rupi.mobile.data.remote.RupiApi
import pe.rupi.mobile.data.remote.RupiHttpException
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger

/** Reintentos de lecturas y mensajes amables, con las mismas reglas que services/http.ts de la web. */
class NetworkRetryTest {
 private lateinit var server: ServerSocket
 private val hits = AtomicInteger()
 @Volatile private var statuses: List<Int> = listOf(200)

 /** Servidor HTTP mínimo en 127.0.0.1 que responde, en orden, los códigos de [statuses]. */
 @Before
 fun start() {
  server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
  Thread {
   while (!server.isClosed) {
    val socket = try { server.accept() } catch (_: Exception) { break }
    socket.use {
     val reader = it.getInputStream().bufferedReader()
     var length = 0
     while (true) {
      val line = reader.readLine() ?: break
      if (line.isEmpty()) break
      if (line.startsWith("Content-Length:", ignoreCase = true)) length = line.substringAfter(':').trim().toInt()
     }
     repeat(length) { reader.read() }
     val index = hits.getAndIncrement()
     val status = statuses.getOrElse(index) { statuses.last() }
     val body = if (status == 200) "{\"ok\":true}" else "{}"
     val response = "HTTP/1.1 $status X\r\nContent-Type: application/json\r\nContent-Length: ${body.length}\r\n" +
      "Connection: close\r\n\r\n$body"
     it.getOutputStream().apply { write(response.toByteArray()); flush() }
    }
   }
  }.apply { isDaemon = true }.start()
 }

 @After
 fun stop() = server.close()

 private fun api() = RupiApi("http://127.0.0.1:${server.localPort}", retryDelaysMs = listOf(1L, 1L))

 @Test
 fun `una lectura que recibe 503 se reintenta y termina bien`() {
  statuses = listOf(503, 502, 200)
  assertEquals("{\"ok\":true}", api().request("/api/v1/student/experience"))
  assertEquals(3, hits.get())
 }

 @Test
 fun `una lectura se reintenta solo dos veces`() {
  statuses = listOf(504)
  val error = assertThrows(RupiHttpException::class.java) { api().request("/api/v1/student/experience") }
  assertEquals(504, error.status)
  assertEquals(3, hits.get())
 }

 @Test
 fun `las escrituras nunca se reintentan`() {
  statuses = listOf(503, 200)
  assertThrows(RupiHttpException::class.java) { api().request("/api/v1/student/daily-goal/target?target=3", "PUT") }
  assertEquals(1, hits.get())
 }

 @Test
 fun `un 4xx no se reintenta`() {
  statuses = listOf(404, 200)
  assertThrows(RupiHttpException::class.java) { api().request("/api/v1/student/badges/catalog") }
  assertEquals(1, hits.get())
 }

 @Test
 fun `la sesion cerrada no se reintenta`() {
  statuses = listOf(401, 200)
  assertThrows(RupiSessionExpired::class.java) { api().request("/api/v1/student/experience") }
  assertEquals(1, hits.get())
 }

 @Test
 fun `withReadRetry reintenta fallos de red con las esperas de la web`() {
  val waits = mutableListOf<Long>()
  var calls = 0
  val result = RupiApi.withReadRetry("GET", sleep = { waits += it }) {
   calls++
   if (calls < 3) throw IOException("timeout")
   "listo"
  }
  assertEquals("listo", result)
  assertEquals(listOf(400L, 1200L), waits)
 }

 @Test
 fun `withReadRetry no reintenta un POST que falla por red`() {
  var calls = 0
  assertThrows(IOException::class.java) {
   RupiApi.withReadRetry("POST", sleep = {}) { calls++; throw IOException("reset") }
  }
  assertEquals(1, calls)
 }

 @Test
 fun `los fallos de red muestran un mensaje amable y los del servidor se respetan`() {
  val friendly = NetworkErrors.CONNECTION_MESSAGE
  assertEquals("No pudimos conectar con Rupi. Revisa tu conexión e inténtalo de nuevo.", friendly)
  assertEquals(friendly, NetworkErrors.friendlyMessage(java.net.ConnectException("failed to connect to /10.0.2.2")))
  assertEquals(friendly, NetworkErrors.friendlyMessage(java.net.SocketTimeoutException("timeout")))
  assertEquals(friendly, NetworkErrors.friendlyMessage(RupiHttpException(503, "Service Unavailable")))
  assertEquals(friendly, NetworkErrors.friendlyMessage(JSONException("Value <html> of type java.lang.String")))
  assertEquals("Ya estás inscrito.", NetworkErrors.friendlyMessage(RupiHttpException(409, "Ya estás inscrito.")))
  assertEquals(friendly, NetworkErrors.friendlyMessage(IllegalStateException()))
 }
}
