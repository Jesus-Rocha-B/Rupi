package pe.rupi.mobile.ui.screens

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.AccessoryItem
import pe.rupi.mobile.ui.components.RupiAvatar
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.state.WardrobeUiState

/** Pestañas del vestuario: la skin completa y los tres tipos de accesorio que ofrece el servidor. */
internal val WARDROBE_TABS = listOf("Skins" to null, "Sombreros" to "SOMBRERO", "Ropa" to "VESTIMENTA", "Fondos" to "FONDO")

/**
 * Vestuario de Rupi, igual que el armario de la web: los accesorios vienen del servidor, se desbloquean
 * al llegar a su XP (no se gastan) y de cada tipo se lleva uno puesto. La skin del evento inca es de este
 * teléfono, por eso vive aparte en la pestaña "Skins".
 */
fun renderWardrobeBody(
 scaffold: ScreenScaffold,
 state: WardrobeUiState,
 tab: Int,
 incaWon: Boolean,
 incaEquipped: Boolean,
 onBack: () -> Unit,
 onTab: (Int) -> Unit,
 onUnlock: (String) -> Unit,
 onEquip: (code: String, equip: Boolean) -> Unit,
 onIncaEquip: (Boolean) -> Unit,
 onRefresh: () -> Unit,
 /** Lo puesto según `accessories/equipped`; si aún no llega se usa lo que marca el armario. */
 equipped: Map<String, String>? = null
) {
 scaffold.rebuildBody(preserveScroll = true) {
  val context = currentContainer().context

  val wardrobe = state.wardrobe
  val worn = equipped ?: wardrobe?.equippedByType.orEmpty()

  heroCard {
   chip("VESTUARIO DE RUPI", RupiUi.LEAF_SOFT, RupiUi.SOFT_LINE, RupiUi.FOREST)
   currentContainer().addView(preview(incaEquipped, worn), LinearLayout.LayoutParams(-1, dp(176)).apply { topMargin = dp(8) })
   text(if (incaEquipped) "Rupi Inca" else "Tu Rupi", 22)
   muted(
    if (wardrobe == null) "Abriendo el armario…"
    else "Tienes ${wardrobe.totalXp} XP. Cada accesorio se desbloquea al llegar a su XP y no se gasta."
   )
  }

  tabsRow(tab, onTab)

  when {
   wardrobe == null && state.isLoading -> card { muted("Un momento, estamos abriendo el armario…") }
   wardrobe == null -> card {
    text("No pudimos abrir el armario", 20)
    muted("Revisa tu conexión e inténtalo otra vez.")
    button("Reintentar", kind = RupiUi.Kind.QUIET) { onRefresh() }
   }
   tab == 0 -> skinCards(incaWon, incaEquipped, onIncaEquip)
   else -> {
    val type = WARDROBE_TABS[tab].second
    val items = wardrobe!!.items.filter { it.type == type }.sortedWith(compareBy({ it.cost }, { it.name }))
    if (items.isEmpty()) card { muted("Todavía no hay nada en esta sección.") }
    items.forEach { item -> itemCard(item, wardrobe.totalXp, state.busyCode, onUnlock, onEquip) }
   }
  }
 }
}

private fun ScreenScaffold.preview(inca: Boolean, worn: Map<String, String>): View {
 val context = currentContainer().context
 val frame = FrameLayout(context)
 frame.addView(View(context).apply {
  background = GradientDrawable().apply {
   shape = GradientDrawable.OVAL
   setColor(Color.rgb(255, 236, 190))
   setStroke(dp(3), RupiUi.SUN)
  }
 }, FrameLayout.LayoutParams(dp(168), dp(168), Gravity.CENTER))
 val size = if (inca) dp(156) else dp(150)
 frame.addView(RupiAvatar.image(context, inca, worn), FrameLayout.LayoutParams(size, if (inca) size else dp(160), Gravity.CENTER))
 return frame
}

private fun ScreenScaffold.tabsRow(selected: Int, onTab: (Int) -> Unit) {
 val context = currentContainer().context
 val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
 WARDROBE_TABS.forEachIndexed { index, (title, _) ->
  val on = index == selected
  row.addView(TextView(context).apply {
   text = title
   gravity = Gravity.CENTER
   textSize = 13f
   typeface = RupiUi.fontExtraBold(context)
   setTextColor(if (on) Color.WHITE else RupiUi.FOREST)
   background = if (on) RupiUi.tactile(context, RupiUi.Kind.LEAF, radiusDp = 14)
   else RupiUi.rounded(RupiUi.CARD_SURFACE, dp(14).toFloat(), dp(2), RupiUi.SOFT_LINE)
   isClickable = true
   isFocusable = true
   contentDescription = if (on) "$title, sección elegida" else "Ver $title"
   setOnClickListener { if (!isBusy && index != selected) onTab(index) }
  }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(3); marginEnd = dp(3) })
 }
 currentContainer().addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12); bottomMargin = dp(4) })
}

private fun ScreenScaffold.thumbnail(view: View): FrameLayout {
 val context = currentContainer().context
 return FrameLayout(context).apply {
  addView(View(context).apply {
   background = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(Color.rgb(255, 236, 190))
    setStroke(dp(2), RupiUi.SUN)
   }
  }, FrameLayout.LayoutParams(dp(68), dp(68), Gravity.CENTER))
  addView(view, FrameLayout.LayoutParams(dp(62), dp(62), Gravity.CENTER))
 }
}

private fun ScreenScaffold.rowWithInfo(thumb: View, title: String, description: String, status: String, statusOn: Boolean) {
 val context = currentContainer().context
 val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
 row.addView(thumb, LinearLayout.LayoutParams(dp(72), dp(72)).apply { marginEnd = dp(12) })
 val info = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
 info.addView(TextView(context).apply {
  text = title
  textSize = 17f
  typeface = RupiUi.fontExtraBold(context)
  setTextColor(RupiUi.FOREST)
 })
 info.addView(TextView(context).apply {
  text = description
  textSize = 13.5f
  typeface = RupiUi.fontBody(context)
  setTextColor(RupiUi.MUTED)
  setLineSpacing(0f, 1.1f)
 })
 info.addView(TextView(context).apply {
  text = status
  textSize = 12.5f
  typeface = RupiUi.fontExtraBold(context)
  setTextColor(if (statusOn) RupiUi.LEAF_DARK else RupiUi.ORANGE_DARK)
  background = RupiUi.chip(context, if (statusOn) RupiUi.LEAF_SOFT else Color.rgb(255, 237, 232), if (statusOn) RupiUi.SOFT_LINE else Color.rgb(252, 203, 192))
  setPadding(dp(10), dp(3), dp(10), dp(3))
 }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(5) })
 row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
 currentContainer().addView(row, LinearLayout.LayoutParams(-1, -2))
}

private fun ScreenScaffold.itemCard(
 item: AccessoryItem,
 xp: Int,
 busyCode: String?,
 onUnlock: (String) -> Unit,
 onEquip: (String, Boolean) -> Unit
) {
 val context = currentContainer().context
 card {
  val status = when {
   item.equipped -> "Puesto ✓"
   item.unlocked -> "Desbloqueado"
   item.cost == 0 -> "Gratis"
   else -> "${item.cost} XP"
  }
  val thumb = thumbnail(ImageView(context).apply {
   setImageDrawable(RupiAvatar.preview(context, item.type, item.code))
   scaleType = ImageView.ScaleType.FIT_CENTER
   importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
  })
  rowWithInfo(thumb, item.name, item.description, status, item.unlocked)
  val busy = busyCode == item.code
  val locked = !item.unlocked
  val missing = item.cost - xp
  when {
   busy -> button("Un momento…", enabled = false, kind = RupiUi.Kind.QUIET) {}
   item.equipped -> button("Quitar", enabled = busyCode == null, kind = RupiUi.Kind.QUIET) { onEquip(item.code, false) }
   !locked -> button("Ponérselo a Rupi", enabled = busyCode == null, kind = RupiUi.Kind.LEAF, iconRes = R.drawable.ic_check) { onEquip(item.code, true) }
   missing > 0 -> button("Te faltan $missing XP", enabled = false, kind = RupiUi.Kind.QUIET) {}
   else -> button("Desbloquear", enabled = busyCode == null, kind = RupiUi.Kind.TANGERINE, iconRes = R.drawable.ic_gem) { onUnlock(item.code) }
  }
 }
}

private fun ScreenScaffold.skinCards(incaWon: Boolean, incaEquipped: Boolean, onIncaEquip: (Boolean) -> Unit) {
 val context = currentContainer().context
 card {
  val thumb = thumbnail(ImageView(context).apply {
   setImageResource(R.drawable.ic_rupi_mascot)
   scaleType = ImageView.ScaleType.FIT_CENTER
   importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
  })
  rowWithInfo(thumb, "Rupi clásico", "Tu Rupi de siempre, con los accesorios que elijas.", if (incaEquipped) "Disponible" else "En uso ✓", true)
  if (incaEquipped) button("Volver a Rupi clásico", kind = RupiUi.Kind.LEAF, iconRes = R.drawable.ic_check) { onIncaEquip(false) }
 }
 card {
  val thumb = thumbnail(RupiAvatar.image(context, true, emptyMap()).apply {
   importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
  })
  rowWithInfo(
   thumb, "Rupi Inca", "Premio de «El reto de los incas».",
   when {
    incaEquipped -> "En uso ✓"
    incaWon -> "Ganada"
    else -> "8 aciertos en el evento"
   },
   incaWon
  )
  when {
   !incaWon -> button("Gánala en el evento", enabled = false, kind = RupiUi.Kind.QUIET) {}
   incaEquipped -> button("Quitar", kind = RupiUi.Kind.QUIET) { onIncaEquip(false) }
   else -> button("Ponérsela a Rupi", kind = RupiUi.Kind.LEAF, iconRes = R.drawable.ic_check) { onIncaEquip(true) }
  }
 }
 muted("Los accesorios viajan con tu cuenta y también se ven en la web. La skin inca se guarda solo en este teléfono.")
}
