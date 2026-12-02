package pe.rupi.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.rupi.mobile.ui.components.RupiAvatar

class RupiAvatarTest {
 @Test
 fun `sin accesorios Rupi lleva solo el cuerpo y la cara`() {
  assertEquals(listOf(R.drawable.rupi_base_atras, R.drawable.rupi_base_frente), RupiAvatar.layerIds(emptyMap()))
 }

 @Test
 fun `las capas van en el mismo orden que la web`() {
  val ids = RupiAvatar.layerIds(
   mapOf("FONDO" to "AURA_SOLAR", "VESTIMENTA" to "CAPA_SUPER_RUPI", "SOMBRERO" to "CORONA_INTI")
  )
  assertEquals(
   listOf(
    R.drawable.rupi_acc_aura_solar,
    R.drawable.rupi_acc_capa_atras,
    R.drawable.rupi_base_atras,
    R.drawable.rupi_acc_capa_frente,
    R.drawable.rupi_base_frente,
    R.drawable.rupi_acc_corona
   ),
   ids
  )
 }

 @Test
 fun `la ropa queda debajo de la cara y el sombrero encima`() {
  val ids = RupiAvatar.layerIds(mapOf("VESTIMENTA" to "PONCHO_CUSQUENO", "SOMBRERO" to "CHULLO_ANDINO"))
  assertTrue(ids.indexOf(R.drawable.rupi_acc_poncho) < ids.indexOf(R.drawable.rupi_base_frente))
  assertTrue(ids.indexOf(R.drawable.rupi_acc_chullo) > ids.indexOf(R.drawable.rupi_base_frente))
 }

 @Test
 fun `un codigo desconocido no agrega capas`() {
  assertEquals(2, RupiAvatar.layerIds(mapOf("SOMBRERO" to "NO_EXISTE", "FONDO" to "TAMPOCO")).size)
 }
}
