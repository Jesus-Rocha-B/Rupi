package pe.rupi.mobile

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import pe.rupi.mobile.data.model.DeepLink
import pe.rupi.mobile.data.model.DeepLinks
import pe.rupi.mobile.data.model.LearningRouteSummary
import pe.rupi.mobile.data.model.RouteNode
import pe.rupi.mobile.data.model.RouteNodeState
import pe.rupi.mobile.data.remote.RupiJsonMapper
import pe.rupi.mobile.data.remote.SessionClientHolder
import java.time.LocalDate

/** Enlaces de la web en la app: mismas reglas que appPaths.ts (feat/slug-rutas). */
class DeepLinksTest {

 @Test
 fun `lee las rutas de la web`() {
  assertEquals(DeepLink.Camino("matematica-3"), DeepLinks.parse("/mi-camino/matematica-3"))
  assertEquals(DeepLink.Camino(""), DeepLinks.parse("/mi-camino"))
  assertEquals(DeepLink.Profile("ana-gomez"), DeepLinks.parse("/perfil/ana-gomez/"))
  assertEquals(DeepLink.DailyChallenge("2-12-2026"), DeepLinks.parse("/reto-diario/2-12-2026"))
  assertEquals(DeepLink.Review("numeros-magicos"), DeepLinks.parse("/repaso/numeros-magicos"))
  assertEquals(DeepLink.Review("número"), DeepLinks.parse("/repaso/n%C3%BAmero"))
  assertEquals(DeepLink.Login, DeepLinks.parse("/login"))
  assertNull(DeepLinks.parse("/login/otra"))
  assertNull(DeepLinks.parse("/mi-camino/r/parada/n"))
  assertNull(DeepLinks.parse("/admin"))
  assertNull(DeepLinks.parse("/"))
 }

 @Test
 fun `solo https del servidor configurado`() {
  val host = "rupi.edu.pe"
  assertEquals(DeepLink.Login, DeepLinks.fromUri("https", "RUPI.edu.pe", "/login", host))
  assertNull(DeepLinks.fromUri("http", host, "/login", host))
  assertNull(DeepLinks.fromUri("https", "otro.pe", "/login", host))
  assertNull(DeepLinks.fromUri("https", host, "/login", ""))
 }

 @Test
 fun `slugs iguales a la web`() {
  assertEquals("ana-gomez-2", DeepLinks.slugifyAlias("Ana Gómez_2"))
  assertEquals("a".repeat(30), DeepLinks.slugifyAlias("a".repeat(40)))
  assertEquals("numeros-magicos", DeepLinks.nodeSlug("Parada 1: Números mágicos", 1))
  assertEquals("parada-4", DeepLinks.nodeSlug("Parada 4", 4))
  val slugs = DeepLinks.buildNodeSlugs(
   listOf(
    RouteNode("b", "Sumas", 2, RouteNodeState.DISPONIBLE),
    RouteNode("a", "Sumas", 1, RouteNodeState.COMPLETADO),
    RouteNode("c", "Parada 3: Sumas", 3, RouteNodeState.BLOQUEADO)
   )
  )
  assertEquals(mapOf("a" to "sumas", "b" to "sumas-2", "c" to "sumas-3"), slugs)
 }

 @Test
 fun `fechas del reto como la web`() {
  assertEquals("2-12-2026", DeepLinks.normalizeChallengeDate("02-12-2026"))
  assertNull(DeepLinks.normalizeChallengeDate("31-2-2026"))
  assertNull(DeepLinks.normalizeChallengeDate("0-1-2026"))
  assertNull(DeepLinks.normalizeChallengeDate("hoy"))
  assertEquals("29-2-2028", DeepLinks.normalizeChallengeDate("29-2-2028"))
  assertEquals("2-12-2026", DeepLinks.challengeDateFromIso("2026-12-02"))
  assertEquals("5-1-2027", DeepLinks.challengeDateFromIso(null, LocalDate.of(2027, 1, 5)))
 }

 @Test
 fun `resuelve la ruta por slug o id entre las ya cargadas`() {
  val routes = listOf(
   LearningRouteSummary("11111111-0000-0000-0000-000000000000", "Matemática 3", slug = "matematica-3"),
   LearningRouteSummary("22222222-0000-0000-0000-000000000000", "Comunicación 3")
  )
  assertEquals(routes[0], DeepLinks.findRoute(routes, "matematica-3"))
  assertEquals(routes[1], DeepLinks.findRoute(routes, "22222222-0000-0000-0000-000000000000"))
  assertNull(DeepLinks.findRoute(routes, "ciencia-3"))
  assertNull(DeepLinks.findRoute(routes, ""))
 }

 @Test
 fun `perfil ajeno solo si se conoce el usuario`() {
  assertTrue(DeepLinks.isForeignProfile("otro", "ana.gomez"))
  assertFalse(DeepLinks.isForeignProfile("ana-gomez", "Ana.Gómez"))
  assertFalse(DeepLinks.isForeignProfile("otro", null))
  assertFalse(DeepLinks.isForeignProfile("", "ana"))
 }

 @Test
 fun `lee slug opcional de las rutas`() {
  val json = JSONObject("""{"items":[{"versionRouteId":"r1","title":"A","slug":"ruta-a"},{"versionRouteId":"r2","title":"B"}]}""")
  val routes = RupiJsonMapper.parseLearningRoutes(json)
  assertEquals("ruta-a", routes[0].slug)
  assertNull(routes[1].slug)
 }

 @Test
 fun `username opcional del servidor o el escrito al ingresar`() = runBlocking {
  var body = """{"role":"ESTUDIANTE","username":"ana.gomez"}"""
  MiniHttpServer { _, _ -> MiniHttpServer.Response(200, body) }.use { server ->
   val holder = SessionClientHolder()
   val remote = pe.rupi.mobile.data.remote.DefaultRupiRemoteDataSource(holder, kotlinx.coroutines.Dispatchers.Unconfined)
   assertEquals("ana.gomez", remote.login(server.baseUrl, "ANA", "x").username)
   body = """{"role":"ESTUDIANTE"}"""
   assertEquals("ana.escrita", remote.login(server.baseUrl, " ana.escrita ", "x").username)
  }
 }
}
