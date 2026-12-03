package pe.rupi.mobile.ui.screens

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.ui.components.ScreenScaffold

/**
 * Piezas visuales de lo que se estudia sin internet (Mochila escolar y resúmenes guardados),
 * con los colores de UnitDownloadPanel.css y VisualSummary.css de la web.
 */
internal object OfflineLook {
 val PANEL = Color.rgb(250, 248, 245)          // #faf8f5
 val SWITCH_BG = Color.rgb(233, 242, 236)      // #e9f2ec
 val SWITCH_LINE = Color.rgb(213, 229, 219)    // #d5e5db
 val SWITCH_TEXT = Color.rgb(58, 92, 72)       // #3a5c48
 val ICON_BG = Color.rgb(244, 250, 246)        // #f4faf6
 val DONE_BG = Color.rgb(232, 245, 236)        // #e8f5ec
 val ERROR = Color.rgb(192, 57, 43)            // #c0392b
 val LIB_LINE = Color.rgb(220, 231, 213)       // #dce7d5
 val LIB_TEXT = Color.rgb(74, 99, 86)          // #4a6356
 val ROW_BG = Color.rgb(247, 250, 245)         // #f7faf5
 val ROW_LINE = Color.rgb(212, 223, 209)       // #d4dfd1
 val LINK_LINE = Color.rgb(26, 81, 112)        // #1a5170
 val LINK_SHADOW = Color.rgb(18, 55, 76)       // #12374c
 val TIP_BG = Color.rgb(255, 248, 235)         // #fff8eb
 val TIP_SHADOW = Color.rgb(240, 195, 86)      // #f0c356
 val TIP_TITLE = Color.rgb(156, 92, 0)         // #9c5c00
 val TIP_TEXT = Color.rgb(99, 67, 22)          // #634316
 val SHEET = Color.rgb(255, 253, 248)          // #fffdf8
 val SHEET_LINE = Color.rgb(183, 203, 178)     // #b7cbb2
 val SHEET_HEAD = Color.rgb(234, 243, 235)     // #eaf3eb
 val REVIEW_TEXT = Color.rgb(52, 86, 68)       // #345644
 val STEP_BG = Color.rgb(242, 248, 241)        // #f2f8f1
 val STEP_LINE = Color.rgb(213, 227, 212)      // #d5e3d4
 val REMEMBER_BG = Color.rgb(255, 241, 199)    // #fff1c7

 /** Botón con volumen sólido que se hunde al tocarlo, con colores propios (como RupiUi.tactile). */
 fun pressable(context: Context, fill: Int, border: Int, shadow: Int, radiusDp: Int = 14, shadowDp: Int = 4): StateListDrawable {
  val r = RupiUi.dp(context, radiusDp).toFloat()
  val depth = RupiUi.dp(context, shadowDp)
  val pressed = RupiUi.dp(context, shadowDp - 1)
  val stroke = RupiUi.dp(context, 2)
  fun layered(top: Int, bottom: Int) = LayerDrawable(arrayOf(
   RupiUi.rounded(shadow, r),
   RupiUi.rounded(fill, r, stroke, border)
  )).apply {
   setLayerInset(0, 0, depth, 0, 0)
   setLayerInset(1, 0, top, 0, bottom)
  }
  return StateListDrawable().apply {
   addState(
    intArrayOf(-android.R.attr.state_enabled),
    LayerDrawable(arrayOf(RupiUi.rounded(Color.rgb(232, 227, 217), r, stroke, RupiUi.LINE))).apply { setLayerInset(0, 0, depth, 0, 0) }
   )
   addState(intArrayOf(android.R.attr.state_pressed), layered(pressed, depth - pressed))
   addState(intArrayOf(), layered(0, depth))
  }
 }

 fun label(context: Context, value: CharSequence, sp: Float, color: Int, font: Typeface): TextView =
  TextView(context).apply {
   text = value
   textSize = sp
   typeface = font
   setTextColor(color)
   setLineSpacing(0f, 1.2f)
  }

 fun heading(view: TextView): TextView = view.apply { if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true }

 /** Ícono dentro de una cajita con borde, como .download-item-icon. */
 fun iconBox(context: Context, iconRes: Int, tint: Int, fill: Int, border: Int, radiusDp: Int = 12): ImageView =
  ImageView(context).apply {
   setImageResource(iconRes)
   setColorFilter(tint)
   background = RupiUi.rounded(fill, RupiUi.dp(context, radiusDp).toFloat(), RupiUi.dp(context, 2), border)
   val pad = RupiUi.dp(context, 10)
   setPadding(pad, pad, pad, pad)
   importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
  }

 /** Numerito redondo de los resúmenes (.visual-number y los pasos de .visual-steps). */
 fun numberBadge(context: Context, number: Int, fill: Int, border: Int, ink: Int, sizeDp: Int): TextView =
  label(context, number.toString(), if (sizeDp >= 40) 16f else 14f, ink, RupiUi.fontTitle(context)).apply {
   gravity = Gravity.CENTER
   includeFontPadding = false
   background = RupiUi.rounded(fill, 999f, RupiUi.dp(context, 2), border)
   importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
  }
}

/** Contenedor con borde verde bosque y sombra sólida que agrupa toda la sección (.unit-downloads). */
internal fun ScreenScaffold.offlinePanel(build: ScreenScaffold.() -> Unit) {
 val context = currentContainer().context
 val box = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  background = LeaderboardLook.solidBox(context, OfflineLook.PANEL, RupiUi.FOREST, RupiUi.FOREST, 24, 5)
  setPadding(dp(14), dp(16), dp(14), dp(22))
 }
 addView(box, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6); bottomMargin = dp(12) })
 into(box, build)
}

/** Cabecera de cuaderno: ícono en caja amarilla, aviso «sin internet», título y descripción. */
internal fun ScreenScaffold.offlinePanelHeader(iconRes: Int, kicker: String, title: String, description: String) {
 val context = currentContainer().context
 val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
 row.addView(ImageView(context).apply {
  setImageResource(iconRes)
  setColorFilter(RupiUi.FOREST)
  background = LeaderboardLook.solidBox(context, RupiUi.SUN, RupiUi.FOREST, RupiUi.FOREST, 16, 3)
  setPadding(dp(12), dp(11), dp(12), dp(14))
  importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
 }, LinearLayout.LayoutParams(dp(52), dp(55)))
 val titles = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
 titles.addView(OfflineLook.label(context, iconLabel(R.drawable.ic_wifi_off, RupiUi.LEAF, kicker, 14), 11.5f, RupiUi.LEAF, RupiUi.fontTitle(context)).apply {
  letterSpacing = 0.04f
 })
 titles.addView(OfflineLook.heading(OfflineLook.label(context, title, 20f, RupiUi.FOREST, RupiUi.fontTitle(context))).apply {
  setPadding(0, dp(2), 0, dp(2))
 })
 titles.addView(OfflineLook.label(context, description, 14f, RupiUi.MUTED, RupiUi.fontBody(context)))
 row.addView(titles, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12) })
 addView(row, LinearLayout.LayoutParams(-1, -2))
}

/** Consejo de Rupi en caja amarilla (.offline-friendly-tip). */
internal fun ScreenScaffold.rupiTip(title: String, message: String) {
 val context = currentContainer().context
 val row = LinearLayout(context).apply {
  orientation = LinearLayout.HORIZONTAL
  gravity = Gravity.CENTER_VERTICAL
  background = LeaderboardLook.solidBox(context, OfflineLook.TIP_BG, RupiUi.SUN, OfflineLook.TIP_SHADOW, 18, 3)
  setPadding(dp(12), dp(12), dp(14), dp(16))
 }
 row.addView(ImageView(context).apply {
  setImageResource(R.drawable.ic_rupi_mascot)
  scaleType = ImageView.ScaleType.FIT_CENTER
  importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
 }, LinearLayout.LayoutParams(dp(56), dp(60)))
 val copy = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
 copy.addView(OfflineLook.label(context, iconLabel(R.drawable.ic_sparkles, OfflineLook.TIP_TITLE, title, 15), 14.5f, OfflineLook.TIP_TITLE, RupiUi.fontExtraBold(context)))
 copy.addView(OfflineLook.label(context, message, 14f, OfflineLook.TIP_TEXT, RupiUi.fontBody(context)).apply { setPadding(0, dp(4), 0, 0) })
 row.addView(copy, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10) })
 addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })
}

/** Texto con un ícono delante (como ScreenScaffold.iconLabel), para vistas fuera del andamiaje. */
internal fun iconText(context: Context, iconRes: Int, tint: Int, label: String, iconDp: Int = 18): CharSequence {
 val drawable = context.getDrawable(iconRes)?.mutate() ?: return label
 drawable.setTint(tint)
 val px = RupiUi.dp(context, iconDp)
 drawable.setBounds(0, 0, px, px)
 val span = object : android.text.style.ImageSpan(drawable) {
  override fun draw(
   canvas: android.graphics.Canvas, text: CharSequence?, start: Int, end: Int,
   x: Float, top: Int, y: Int, bottom: Int, paint: android.graphics.Paint
  ) {
   val icon = this.drawable
   canvas.save()
   canvas.translate(x, top + (bottom - top - icon.bounds.height()) / 2f)
   icon.draw(canvas)
   canvas.restore()
  }
 }
 return android.text.SpannableStringBuilder("  $label").apply {
  setSpan(span, 0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
 }
}
