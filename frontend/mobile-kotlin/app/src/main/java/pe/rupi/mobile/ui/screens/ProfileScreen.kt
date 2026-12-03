package pe.rupi.mobile.ui.screens

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.ProfileSummary
import pe.rupi.mobile.ui.components.EquippedLook
import pe.rupi.mobile.ui.components.RupiAvatar
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.state.ProfileUiState

/**
 * Parte dinámica de la pestaña Perfil: identidad escolar y métricas reales del estudiante,
 * las mismas que muestra la web (`/student/dashboard/summary`).
 *
 * Misma familia visual que el panel web: tarjeta hero con banda andina, tarjetas de cuaderno
 * (#fffdf9, borde #e2d7c5, sombra sólida) y cajas de icono de color. La primera vez que se
 * muestra entra con un pequeño movimiento; las actualizaciones posteriores no lo repiten.
 */
fun renderProfileSummary(
 scaffold: ScreenScaffold,
 host: LinearLayout,
 state: ProfileUiState,
 onOpenWardrobe: () -> Unit = {}
) {
 host.removeAllViews()
 scaffold.into(host) {
  val summary = state.summary
  if (summary == null) {
   card {
    text(if (state.isLoading) "Cargando tu perfil…" else "No pudimos cargar tu perfil", 20)
    if (!state.isLoading) muted("Revisa tu conexión y vuelve a abrir esta pestaña.")
   }
   return@into
  }
  val firstTime = host.tag == null
  host.tag = "animado"
  val blocks = listOf(
   buildIdentity(summary, onOpenWardrobe),
   buildPath(summary, firstTime)
  )
  blocks.forEach { addView(it, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }) }
  if (firstTime) blocks.forEachIndexed { i, block -> enter(block, i * 90L) }
 }
}

private fun ScreenScaffold.enter(view: View, delayMs: Long) {
 view.alpha = 0f
 view.translationY = dp(14).toFloat()
 view.animate().alpha(1f).translationY(0f).setStartDelay(delayMs).setDuration(320)
  .setInterpolator(DecelerateInterpolator()).start()
}

internal fun label(context: Context, value: String, sizeSp: Float, color: Int, title: Boolean = false) =
 TextView(context).apply {
  text = value
  textSize = sizeSp
  setTextColor(color)
  typeface = if (title) RupiUi.fontTitle(context) else RupiUi.fontBody(context)
  setLineSpacing(0f, 1.1f)
 }

/** Cancela la animación cuando la vista sale de pantalla (el perfil se redibuja entero). */
internal fun View.cancelOnDetach(animator: android.animation.Animator) {
 addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
  override fun onViewAttachedToWindow(v: View) = Unit
  override fun onViewDetachedFromWindow(v: View) {
   animator.cancel()
   v.removeOnAttachStateChangeListener(this)
  }
 })
}

/** Caja de icono de color, como `.metric-icon-box` de la web. */
internal fun ScreenScaffold.iconBox(context: Context, iconRes: Int, tint: Int, fill: Int, border: Int): View =
 FrameLayout(context).apply {
  background = RupiUi.rounded(fill, dp(12).toFloat(), dp(2), border)
  addView(ImageView(context).apply {
   setImageDrawable(context.getDrawable(iconRes)?.mutate()?.apply { setTint(tint) })
   importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
  }, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
 }

/** Cuenta de 0 al valor final la primera vez; después muestra el número directo. */
private fun countUp(view: TextView, target: Int, animate: Boolean, format: (Int) -> String) {
 if (!animate || target <= 0) {
  view.text = format(target)
  return
 }
 view.text = format(0)
 val animator = ValueAnimator.ofInt(0, target).apply {
  duration = 700
  startDelay = 250
  interpolator = DecelerateInterpolator()
  addUpdateListener { view.text = format(it.animatedValue as Int) }
 }
 view.cancelOnDetach(animator)
 animator.start()
}

/** Banda de tejido andino: rombos con los colores de la marca sobre papel. */
private class AndeanBand(context: Context) : View(context) {
 private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
 private val path = Path()
 private val colors = intArrayOf(RupiUi.ORANGE, RupiUi.SUN, RupiUi.LEAF, RupiUi.SKY)

 override fun onDraw(canvas: Canvas) {
  val h = height.toFloat()
  paint.color = RupiUi.PAPER_DEEP
  canvas.drawRect(0f, 0f, width.toFloat(), h, paint)
  var x = 0f
  var i = 0
  while (x < width) {
   paint.color = colors[i % colors.size]
   path.reset()
   path.moveTo(x + h / 2f, h * 0.12f)
   path.lineTo(x + h * 0.88f, h / 2f)
   path.lineTo(x + h / 2f, h * 0.88f)
   path.lineTo(x + h * 0.12f, h / 2f)
   path.close()
   canvas.drawPath(path, paint)
   x += h
   i++
  }
 }
}

private fun ScreenScaffold.buildIdentity(summary: ProfileSummary, onOpenWardrobe: () -> Unit): LinearLayout {
 val context = currentContainer().context
 val hero = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  addView(label(context, "Mi perfil", 26f, RupiUi.FOREST, title = true))
  setPadding(dp(6), 0, dp(6), 0)
 }
 val top = LinearLayout(context).apply {
  orientation = LinearLayout.HORIZONTAL
  gravity = Gravity.CENTER_VERTICAL
 }
 val copy = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
 copy.addView(label(context, summary.studentName.ifBlank { "Estudiante Rupi" }, 28f, RupiUi.FOREST, title = true))
 if (summary.schoolName.isNotBlank()) {
  copy.addView(label(context, summary.schoolName, 14f, RupiUi.MUTED).apply { setPadding(0, dp(4), 0, 0) })
 }
 if (summary.gradeName.isNotBlank()) {
  copy.addView(label(context, summary.gradeName, 14f, RupiUi.FOREST).apply {
   typeface = RupiUi.fontExtraBold(context)
   background = RupiUi.chip(context, RupiUi.LEAF_SOFT, RupiUi.SOFT_LINE)
   setPadding(dp(12), dp(5), dp(12), dp(5))
  }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(3) })
 }
 top.addView(copy, LinearLayout.LayoutParams(0, -2, 1f))

 // Rupi sobre un sol de maíz, como en la tarima del perfil web.
 val podium = FrameLayout(context)
 podium.addView(View(context).apply {
  background = GradientDrawable().apply {
   shape = GradientDrawable.OVAL
   setColor(Color.rgb(255, 236, 190))
   setStroke(dp(2), RupiUi.SUN)
  }
 }, FrameLayout.LayoutParams(dp(72), dp(72), Gravity.CENTER))
  // Rupi con lo que lleve puesto (accesorios del armario) o con la skin inca si la equipó.
 val inca = IncaSkin.has(context, "equipped")
 podium.addView(
  RupiAvatar.image(context, inca, EquippedLook.byType),
  if (inca) FrameLayout.LayoutParams(dp(66), dp(66), Gravity.CENTER)
  else FrameLayout.LayoutParams(dp(64), dp(68), Gravity.CENTER)
 )
 // La insignia avisa que el avatar se toca para cambiar el vestuario.
 podium.addView(ImageView(context).apply {
  setImageResource(R.drawable.ic_shirt)
  setPadding(dp(4), dp(4), dp(4), dp(4))
  background = RupiUi.rounded(RupiUi.ORANGE, dp(12).toFloat(), dp(2), Color.WHITE)
  importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
 }, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.BOTTOM or Gravity.END))
 podium.isClickable = true
 podium.isFocusable = true
 podium.contentDescription = "Cambiar el vestuario de Rupi"
 podium.setOnClickListener { onOpenWardrobe() }
 top.addView(podium, 0, LinearLayout.LayoutParams(dp(74), dp(74)).apply { rightMargin = dp(10) })
 hero.addView(top)

 hero.addView(AndeanBand(context).apply {
  importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
 }, LinearLayout.LayoutParams(-1, dp(7)).apply { topMargin = dp(6) })
 return hero
}

private fun ScreenScaffold.buildPath(summary: ProfileSummary, animate: Boolean): LinearLayout {
 val context = currentContainer().context
 val percent = summary.completionPercentage.coerceIn(0, 100)
 val card = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  background = RupiUi.card(context)
  setPadding(dp(14), dp(10), dp(14), dp(14))

 }
 val header = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
 header.addView(
  iconBox(context, R.drawable.ic_check, Color.rgb(43, 122, 75), Color.rgb(232, 245, 236), Color.rgb(188, 227, 202)),
  LinearLayout.LayoutParams(dp(32), dp(32))
 )
 header.addView(
  label(context, "Mi camino", 16f, RupiUi.FOREST).apply { typeface = RupiUi.fontExtraBold(context) },
  LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(10) }
 )
 card.addView(header)

 val big = LinearLayout(context).apply { gravity = Gravity.BOTTOM }
 val percentView = label(context, "$percent%", 34f, RupiUi.FOREST, title = true)
 big.addView(percentView)
 big.addView(
  label(context, "${summary.completedLessons} de ${summary.enrolledLessons} lecciones", 15f, RupiUi.FOREST),
  LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(10); bottomMargin = dp(10) }
 )
 card.addView(big, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) })

 // Barra de dos tramos; Rupi viaja sobre ella hasta el avance actual.
 val markerW = dp(30)
 val lane = FrameLayout(context).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
 val track = LinearLayout(context).apply {
  orientation = LinearLayout.HORIZONTAL
  background = RupiUi.rounded(RupiUi.PAPER_DEEP, dp(10).toFloat(), dp(2), RupiUi.LINE)
  setPadding(dp(2), dp(2), dp(2), dp(2))
 }
 val fill = View(context).apply { background = RupiUi.rounded(RupiUi.LEAF, dp(8).toFloat()) }
 val rest = View(context)
 track.addView(fill, LinearLayout.LayoutParams(0, -1, 0.01f))
 track.addView(rest, LinearLayout.LayoutParams(0, -1, 100f))
 lane.addView(track, FrameLayout.LayoutParams(-1, dp(22), Gravity.BOTTOM))
 val marker = ImageView(context).apply {
  setImageResource(R.drawable.ic_rupi_mascot)
  scaleType = ImageView.ScaleType.FIT_CENTER
 }
 lane.addView(marker, FrameLayout.LayoutParams(markerW, dp(32), Gravity.TOP or Gravity.START))
 val progressRow = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
 progressRow.addView(lane, LinearLayout.LayoutParams(0, dp(32), 1f))
 if (summary.lessonsCompletedToday > 0) {
  progressRow.addView(label(context, "+${summary.lessonsCompletedToday} hoy", 14f, RupiUi.FOREST).apply {
   background = RupiUi.chip(context, RupiUi.LEAF_SOFT, RupiUi.SOFT_LINE)
   setPadding(dp(8), dp(3), dp(8), dp(3))
  }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) })
 }
 card.addView(progressRow)

 fun setProgress(p: Float) {
  (fill.layoutParams as LinearLayout.LayoutParams).weight = p.coerceAtLeast(0.01f)
  (rest.layoutParams as LinearLayout.LayoutParams).weight = (100f - p).coerceAtLeast(0.01f)
  track.requestLayout()
  marker.translationX = (lane.width - markerW) * (p / 100f)
 }
 lane.post {
  if (animate && percent > 0) {
   val animator = ValueAnimator.ofFloat(0f, percent.toFloat()).apply {
    duration = 800
    startDelay = 250
    interpolator = DecelerateInterpolator()
    addUpdateListener { setProgress(it.animatedValue as Float) }
   }
   lane.cancelOnDetach(animator)
   setProgress(0f)
   animator.start()
  } else {
   setProgress(percent.toFloat())
  }
 }
 countUp(percentView, percent, animate) { "$it%" }

 val metrics = LinearLayout(context).apply {
  gravity = Gravity.CENTER_VERTICAL
  showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
  dividerDrawable = android.graphics.drawable.GradientDrawable().apply {
   setColor(RupiUi.LINE)
   setSize(dp(1), dp(32))
  }
 }
 fun metric(icon: Int, value: Int, caption: String, tint: Int) {
  val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
  row.addView(iconBox(context, icon, tint, RupiUi.PAPER_DEEP, RupiUi.LINE),
   LinearLayout.LayoutParams(dp(34), dp(34)))
  val copy = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
  copy.addView(label(context, value.toString(), 22f, RupiUi.FOREST, title = true))
  copy.addView(label(context, caption, 14f, RupiUi.FOREST))
  row.addView(copy, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(8) })
  metrics.addView(row, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(6) })
 }
 metric(R.drawable.ic_flame, summary.streakDays, if (summary.streakDays == 1) "día de racha" else "días de racha", RupiUi.ORANGE)
 metric(R.drawable.ic_gem, summary.totalXp, "XP", RupiUi.SUN_DARK)
 card.addView(metrics, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
 return card
}

/** Accesos del perfil como botones táctiles nativos (antes eran imágenes). */
fun renderProfileActions(
 scaffold: ScreenScaffold,
 onOpenNotifications: () -> Unit,
 onOpenSavedSummaries: () -> Unit,
 onOpenCompleted: () -> Unit,
 onLogout: () -> Unit
) {
 val context = scaffold.currentContainer().context
 fun action(text: String, iconRes: Int, kind: RupiUi.Kind, onClick: () -> Unit) {
  val button = Button(context).apply {
   this.text = text
   isAllCaps = false
   gravity = Gravity.START or Gravity.CENTER_VERTICAL
   minHeight = scaffold.dp(48)
   stateListAnimator = null
   typeface = RupiUi.fontExtraBold(context)
   textSize = 15f
   setTextColor(RupiUi.tactileText(kind))
   background = RupiUi.tactile(context, kind, radiusDp = 16)
   val start = context.getDrawable(iconRes)?.mutate()?.apply { setTint(kind.text) }
   val end = context.getDrawable(R.drawable.ic_chevron_right)?.mutate()?.apply { setTint(kind.text) }
   setCompoundDrawablesRelativeWithIntrinsicBounds(start, null, end, null)
   compoundDrawablePadding = scaffold.dp(12)
   setPadding(scaffold.dp(16), scaffold.dp(8), scaffold.dp(14), scaffold.dp(12))
   setOnClickListener { onClick() }
  }
  scaffold.addView(button, LinearLayout.LayoutParams(-1, -2).apply { topMargin = scaffold.dp(5) })
 }
 action("Mis completados", R.drawable.ic_check, RupiUi.Kind.SKY, onOpenCompleted)
 action("Mi ritmo de estudio", R.drawable.ic_book, RupiUi.Kind.LEAF, onOpenNotifications)
 action("Resúmenes sin internet", R.drawable.ic_download, RupiUi.Kind.SUN, onOpenSavedSummaries)
 action("Cerrar sesión escolar", R.drawable.ic_log_out, RupiUi.Kind.QUIET, onLogout)
}

/**
 * Nombre y grado reales del estudiante que inició sesión (vienen del resumen del panel). Los
 * textos de saludo, el tutor y el agrupado de rutas lo usan en vez de valores escritos a mano.
 */
internal object StudentIdentity {
 var schoolName: String? = null
  private set
 var firstName: String? = null
  private set
 var gradeName: String? = null
  private set

 fun update(summary: ProfileSummary?) {
  schoolName = summary?.schoolName
  firstName = summary?.studentName?.trim()?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() }
  gradeName = summary?.gradeName?.takeIf { it.isNotBlank() }
 }

 fun clear() = update(null)

 /** ", Mateo" cuando se conoce el nombre; vacío si todavía no. */
 fun greetingSuffix(): String = firstName?.let { ", $it" } ?: ""

 /** Número del grado ("3" en "3.° de primaria"), para comparar rutas con el grado del estudiante. */
 fun gradeNumber(text: String?): String? = text?.let { Regex("\\d+").find(it)?.value }
}
