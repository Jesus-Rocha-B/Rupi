package pe.rupi.mobile

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import pe.rupi.mobile.data.remote.RupiHttpException

/** El respaldo `student/badges` solo se usa cuando el catálogo no existe (404). */
class BadgesFallbackTest {

 private val earned = """[{"code":"PRIMERA","name":"Primera parada","description":null}]"""

 @Test
 fun `catalogo 404 usa las insignias ganadas`() = runBlocking {
  MiniHttpServer { _, path ->
   if (path.endsWith("/catalog")) MiniHttpServer.Response(404, "{}") else MiniHttpServer.Response(200, earned)
  }.use { server ->
   val badges = server.remote().getBadges()
   assertEquals("Primera parada", badges.single().name)
   assertTrue(badges.single().earned)
   assertEquals(listOf("GET /api/v1/student/badges/catalog", "GET /api/v1/student/badges"), server.requests)
  }
 }

 @Test
 fun `otro error del catalogo se muestra y no se esconde`() = runBlocking {
  MiniHttpServer { _, path ->
   if (path.endsWith("/catalog")) MiniHttpServer.Response(500, "{}") else MiniHttpServer.Response(200, earned)
  }.use { server ->
   val error = runCatching { server.remote().getBadges() }.exceptionOrNull()
   assertTrue(error is RupiHttpException)
   assertEquals(500, (error as RupiHttpException).status)
   assertFalse(server.requests.contains("GET /api/v1/student/badges"))
  }
 }

 @Test
 fun `catalogo con JSON roto tampoco cae en el respaldo`() = runBlocking {
  MiniHttpServer { _, path ->
   if (path.endsWith("/catalog")) MiniHttpServer.Response(200, "no es json") else MiniHttpServer.Response(200, earned)
  }.use { server ->
   assertTrue(runCatching { server.remote().getBadges() }.isFailure)
   assertEquals(listOf("GET /api/v1/student/badges/catalog"), server.requests)
  }
 }
}
