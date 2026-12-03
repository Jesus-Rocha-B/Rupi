package pe.rupi.mobile

import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pe.rupi.mobile.data.model.LeaderboardPrivacy
import pe.rupi.mobile.data.remote.RupiHttpException
import pe.rupi.mobile.data.remote.SessionClientHolder
import pe.rupi.mobile.data.repository.DefaultAuthRepository
import pe.rupi.mobile.data.repository.DefaultGamificationRepository
import pe.rupi.mobile.ui.state.NoticeTone
import pe.rupi.mobile.ui.viewmodel.GamificationViewModel

/** Tabla del aula con `?sort=XP|RACHA` y privacidad, como leaderboardApi.ts y ClassroomLeaderboardModal.tsx. */
class LeaderboardPrivacyTest {

 @get:Rule
 val mainDispatcherRule = MainDispatcherRule()

 private fun vm(remote: FakeRupiRemoteDataSource) =
  GamificationViewModel(DefaultGamificationRepository(remote), DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource()))

 @Test
 fun `endpoints de orden y privacidad como la web`() = runTest {
  MiniHttpServer { method, path ->
   when {
    path.startsWith("/api/v1/student/leaderboard/privacy") -> MiniHttpServer.Response(200,
     """{"mostrarEnClasificacion":false,"aliasPublico":"chaski_3a","mostrarComo":"NOMBRE"}""")
    else -> MiniHttpServer.Response(200,
     """{"classroomName":"3.° A","myRank":2,"totalStudents":9,"sortBy":"RACHA","entries":[{"rank":1,"displayName":"Ana","aliasPublico":"puma","esUsuarioActual":false,"totalXp":90,"streakDays":5}],"myPrivacy":{"mostrarEnClasificacion":true,"aliasPublico":null,"mostrarComo":"ALIAS"}}""")
   }
  }.use { server ->
   val remote = server.remote()
   val board = remote.getLeaderboard(LeaderboardPrivacy.SORT_STREAK)
   assertEquals("RACHA", board.sortBy)
   assertEquals("puma", board.entries.single().aliasPublico)
   assertEquals(LeaderboardPrivacy(true, null, "ALIAS"), board.myPrivacy)
   remote.getLeaderboard("cualquier cosa")
   assertEquals(LeaderboardPrivacy(false, "chaski_3a", "NOMBRE"), remote.getLeaderboardPrivacy())
   remote.updateLeaderboardPrivacy(LeaderboardPrivacy(false, " chaski_3a ", "NOMBRE"))
   val sent = JSONObject(server.requests.last().substringAfter("privacy "))
   server.requests[server.requests.size - 1] = server.requests.last().substringBefore(" {")
   assertEquals(false, sent.getBoolean("mostrarEnClasificacion"))
   assertEquals("chaski_3a", sent.getString("aliasPublico"))
   assertEquals("NOMBRE", sent.getString("mostrarComo"))
   assertEquals(
    listOf(
     "GET /api/v1/student/leaderboard?sort=RACHA&board=RUPI",
     "GET /api/v1/student/leaderboard?sort=XP&board=RUPI",
     "GET /api/v1/student/leaderboard/privacy",
     "PUT /api/v1/student/leaderboard/privacy"
    ),
    server.requests
   )
  }
 }

 @Test
 fun `cambiar el orden vuelve a pedir la tabla`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val vm = vm(remote)
  vm.loadAchievements()
  vm.setLeaderboardSort(LeaderboardPrivacy.SORT_STREAK)
  assertEquals(listOf("XP", "RACHA"), remote.leaderboardSorts)
  assertEquals("RACHA", vm.achievementsState.value.overview?.leaderboard?.sortBy)
  vm.loadAchievements(force = true)
  assertEquals("RACHA", remote.leaderboardSorts.last())
 }

 @Test
 fun `guardar privacidad valida el seudonimo y recarga la tabla`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val vm = vm(remote)
  vm.loadAchievements()

  vm.saveLeaderboardPrivacy(LeaderboardPrivacy(true, "no vale!", "ALIAS"))
  assertEquals(LeaderboardPrivacy.ALIAS_INVALID, vm.achievementsState.value.privacyMessage?.text)
  assertTrue(remote.privacyUpdates.isEmpty())

  val wanted = LeaderboardPrivacy(false, "condor_4b", "NOMBRE")
  vm.saveLeaderboardPrivacy(wanted)
  assertEquals(listOf(wanted), remote.privacyUpdates)
  val state = vm.achievementsState.value
  assertEquals(LeaderboardPrivacy.SAVED, state.privacyMessage?.text)
  assertEquals(NoticeTone.OK, state.privacyMessage?.tone)
  assertEquals(wanted, state.overview?.leaderboard?.myPrivacy)
  assertEquals(2, remote.leaderboardSorts.size)

  remote.privacyError = RupiHttpException(409, "Conflict")
  vm.saveLeaderboardPrivacy(wanted)
  assertEquals(LeaderboardPrivacy.ALIAS_TAKEN, vm.achievementsState.value.privacyMessage?.text)
  assertFalse(vm.achievementsState.value.privacySaving)
 }
}
