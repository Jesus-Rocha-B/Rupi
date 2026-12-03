package pe.rupi.mobile

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pe.rupi.mobile.data.remote.RupiJsonMapper
import pe.rupi.mobile.data.remote.SessionClientHolder
import pe.rupi.mobile.data.repository.DefaultAuthRepository
import pe.rupi.mobile.data.repository.DefaultGamificationRepository
import pe.rupi.mobile.ui.viewmodel.GamificationViewModel

/** Lo equipado se lee de `student/accessories/equipped`, como useEquippedAccessories.ts. */
class EquippedAccessoriesTest {

 @get:Rule
 val mainDispatcherRule = MainDispatcherRule()

 @Test
 fun `normaliza claves en minuscula o mayuscula`() {
  assertEquals(
   mapOf("SOMBRERO" to "CHULLO", "FONDO" to "MACHU_PICCHU"),
   RupiJsonMapper.parseEquippedAccessories(JSONObject("""{"sombrero":"CHULLO","VESTIMENTA":null,"FONDO":"MACHU_PICCHU"}"""))
  )
  assertEquals(emptyMap<String, String>(), RupiJsonMapper.parseEquippedAccessories(JSONObject("{}")))
  // La skin del evento viaja con la cuenta: la web y la tabla de aula la leen de la misma clave.
  assertEquals(
   mapOf("SKIN" to "RUPI_INCA"),
   RupiJsonMapper.parseEquippedAccessories(JSONObject("""{"skin":"RUPI_INCA","sombrero":null}"""))
  )
 }

 @Test
 fun `usa el endpoint de equipados`() = runBlocking {
  MiniHttpServer { _, _ -> MiniHttpServer.Response(200, """{"VESTIMENTA":"PONCHO"}""") }.use { server ->
   assertEquals(mapOf("VESTIMENTA" to "PONCHO"), server.remote().getEquippedAccessories())
   assertEquals(listOf("GET /api/v1/student/accessories/equipped"), server.requests)
  }
 }

 @Test
 fun `se relee al abrir el armario y al equipar, y un error conserva lo ultimo`() {
  val remote = FakeRupiRemoteDataSource()
  val vm = GamificationViewModel(DefaultGamificationRepository(remote), DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource()))
  remote.wardrobeItems += pe.rupi.mobile.data.model.AccessoryItem("LAGO", "Lago", "", "FONDO", 0, unlocked = true, equipped = false)
  remote.equippedAccessories = mapOf("SOMBRERO" to "CHULLO")
  vm.loadWardrobe()
  assertEquals(mapOf("SOMBRERO" to "CHULLO"), vm.equipped.value)
  remote.equippedAccessories = mapOf("SOMBRERO" to "CHULLO", "FONDO" to "LAGO")
  vm.equipAccessory("LAGO", true)
  assertEquals(mapOf("SOMBRERO" to "CHULLO", "FONDO" to "LAGO"), vm.equipped.value)
  assertEquals(2, remote.equippedCalls)
  remote.equippedError = java.io.IOException("sin red")
  vm.loadEquipped()
  assertEquals(mapOf("SOMBRERO" to "CHULLO", "FONDO" to "LAGO"), vm.equipped.value)
  vm.clear()
  assertNull(vm.equipped.value)
 }
}
