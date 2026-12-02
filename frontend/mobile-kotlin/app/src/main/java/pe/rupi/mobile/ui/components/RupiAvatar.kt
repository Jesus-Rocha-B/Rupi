package pe.rupi.mobile.ui.components

import android.content.Context
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import pe.rupi.mobile.R

/**
 * Lo que Rupi lleva puesto, por tipo (SOMBRERO, VESTIMENTA, FONDO -> código del accesorio).
 * El armario del servidor lo llena; el perfil lo dibuja. Se limpia al cerrar sesión.
 */
object EquippedLook {
 var byType: Map<String, String> = emptyMap()
  private set

 fun update(equipped: Map<String, String>) {
  byType = equipped
 }

 fun clear() {
  byType = emptyMap()
 }
}

/**
 * Compone a Rupi con sus accesorios, en el mismo orden de capas que `RupiCharacter.tsx` de la web:
 * fondo, capa (detrás), cuerpo, ropa, cara y plumas, y por último el sombrero.
 */
object RupiAvatar {
 fun layerIds(equipped: Map<String, String>): List<Int> {
  val layers = mutableListOf<Int>()
  when (equipped["FONDO"]) {
   "AURA_SOLAR" -> layers += R.drawable.rupi_acc_aura_solar
   "ESTRELLAS_ANDINAS" -> layers += R.drawable.rupi_acc_estrellas_andinas
  }
  val clothing = equipped["VESTIMENTA"]
  if (clothing == "CAPA_SUPER_RUPI") layers += R.drawable.rupi_acc_capa_atras
  layers += R.drawable.rupi_base_atras
  when (clothing) {
   "PONCHO_CUSQUENO" -> layers += R.drawable.rupi_acc_poncho
   "CAPA_SUPER_RUPI" -> layers += R.drawable.rupi_acc_capa_frente
   "CHALECO_ESCOLAR" -> layers += R.drawable.rupi_acc_chaleco
   "BATA_CIENTIFICA" -> layers += R.drawable.rupi_acc_bata
  }
  layers += R.drawable.rupi_base_frente
  when (equipped["SOMBRERO"]) {
   "CHULLO_ANDINO" -> layers += R.drawable.rupi_acc_chullo
   "BIRRETE_ACADEMICO" -> layers += R.drawable.rupi_acc_birrete
   "CORONA_INTI" -> layers += R.drawable.rupi_acc_corona
   "SOMBRERO_CHALAN" -> layers += R.drawable.rupi_acc_chalan
  }
  return layers
 }

 fun drawable(context: Context, equipped: Map<String, String>): Drawable =
  LayerDrawable(layerIds(equipped).map { context.getDrawable(it)!!.mutate() }.toTypedArray())

 /** Rupi con un solo accesorio, para mostrarlo en la lista del armario. */
 fun preview(context: Context, type: String, code: String): Drawable = drawable(context, mapOf(type to code))

 /**
  * La imagen de Rupi: la skin inca recortada en círculo cuando está equipada; si no, el Rupi
  * clásico con lo que lleve puesto.
  */
 fun image(context: Context, inca: Boolean, equipped: Map<String, String>): ImageView =
  ImageView(context).apply {
   if (inca) {
    setImageResource(R.drawable.inca_skin)
    scaleType = ImageView.ScaleType.CENTER_CROP
    clipToOutline = true
    outlineProvider = object : ViewOutlineProvider() {
     override fun getOutline(view: View, outline: Outline) {
      outline.setOval(0, 0, view.width, view.height)
     }
    }
    contentDescription = "Rupi Inca, skin equipada"
   } else {
    setImageDrawable(drawable(context, equipped))
    scaleType = ImageView.ScaleType.FIT_CENTER
    contentDescription = describe(equipped)
   }
  }

 fun describe(equipped: Map<String, String>): String =
  if (equipped.isEmpty()) "Rupi, sin accesorios" else "Rupi con ${equipped.values.joinToString(", ") { it.lowercase().replace('_', ' ') }}"
}
