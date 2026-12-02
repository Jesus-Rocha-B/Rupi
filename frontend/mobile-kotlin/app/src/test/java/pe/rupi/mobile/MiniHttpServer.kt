package pe.rupi.mobile

import pe.rupi.mobile.data.remote.DefaultRupiRemoteDataSource
import pe.rupi.mobile.data.remote.RupiApi
import pe.rupi.mobile.data.remote.SessionClientHolder
import java.net.InetAddress
import java.net.ServerSocket
import java.util.Collections

/**
 * Servidor HTTP mínimo en 127.0.0.1 para probar la fuente remota real: guarda cada petición
 * ("MÉTODO ruta?query") y responde con lo que diga [handler] (código, cuerpo y cabeceras extra).
 */
class MiniHttpServer(
 var handler: (method: String, path: String) -> Response = { _, _ -> Response(200, "{}") }
) : AutoCloseable {
 data class Response(val status: Int, val body: String, val headers: Map<String, String> = emptyMap())

 private val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
 val requests: MutableList<String> = Collections.synchronizedList(mutableListOf())
 val baseUrl: String get() = "http://127.0.0.1:${socket.localPort}"

 init {
  Thread {
   while (!socket.isClosed) {
    val client = try { socket.accept() } catch (_: Exception) { break }
    client.use {
     val reader = it.getInputStream().bufferedReader()
     val requestLine = reader.readLine() ?: return@use
     var length = 0
     while (true) {
      val line = reader.readLine() ?: break
      if (line.isEmpty()) break
      if (line.startsWith("Content-Length:", ignoreCase = true)) length = line.substringAfter(':').trim().toInt()
     }
     val body = CharArray(length).also { chars -> var read = 0; while (read < length) { val n = reader.read(chars, read, length - read); if (n < 0) break; read += n } }
     val parts = requestLine.split(' ')
     val method = parts.getOrElse(0) { "GET" }
     val path = parts.getOrElse(1) { "/" }
     requests += if (length > 0) "$method $path ${String(body)}" else "$method $path"
     val response = handler(method, path)
     val bytes = response.body.toByteArray(Charsets.UTF_8)
     val head = StringBuilder("HTTP/1.1 ${response.status} X\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n")
     response.headers.forEach { (k, v) -> head.append("$k: $v\r\n") }
     head.append("\r\n")
     it.getOutputStream().apply { write(head.toString().toByteArray()); write(bytes); flush() }
    }
   }
  }.apply { isDaemon = true }.start()
 }

 /** Fuente remota real conectada a este servidor, sin esperas entre reintentos. */
 fun remote(): DefaultRupiRemoteDataSource {
  val holder = SessionClientHolder()
  holder.set(RupiApi(baseUrl, retryDelaysMs = listOf(1L, 1L)))
  return DefaultRupiRemoteDataSource(holder, kotlinx.coroutines.Dispatchers.Unconfined)
 }

 override fun close() = socket.close()
}
