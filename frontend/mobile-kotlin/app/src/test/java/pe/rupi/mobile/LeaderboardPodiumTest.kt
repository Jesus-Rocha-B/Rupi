package pe.rupi.mobile

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.rupi.mobile.data.remote.RupiJsonMapper
import pe.rupi.mobile.ui.screens.LeaderboardLook

/** Podio de la tabla del aula con el Rupi vestido de cada compañero, como ClassroomLeaderboardModal.tsx. */
class LeaderboardPodiumTest {

 private fun board(json: String) = RupiJsonMapper.parseAchievements(JSONObject(), JSONObject(), JSONObject(json), JSONArray()).leaderboard

 @Test
 fun `lee lo que lleva puesto cada companero`() {
  val entries = board(
   """{"classroomName":"3.° A","myRank":1,"totalStudents":2,"entries":[
    {"rank":1,"displayName":"mateo2026","esUsuarioActual":true,"totalXp":2910,"streakDays":2,
     "equipped":{"sombrero":"CHULLO_ANDINO","vestimenta":"CAPA_SUPER_RUPI","fondo":null}},
    {"rank":2,"displayName":"valen_estrella","esUsuarioActual":false,"totalXp":1950,"streakDays":0}]}"""
  ).entries
  assertEquals(mapOf("SOMBRERO" to "CHULLO_ANDINO", "VESTIMENTA" to "CAPA_SUPER_RUPI"), entries[0].equipped)
  assertTrue(entries[1].equipped.isEmpty())
 }

 @Test
 fun `lee el tablero activo y los roadmaps de comunidad del Top de Logros`() {
  val top = board(
   """{"classroomName":"Retos Matemáticos","activeBoardId":"c517","entries":[],
    "availableBoards":[{"id":"RUPI","label":"Rupi","type":"RUPI"},{"id":"c517","label":"Retos Matemáticos","type":"COMUNIDAD"},{"label":"sin id"}]}"""
  )
  assertEquals("c517", top.activeBoardId)
  assertEquals(false, top.isGlobal)
  assertEquals(listOf("RUPI", "c517"), top.availableBoards.map { it.id })
  assertEquals("COMUNIDAD", top.availableBoards[1].type)
  // Un servidor sin el selector sigue mostrando el top global.
  val old = board("""{"classroomName":"3.° A","entries":[]}""")
  assertTrue(old.isGlobal)
  assertTrue(old.availableBoards.isEmpty())
 }

 @Test
 fun `el primero va al centro del podio y el resto queda para la lista`() {
  val entries = board(
   """{"entries":[${(1..5).joinToString(",") { """{"rank":$it,"displayName":"e$it","totalXp":${100 - it}}""" }}]}"""
  ).entries
  val podium = LeaderboardLook.podiumOrder(entries)
  assertEquals(listOf("e2", "e1", "e3"), podium.map { it.first.displayName })
  assertEquals(listOf(LeaderboardLook.SILVER, LeaderboardLook.GOLD, LeaderboardLook.BRONZE), podium.map { it.second })
  assertEquals(listOf("e1"), LeaderboardLook.podiumOrder(entries.take(1)).map { it.first.displayName })
  assertTrue(LeaderboardLook.describe(entries[0]).startsWith("Puesto 1, e1, 99 puntos"))
 }
}
