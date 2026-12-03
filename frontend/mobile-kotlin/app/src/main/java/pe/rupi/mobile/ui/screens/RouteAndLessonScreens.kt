package pe.rupi.mobile.ui.screens

import android.content.Context
import android.content.res.ColorStateList
import android.animation.ObjectAnimator
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.graphics.drawable.StateListDrawable
import android.widget.TextView
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.RupiVoice
import pe.rupi.mobile.data.model.ActivityType
import pe.rupi.mobile.data.model.LearningRouteSummary
import pe.rupi.mobile.data.model.LessonBlockType
import pe.rupi.mobile.data.model.RouteNode
import pe.rupi.mobile.data.model.RouteNodeState
import pe.rupi.mobile.data.model.StudyTopic
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.state.LessonUiState
import pe.rupi.mobile.ui.state.NoticeTone
import pe.rupi.mobile.ui.state.RouteDetailUiState

private fun animatePopIn(view: View, celebratory: Boolean = false) {
 view.alpha = 0f
 view.scaleX = if (celebratory) 0.78f else 0.96f
 view.scaleY = if (celebratory) 0.78f else 0.96f
 view.translationY = RupiUi.dp(view.context, if (celebratory) 18 else 8).toFloat()
 view.animate()
  .alpha(1f)
  .scaleX(1f)
  .scaleY(1f)
  .translationY(0f)
  .setDuration(if (celebratory) 520 else 260)
  .setInterpolator(if (celebratory) OvershootInterpolator(1.15f) else DecelerateInterpolator())
  .start()
}

private fun pulseWhenVisible(view: View, scale: Float = 1.06f, durationMs: Long = 850L) {
 val x = ObjectAnimator.ofFloat(view, View.SCALE_X, 1f, scale).apply {
  duration = durationMs
  repeatCount = ObjectAnimator.INFINITE
  repeatMode = ObjectAnimator.REVERSE
 }
 val y = ObjectAnimator.ofFloat(view, View.SCALE_Y, 1f, scale).apply {
  duration = durationMs
  repeatCount = ObjectAnimator.INFINITE
  repeatMode = ObjectAnimator.REVERSE
 }
 val listener = object : View.OnAttachStateChangeListener {
  override fun onViewAttachedToWindow(v: View) { x.start(); y.start() }
  override fun onViewDetachedFromWindow(v: View) { x.cancel(); y.cancel() }
 }
 view.addOnAttachStateChangeListener(listener)
 if (view.isAttachedToWindow) { x.start(); y.start() }
}

private fun floatWhenVisible(view: View, heightDp: Int = 4) {
 val float = ObjectAnimator.ofFloat(
  view,
  View.TRANSLATION_Y,
  0f,
  -RupiUi.dp(view.context, heightDp).toFloat(),
  0f
 ).apply {
  duration = 1700L
  repeatCount = ObjectAnimator.INFINITE
 }
 val listener = object : View.OnAttachStateChangeListener {
  override fun onViewAttachedToWindow(v: View) { float.start() }
  override fun onViewDetachedFromWindow(v: View) { float.cancel() }
 }
 view.addOnAttachStateChangeListener(listener)
 if (view.isAttachedToWindow) float.start()
}

private fun lessonChoiceBackground(context: Context): StateListDrawable {
 val radius = RupiUi.dp(context, 14).toFloat()
 val stroke = RupiUi.dp(context, 2)
 return StateListDrawable().apply {
  addState(
   intArrayOf(android.R.attr.state_checked, -android.R.attr.state_enabled),
   RupiUi.rounded(RupiUi.LEAF_SOFT, radius, stroke, RupiUi.LEAF)
  )
  addState(
   intArrayOf(android.R.attr.state_checked),
   RupiUi.rounded(Color.rgb(255, 242, 190), radius, stroke, RupiUi.GOLD_STROKE)
  )
  addState(
   intArrayOf(-android.R.attr.state_enabled),
   RupiUi.rounded(Color.rgb(250, 248, 242), radius, stroke, RupiUi.LINE)
  )
  addState(intArrayOf(), RupiUi.rounded(Color.WHITE, radius, stroke, RupiUi.LINE))
 }
}

class RoadmapTrailLayout(context: Context) : LinearLayout(context) {
 private val bgDrawable = androidx.core.content.ContextCompat.getDrawable(context, R.drawable.bg_ayacucho_plaza)
 private val overlayPaint = Paint().apply {
  // Mantiene legibles las paradas sin ocultar el paisaje andino de la ruta.
  color = Color.argb(172, 250, 248, 238)
 }

 init {
  orientation = VERTICAL
  setWillNotDraw(false)
  val r = RupiUi.dp(context, 20).toFloat()
  background = GradientDrawable(
   GradientDrawable.Orientation.TOP_BOTTOM,
   intArrayOf(
    Color.rgb(234, 246, 230),
    Color.rgb(244, 250, 240),
    Color.rgb(234, 246, 230)
   )
  ).apply {
   cornerRadius = r
   setStroke(RupiUi.dp(context, 2), Color.rgb(195, 222, 188))
  }
  setPadding(0, RupiUi.dp(context, 20), 0, RupiUi.dp(context, 24))
 }

 override fun onDraw(canvas: Canvas) {
  bgDrawable?.let { d ->
   d.setBounds(0, 0, width, height)
   d.draw(canvas)
   canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), overlayPaint)
  }
  super.onDraw(canvas)
 }

 private val roadShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
  style = Paint.Style.STROKE
  strokeWidth = RupiUi.dp(context, 48).toFloat()
  color = Color.argb(30, 23, 62, 48)
  strokeCap = Paint.Cap.ROUND
  strokeJoin = Paint.Join.ROUND
 }

 private val roadBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
  style = Paint.Style.STROKE
  strokeWidth = RupiUi.dp(context, 40).toFloat()
  color = Color.rgb(169, 192, 130) // Camino verde suave del mapa escolar
  strokeCap = Paint.Cap.ROUND
  strokeJoin = Paint.Join.ROUND
 }

 private val roadSurfacePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
  style = Paint.Style.STROKE
  strokeWidth = RupiUi.dp(context, 33).toFloat()
  color = Color.rgb(255, 246, 218) // Interior de pergamino cálido
  strokeCap = Paint.Cap.ROUND
  strokeJoin = Paint.Join.ROUND
 }

 private val roadDashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
  style = Paint.Style.STROKE
  strokeWidth = RupiUi.dpF(context, 3f)
  color = Color.rgb(132, 163, 96) // Huellas para seguir el recorrido
  strokeCap = Paint.Cap.ROUND
  strokeJoin = Paint.Join.ROUND
  pathEffect = DashPathEffect(
   floatArrayOf(RupiUi.dp(context, 10).toFloat(), RupiUi.dp(context, 8).toFloat()),
   0f
  )
 }

 private val path = Path()

 override fun dispatchDraw(canvas: Canvas) {
  if (childCount >= 2) {
   path.reset()
   val points = mutableListOf<Pair<Float, Float>>()
   for (i in 0 until childCount) {
    val child = getChildAt(i)
    val stoneView = child.findViewWithTag<View>("stone") ?: child
    val cx = child.left + child.width / 2f + stoneView.translationX
    val cy = child.top + stoneView.top + stoneView.height / 2f
    points.add(Pair(cx, cy))
   }

   if (points.isNotEmpty()) {
    path.moveTo(points[0].first, points[0].second)
    for (i in 0 until points.size - 1) {
     val p0 = points[i]
     val p1 = points[i + 1]
     val midY = (p0.second + p1.second) / 2f
     path.cubicTo(p0.first, midY, p1.first, midY, p1.first, p1.second)
    }

    canvas.drawPath(path, roadShadowPaint)
    canvas.drawPath(path, roadBorderPaint)
    canvas.drawPath(path, roadSurfacePaint)
    canvas.drawPath(path, roadDashPaint)
   }
  }
  super.dispatchDraw(canvas)
 }
}

/**
 * Herramientas extra de la ruta (diploma, repaso, descargas…) que se dibujan bajo el resumen del camino.
 * Las decide MainActivity para no atar esta pantalla a cada ViewModel.
 */
typealias RouteExtras = ScreenScaffold.(LearningRouteSummary, pe.rupi.mobile.data.model.RouteDetail) -> Unit

fun renderRouteDetailBody(
 context: Context,
 scaffold: ScreenScaffold,
 state: RouteDetailUiState,
 onBackToTopics: () -> Unit,
 onOpenNode: (LearningRouteSummary, RouteNode) -> Unit,
 onBlockedNode: () -> Unit,
 extras: RouteExtras? = null
) {
 scaffold.rebuildBody(preserveScroll = true) {
  renderRouteDetailContent(
   context = context,
   state = state,
   onOpenNode = onOpenNode,
   onBlockedNode = onBlockedNode,
   extras = extras
  )
 }
}

/** Positions the live caption inside Rupi's illustrated speech bubble. */
private class RoutePlazaBanner(context: Context, message: String) : FrameLayout(context) {
 private val bubble = TextView(context).apply {
  text = message
  gravity = Gravity.CENTER
  typeface = RupiUi.fontExtraBold(context)
  setTextColor(RupiUi.FOREST)
  background = GradientDrawable().apply {
   shape = GradientDrawable.OVAL
   setColor(Color.rgb(194, 242, 194))
  }
  includeFontPadding = false
  maxLines = 2
  androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
   this, 9, 28, 1, android.util.TypedValue.COMPLEX_UNIT_SP
  )
 }

 init {
  addView(ImageView(context).apply {
   setImageResource(R.drawable.route_rupi_plaza)
   scaleType = ImageView.ScaleType.FIT_XY
   importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
  }, LayoutParams(-1, -1))
  addView(bubble)
 }

 override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
  val width = MeasureSpec.getSize(widthMeasureSpec)
  // Coordinates are relative to the 1044 x 549 artwork.
  val scale = width / 1044f
  val params = bubble.layoutParams as LayoutParams
  params.leftMargin = (313 * scale).toInt()
  params.topMargin = (23 * scale).toInt()
  params.width = (371 * scale).toInt()
  params.height = (199 * scale).toInt()
  bubble.setPadding((21 * scale).toInt(), 0, (21 * scale).toInt(), 0)
  super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec((549 * scale).toInt(), MeasureSpec.EXACTLY))
 }
}

fun ScreenScaffold.renderRouteDetailContent(
 context: Context,
 state: RouteDetailUiState,
 onOpenNode: (LearningRouteSummary, RouteNode) -> Unit,
 onBlockedNode: () -> Unit,
 onChangeRoadmap: (() -> Unit)? = null,
 extras: RouteExtras? = null,
 onOpenCalendar: ((LearningRouteSummary) -> Unit)? = null,
 onOpenDownloads: ((LearningRouteSummary) -> Unit)? = null
) {
 val detail = state.detail ?: return
 val route = state.route ?: detail.route
 val summary = detail.route

 if (onChangeRoadmap != null || onOpenCalendar != null) {
  val topRow = LinearLayout(context).apply {
   orientation = LinearLayout.HORIZONTAL
   gravity = Gravity.CENTER_VERTICAL
  }
  fun addCompactTopBtn(label: String, iconRes: Int, hasLeftMargin: Boolean, action: () -> Unit) {
   into(topRow) {
    val btn = button(label, kind = RupiUi.Kind.QUIET, iconRes = iconRes) { action() }.apply {
     textSize = 13f
     maxLines = 1
     ellipsize = android.text.TextUtils.TruncateAt.END
     gravity = Gravity.CENTER
     compoundDrawablePadding = dp(6)
     minimumHeight = dp(50)
     minHeight = dp(50)
     setPadding(dp(8), dp(10), dp(8), dp(10))
    }
    btn.layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
     if (hasLeftMargin) leftMargin = dp(8)
    }
   }
  }
  if (onChangeRoadmap != null) addCompactTopBtn("Cambiar roadmap", R.drawable.ic_compass, false, onChangeRoadmap)
  if (onOpenCalendar != null) addCompactTopBtn("Calendario", R.drawable.ic_clock, onChangeRoadmap != null) { onOpenCalendar(route) }
  addView(topRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
 }

  val nextStop = (detail.unitGroups.flatMap { it.nodes } + detail.ungroupedNodes)
      .firstOrNull { it.state != RouteNodeState.COMPLETADO && it.state != RouteNodeState.BLOQUEADO }
  // Resumen de ruta con materialidad de cuaderno, el avance real y la mascota original.
  val unitBanner = LinearLayout(context).apply {
   orientation = LinearLayout.VERTICAL
   background = RupiUi.rounded(Color.rgb(255, 251, 242), dp(20).toFloat(), dp(2), RupiUi.GOLD_STROKE)
   setPadding(dp(14), dp(12), dp(14), dp(14))
   elevation = dp(3).toFloat()
  }
  val areaGrade = listOf(summary.areaName, summary.gradeName).filter { it.isNotBlank() }.joinToString(" · ")
  val headingCopy = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
  headingCopy.addView(TextView(context).apply {
   text = summary.areaName.ifBlank { areaGrade.ifBlank { "Camino de aprendizaje" } }.uppercase()
   typeface = RupiUi.fontExtraBold(context)
   textSize = 10.5f
   setTextColor(RupiUi.SUN_DARK)
   maxLines = 1
   ellipsize = android.text.TextUtils.TruncateAt.END
   background = RupiUi.rounded(Color.rgb(255, 246, 218), dp(10).toFloat(), dp(1), RupiUi.SUN)
   setPadding(dp(8), dp(4), dp(8), dp(4))
  })
  headingCopy.addView(TextView(context).apply {
   text = summary.title
   typeface = RupiUi.fontTitle(context)
   textSize = 19f
   setTextColor(RupiUi.FOREST)
   maxLines = 3
   ellipsize = android.text.TextUtils.TruncateAt.END
   setLineSpacing(0f, 1.08f)
   setPadding(0, dp(6), dp(4), dp(4))
  })
  unitBanner.addView(headingCopy)
  val message = when {
   nextStop != null -> "¡Vamos por la\nparada ${nextStop.sequence}!"
   summary.totalNodes > 0 && summary.completedNodes >= summary.totalNodes -> "¡Ruta\ncompletada!"
   else -> "¡Explora\ntu ruta!"
  }
  unitBanner.addView(RoutePlazaBanner(context, message), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
  val bar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
   max = summary.totalNodes.coerceAtLeast(1)
   progress = summary.completedNodes
   progressTintList = ColorStateList.valueOf(RupiUi.LEAF)
   progressBackgroundTintList = ColorStateList.valueOf(RupiUi.PAPER_DEEP)
   importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
  }
  unitBanner.addView(bar, LinearLayout.LayoutParams(-1, dp(10)).apply { topMargin = dp(8); bottomMargin = dp(5) })
  val pct = if (summary.totalNodes > 0) ((summary.completedNodes.toFloat() / summary.totalNodes) * 100).toInt() else 0
  val progressCopy = LinearLayout(context).apply {
   orientation = LinearLayout.HORIZONTAL
   gravity = Gravity.CENTER_VERTICAL
  }
  progressCopy.addView(TextView(context).apply {
   text = "${summary.completedNodes} de ${summary.totalNodes} paradas completadas"
   typeface = RupiUi.fontBold(context)
   textSize = 12f
   setTextColor(RupiUi.MUTED)
  }, LinearLayout.LayoutParams(0, -2, 1f))
  progressCopy.addView(TextView(context).apply {
   text = "$pct%"
   typeface = RupiUi.fontExtraBold(context)
   textSize = 12f
   setTextColor(RupiUi.LEAF_DARK)
   background = RupiUi.rounded(RupiUi.LEAF_SOFT, dp(12).toFloat(), dp(1), RupiUi.SOFT_LINE)
   setPadding(dp(9), dp(4), dp(9), dp(4))
  })
  unitBanner.addView(progressCopy)
  addView(unitBanner, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
  extras?.invoke(this, route, detail)

  // Sendero continuo y nodos en fondo paisajístico andino (RoadmapTrailLayout)
  val trailLayout = RoadmapTrailLayout(context)

  var activeFound = false
  var overallIndex = 0

  detail.unitGroups.forEach { group ->
   group.nodes.forEach { node ->
    val isActive = !activeFound && node.state != RouteNodeState.COMPLETADO && node.state != RouteNodeState.BLOQUEADO
    if (isActive) activeFound = true
    renderWindingStopNode(context, this, trailLayout, route, node, overallIndex, isActive, onOpenNode, onBlockedNode)
    overallIndex++
   }
  }
  if (detail.ungroupedNodes.isNotEmpty()) {
   detail.ungroupedNodes.forEach { node ->
    val isActive = !activeFound && node.state != RouteNodeState.COMPLETADO && node.state != RouteNodeState.BLOQUEADO
    if (isActive) activeFound = true
    renderWindingStopNode(context, this, trailLayout, route, node, overallIndex, isActive, onOpenNode, onBlockedNode)
    overallIndex++
   }
  }

  addView(trailLayout, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })
  if (onOpenDownloads != null) {
   val dlBtn = button("Descargar para estudiar sin internet", kind = RupiUi.Kind.QUIET, iconRes = R.drawable.ic_download) {
    onOpenDownloads(route)
   }.apply {
    textSize = 13f
    minimumHeight = dp(46)
    minHeight = dp(46)
    setPadding(dp(14), dp(9), dp(14), dp(9))
   }
   dlBtn.layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
    gravity = Gravity.CENTER_HORIZONTAL
    bottomMargin = dp(20)
   }
  }
}

private fun renderWindingStopNode(
 context: Context,
 scaffold: ScreenScaffold,
 parentContainer: LinearLayout,
 route: LearningRouteSummary,
 node: RouteNode,
 index: Int,
 isActive: Boolean,
 onOpenNode: (LearningRouteSummary, RouteNode) -> Unit,
 onBlockedNode: () -> Unit
) {
 val dp = { n: Int -> scaffold.dp(n) }
 val completed = node.state == RouteNodeState.COMPLETADO
 val locked = node.state == RouteNodeState.BLOQUEADO

 val stopWrapper = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  gravity = Gravity.CENTER_HORIZONTAL
  setPadding(0, dp(12), 0, dp(16))
  minimumHeight = dp(48)
  isClickable = true
  isFocusable = true
  contentDescription = "Parada ${node.sequence}: ${node.title}. ${node.state.label}"
  setOnClickListener {
   if (locked) onBlockedNode() else onOpenNode(route, node)
  }
 }

 // Ondulación suave y orgánica que mantiene los elementos perfectamente dentro de la pantalla
 val offsetPattern = intArrayOf(0, 44, 22, -22, -44, -22)
 val shiftX = dp(offsetPattern[index % offsetPattern.size])

 if (isActive) {
  val startBubble = TextView(context).apply {
   text = "SIGUIENTE PARADA"
   typeface = RupiUi.fontExtraBold(context)
   textSize = 11.5f
   setTextColor(RupiUi.FOREST)
   background = RupiUi.rounded(RupiUi.SUN, dp(12).toFloat(), dp(1), RupiUi.GOLD_STROKE)
   setPadding(dp(12), dp(5), dp(12), dp(5))
   gravity = Gravity.CENTER
   translationX = shiftX.toFloat()
  }
  android.animation.ObjectAnimator.ofFloat(startBubble, "translationY", 0f, -dp(5).toFloat(), 0f).apply {
   duration = 1000
   repeatCount = android.animation.ValueAnimator.INFINITE
   repeatMode = android.animation.ValueAnimator.REVERSE
   start()
  }
  stopWrapper.addView(startBubble, LinearLayout.LayoutParams(-2, -2).apply {
   bottomMargin = dp(6)
  })
 }

 val stoneRow = LinearLayout(context).apply {
  tag = "stone"
  orientation = LinearLayout.HORIZONTAL
  gravity = Gravity.CENTER
  translationX = shiftX.toFloat()
 }

 val stoneFrame = android.widget.FrameLayout(context).apply {
  background = RupiUi.routeNodeCircle(context, completed = completed, locked = locked)
  val nodeSize = if (isActive) 80 else if (completed) 68 else 64
  minimumWidth = dp(nodeSize)
  minimumHeight = dp(nodeSize)
  setPadding(dp(3), dp(2), dp(3), dp(7))
  importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
 }
 if (isActive) {
  val rupiView = pe.rupi.mobile.ui.components.RupiAvatar.image(
   context,
   inca = IncaSkin.has(context, "equipped"),
   equipped = pe.rupi.mobile.ui.components.EquippedLook.byType
  ).apply {
   importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
  }
  stoneFrame.addView(rupiView, android.widget.FrameLayout.LayoutParams(dp(56), dp(56), Gravity.CENTER))
  val seqBadge = TextView(context).apply {
   text = node.sequence.toString()
   typeface = RupiUi.fontExtraBold(context)
   textSize = 11f
   setTextColor(RupiUi.FOREST)
   gravity = Gravity.CENTER
   background = RupiUi.rounded(Color.WHITE, dp(10).toFloat(), dp(1), RupiUi.GOLD_STROKE)
   minimumWidth = dp(20)
   minimumHeight = dp(20)
   setPadding(dp(4), 0, dp(4), 0)
  }
  stoneFrame.addView(seqBadge, android.widget.FrameLayout.LayoutParams(-2, dp(20), Gravity.BOTTOM or Gravity.END))
 } else {
  val stoneIcon = ImageView(context).apply {
   val iconRes = when {
    completed -> R.drawable.ic_check
    locked -> R.drawable.ic_lock
    else -> R.drawable.ic_star
   }
   setImageResource(iconRes)
   val d = drawable.mutate()
   d.setTint(if (completed) Color.WHITE else if (locked) RupiUi.MUTED else RupiUi.FOREST)
   setImageDrawable(d)
   importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
  }
  stoneFrame.addView(stoneIcon, android.widget.FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER))
 }
 val nodeSize = if (isActive) 80 else if (completed) 68 else 64
 stoneRow.addView(stoneFrame, LinearLayout.LayoutParams(dp(nodeSize), dp(nodeSize + 4)))

 if (node.sequence % 4 == 0) {
  val chestIcon = ImageView(context).apply {
   setImageResource(R.drawable.ic_chest)
   val d = drawable.mutate()
   d.setTint(RupiUi.SUN_DARK)
   setImageDrawable(d)
   importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
  }
  stoneRow.addView(chestIcon, LinearLayout.LayoutParams(dp(36), dp(36)).apply { leftMargin = dp(6) })
 }

 stopWrapper.addView(stoneRow, LinearLayout.LayoutParams(-1, -2))

 // Tarjeta blanca nítida y legible con sombra suave para el título de la parada
 val titleBadge = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  gravity = Gravity.CENTER_HORIZONTAL
  translationX = shiftX.toFloat()
  background = RupiUi.rounded(
   when { locked -> RupiUi.PAPER_DEEP; isActive -> Color.rgb(255, 246, 218); else -> Color.WHITE },
   dp(14).toFloat(),
   dp(if (isActive) 2 else 1),
   when { locked -> RupiUi.LINE; isActive -> RupiUi.GOLD_STROKE; else -> RupiUi.SOFT_LINE }
  )
  minimumHeight = dp(44)
  setPadding(dp(14), dp(7), dp(14), dp(7))
  elevation = dp(if (isActive) 3 else 1).toFloat()
 }

 val labelView = TextView(context).apply {
  text = "${node.sequence}. ${node.title}"
  typeface = RupiUi.fontExtraBold(context)
  textSize = 12.5f
  setTextColor(if (locked) RupiUi.MUTED else if (isActive) RupiUi.SUN_DARK else RupiUi.FOREST)
  gravity = Gravity.CENTER_HORIZONTAL
  maxLines = 2
  ellipsize = android.text.TextUtils.TruncateAt.END
 }
 titleBadge.addView(labelView)

 val stateView = TextView(context).apply {
  val mins = if (node.estimatedMinutes > 0) "${node.estimatedMinutes} min · " else ""
  text = "$mins${node.state.label}"
  typeface = RupiUi.fontBody(context)
  textSize = 11f
  setTextColor(if (completed) RupiUi.LEAF_DARK else RupiUi.MUTED)
  gravity = Gravity.CENTER_HORIZONTAL
  setPadding(0, dp(1), 0, 0)
 }
 titleBadge.addView(stateView)

 val badgeParams = LinearLayout.LayoutParams(-2, -2).apply {
  topMargin = dp(6)
 }
 stopWrapper.addView(titleBadge, badgeParams)

 parentContainer.addView(stopWrapper, LinearLayout.LayoutParams(-1, -2))
}

fun renderLessonBody(
	context: Context,
	scaffold: ScreenScaffold,
	state: LessonUiState,
	stepIndex: Int = 0,
	onStepChange: (Int) -> Unit = {},
	onBackToRoute: (LearningRouteSummary) -> Unit,
	onOpenExternalLink: (String) -> Unit,
	onSubmitAnswer: (activityId: String, questionId: String, optionId: String) -> Unit,
	onCompleteNode: () -> Unit,
	onOpenNextNode: (LearningRouteSummary, RouteNode) -> Unit,
	onOpenAiPractice: (StudyTopic) -> Unit,
	onOpenFlashcards: (StudyTopic) -> Unit,
	onOpenVisualSummary: (StudyTopic) -> Unit,
	onOpenDiploma: (LearningRouteSummary) -> Unit = {},
	onOpenReinforcement: (LearningRouteSummary, RouteNode) -> Unit = { _, _ -> }
) {
	val route = state.route ?: return
	val node = state.node ?: return
	val dp = { n: Int -> scaffold.dp(n) }

	scaffold.rebuildBody(preserveScroll = false) {
		val lesson = state.lesson ?: return@rebuildBody

		val totalQ = lesson.questions.size
		val answeredQ = lesson.questions.count { state.answers.containsKey(it.id) }
		val videoBlocks = lesson.blocks.filter { it.type == LessonBlockType.VIDEO && it.resourceUrl != null }
		val hasVideo = videoBlocks.isNotEmpty()
		val otherBlocks = lesson.blocks.filterNot { it.type == LessonBlockType.VIDEO && it.resourceUrl != null }

		// Pasos del flujo: Intro (0), [Video (1)], Preguntas (0..totalQ-1), Final
		val videoStepIdx = if (hasVideo) 1 else -1
		val firstQuestionStepIdx = if (hasVideo) 2 else 1
		val finalStepIdx = firstQuestionStepIdx + totalQ
		val totalWizardSteps = finalStepIdx + 1
		val activeStep = if (state.completionResult != null) {
			finalStepIdx
		} else {
			stepIndex.coerceIn(0, finalStepIdx)
		}

		val lessonSearchText = listOf(route.title, route.areaName, node.title, lesson.title)
			.joinToString(" ").lowercase()
		val isHeatMaterialsLesson = lessonSearchText.contains("calor") &&
			(lessonSearchText.contains("conductor") || lessonSearchText.contains("aislante"))

		// Indicador compacto en una línea: solo el chip verde "PASO X DE Y"
		if (activeStep < finalStepIdx) {
			val stepLabel = TextView(context).apply {
				text = "PASO ${activeStep + 1} DE $totalWizardSteps"
				typeface = RupiUi.fontExtraBold(context)
				textSize = 12f
				gravity = Gravity.CENTER
				setTextColor(RupiUi.FOREST)
				background = RupiUi.rounded(RupiUi.LEAF_SOFT, dp(20).toFloat(), dp(1), RupiUi.SOFT_LINE)
				setPadding(dp(14), dp(4), dp(14), dp(4))
			}
			addView(stepLabel, LinearLayout.LayoutParams(-2, -2).apply {
				gravity = Gravity.CENTER_HORIZONTAL
				bottomMargin = dp(8)
			})
		}

		when {
			// PANTALLA 1: De qué trata la lección
			activeStep == 0 -> {
				val plainBlocks = otherBlocks.filter { it.resourceUrl == null && it.type != LessonBlockType.ADJUNTO }
				val introduction = lesson.instructions?.trim()?.takeIf { it.isNotEmpty() }
					?: plainBlocks.firstNotNullOfOrNull { it.text?.trim()?.takeIf(String::isNotEmpty) }
					?: "Vamos a explorar «${node.title}»."
				// When the same introduction also arrives as a text block, present it only once.
				val remainingBlocks = otherBlocks.filterNot { it in plainBlocks && it.text?.trim() == introduction }
				val sentences = java.text.BreakIterator.getSentenceInstance(java.util.Locale.forLanguageTag("es-PE"))
				sentences.setText(introduction)
				val lastSentence = sentences.preceding(introduction.length)
				val splitIntro = lastSentence > 0 && remainingBlocks.none { !it.text.isNullOrBlank() }
				val introText = if (splitIntro) introduction.substring(0, lastSentence).trim() else introduction
				val prompt = if (splitIntro) introduction.substring(lastSentence).trim() else null
				val introCard = stickerCard(fill = Color.rgb(255, 250, 243)) {
					routeCover(node.title, route.areaName, route.title)
					val guideRow = LinearLayout(context).apply {
						orientation = LinearLayout.HORIZONTAL
						gravity = Gravity.CENTER_VERTICAL
						setPadding(0, dp(2), 0, dp(6))
					}
					val guideMascot = ImageView(context).apply {
						setImageResource(R.drawable.rupi_classmate)
						scaleType = ImageView.ScaleType.FIT_CENTER
						contentDescription = "Rupi estudiante con mochila y cuaderno"
					}
					guideRow.addView(guideMascot, LinearLayout.LayoutParams(dp((context.resources.configuration.screenWidthDp / 4).coerceIn(68, 126)), dp(142)).apply {
						rightMargin = dp(8)
					})
					floatWhenVisible(guideMascot, 3)
					val guideBubble = LinearLayout(context).apply {
						orientation = LinearLayout.VERTICAL
						gravity = Gravity.CENTER_VERTICAL
						background = RupiUi.rounded(Color.rgb(210, 246, 212), dp(18).toFloat())
						setPadding(dp(12), dp(8), dp(12), dp(10))
					}
					guideBubble.addView(TextView(context).apply {
						text = "¿De qué trata esta parada?"
						typeface = RupiUi.fontExtraBold(context)
						textSize = 18f
						setTextColor(RupiUi.FOREST)
					})
					guideBubble.addView(TextView(context).apply {
						text = introText
						typeface = RupiUi.fontBody(context)
						textSize = 16f
						setTextColor(RupiUi.INK)
						setPadding(0, dp(3), 0, 0)
					})
					guideRow.addView(guideBubble, LinearLayout.LayoutParams(0, -2, 1f))
					addView(guideRow, LinearLayout.LayoutParams(-1, -2))

					listen("la lección", kind = RupiUi.Kind.TANGERINE) {
						(listOf(lesson.title) +
							listOfNotNull(introText, prompt) +
							remainingBlocks.mapNotNull { it.text }).distinct().joinToString("\n")
					}
				}
				animatePopIn(introCard)

				prompt?.let { instruction ->
					stickerCard(fill = Color.rgb(255, 247, 210)) {
						addView(label(context, instruction, 18f, RupiUi.FOREST, true))
					}
				}

				remainingBlocks.forEach { block ->
					val link = block.resourceUrl
					val body = block.text
					when {
						link != null || block.type == LessonBlockType.ADJUNTO -> card {
							chip("Material del profesor", Color.rgb(255, 248, 230), RupiUi.SUN, Color.rgb(107, 71, 5))
							text(body ?: "Material de clase", 18)
							block.accessibleText?.let { muted(it) }
							if (link != null) button("Abrir material", kind = RupiUi.Kind.QUIET) { onOpenExternalLink(link) }
						}
						block.type == LessonBlockType.DESTACADO && body != null -> feedback(body, NoticeTone.INFO)
						body != null -> stickerCard(fill = Color.rgb(255, 247, 210)) { body.split("\n\n").forEach { text(it, 17) } }
					}
				}

				button("Siguiente", kind = RupiUi.Kind.LEAF, iconRes = R.drawable.ic_chevron_right) {
					onStepChange(1)
				}
			}

			// PANTALLA 2: Video de la lección (YouTube)
			hasVideo && activeStep == videoStepIdx -> {
				val block = videoBlocks.first()
				val link = block.resourceUrl!!
				stickerCard(fill = Color.rgb(255, 251, 240)) {
					val videoHeading = LinearLayout(context).apply {
						orientation = LinearLayout.HORIZONTAL
						gravity = Gravity.CENTER
						setPadding(0, dp(2), 0, dp(8))
					}
					listOf(true, false, true).forEachIndexed { index, _ ->
						if (index == 1) {
							videoHeading.addView(TextView(context).apply {
								text = "Video de la lección"
								typeface = RupiUi.fontTitle(context)
								textSize = 21f
								gravity = Gravity.CENTER
								setTextColor(RupiUi.FOREST)
							}, LinearLayout.LayoutParams(0, -2, 1f))
						} else {
							videoHeading.addView(ImageView(context).apply {
								setImageResource(R.drawable.ic_star)
								setColorFilter(RupiUi.SUN)
								scaleType = ImageView.ScaleType.FIT_CENTER
							}, LinearLayout.LayoutParams(dp(18), dp(18)).apply {
								if (index == 0) rightMargin = dp(8) else leftMargin = dp(8)
							})
						}
					}
					addView(videoHeading, LinearLayout.LayoutParams(-1, -2))
					val videoCaption = if (isHeatMaterialsLesson) {
						"Descubre qué materiales dejan pasar el calor."
					} else {
						"Mira el video para descubrir el tema de esta parada."
					}
					muted(videoCaption)

					val preview = FrameLayout(context).apply {
						background = RupiUi.rounded(RupiUi.LEAF_SOFT, dp(18).toFloat(), dp(2), RupiUi.LEAF)
						clipToOutline = true
						minimumHeight = dp(164)
						contentDescription = block.accessibleText
					}
					preview.addView(ImageView(context).apply {
						setImageResource(if (isHeatMaterialsLesson) R.drawable.video_heat_materials else R.drawable.bg_andean_scene)
						scaleType = ImageView.ScaleType.CENTER_CROP
						alpha = 1f
						importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
					}, FrameLayout.LayoutParams(-1, -1))
					val playBadge = FrameLayout(context).apply {
						background = RupiUi.rounded(RupiUi.LEAF, dp(50).toFloat(), dp(3), Color.WHITE)
						elevation = dp(3).toFloat()
						isClickable = true
						isFocusable = true
						contentDescription = "Reproducir video de la lección"
						setOnClickListener { onOpenExternalLink(link) }
						addView(ImageView(context).apply {
							setImageResource(R.drawable.ic_play)
							setColorFilter(Color.WHITE)
							scaleType = ImageView.ScaleType.FIT_CENTER
						}, FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER))
					}
					preview.addView(playBadge, FrameLayout.LayoutParams(dp(68), dp(68), Gravity.CENTER))
					pulseWhenVisible(playBadge, 1.08f, 900L)
					addView(preview, LinearLayout.LayoutParams(-1, dp(174)).apply {
						topMargin = dp(6)
						bottomMargin = dp(4)
					})
					val videoButton = button(
						"Ver el video",
						kind = RupiUi.Kind.TANGERINE,
						iconRes = R.drawable.ic_play,
						radiusDp = 18
					) { onOpenExternalLink(link) }
					pulseWhenVisible(videoButton, 1.018f, 1150L)
					if (totalQ > 0) {
						val afterVideo = LinearLayout(context).apply {
							orientation = LinearLayout.HORIZONTAL
							gravity = Gravity.CENTER
							background = RupiUi.rounded(RupiUi.LEAF_SOFT, dp(24).toFloat())
							setPadding(dp(12), dp(8), dp(12), dp(8))
						}
						afterVideo.addView(ImageView(context).apply {
							setImageResource(R.drawable.ic_message_circle)
							setColorFilter(RupiUi.LEAF_DARK)
						}, LinearLayout.LayoutParams(dp(19), dp(19)).apply { rightMargin = dp(8) })
						afterVideo.addView(TextView(context).apply {
							text = "Después, responde las preguntas."
							typeface = RupiUi.fontBold(context)
							textSize = 14f
							setTextColor(RupiUi.LEAF_DARK)
						})
						addView(afterVideo, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
					}
				}

				val videoNavRow = LinearLayout(context).apply {
					orientation = LinearLayout.HORIZONTAL
					gravity = Gravity.CENTER_VERTICAL
				}
				into(videoNavRow) {
					val backBtn = button("Volver", kind = RupiUi.Kind.QUIET, iconRes = R.drawable.ic_arrow_left) {
						onStepChange(0)
					}
					(backBtn.layoutParams as? LinearLayout.LayoutParams)?.apply {
						width = 0
						weight = 1f
						rightMargin = dp(8)
					}
					val nextBtn = button("Siguiente", kind = RupiUi.Kind.LEAF, iconRes = R.drawable.ic_chevron_right) {
						if (totalQ == 0 && lesson.state != "COMPLETADO" && node.state != RouteNodeState.COMPLETADO) {
							onCompleteNode()
						}
						onStepChange(activeStep + 1)
					}
					(nextBtn.layoutParams as? LinearLayout.LayoutParams)?.apply {
						width = 0
						weight = 1f
					}
				}
				currentContainer().addView(videoNavRow, LinearLayout.LayoutParams(-1, -2).apply {
					topMargin = dp(6)
				})
			}

			// PANTALLAS 3..K: Una pantalla por cada pregunta
			activeStep in firstQuestionStepIdx until finalStepIdx -> {
				val qIndex = activeStep - firstQuestionStepIdx
				val q = lesson.questions[qIndex]
				val answer = state.answers[q.id]
				val solved = answer?.isCorrect == true
				stickerCard(fill = Color.WHITE) {
					val qHeaderRow = LinearLayout(context).apply {
						orientation = LinearLayout.HORIZONTAL
						gravity = Gravity.CENTER_VERTICAL
					}
					val qChip = TextView(context).apply {
						text = "PREGUNTA ${qIndex + 1} DE $totalQ"
						typeface = RupiUi.fontExtraBold(context)
						textSize = 11.5f
						setTextColor(RupiUi.SKY_DARK)
						background = RupiUi.rounded(Color.rgb(222, 242, 252), dp(14).toFloat())
						setPadding(dp(10), dp(4), dp(10), dp(4))
					}
					qHeaderRow.addView(qChip, LinearLayout.LayoutParams(-2, -2))
					qHeaderRow.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
					val audioIcon = ImageView(context).apply {
						setImageResource(R.drawable.ic_volume_2)
						drawable?.mutate()?.setTint(RupiUi.SUN_DARK)
						scaleType = ImageView.ScaleType.CENTER_INSIDE
						background = RupiUi.rounded(Color.rgb(255, 248, 225), dp(12).toFloat(), dp(1), RupiUi.GOLD_STROKE)
						setPadding(dp(8), dp(8), dp(8), dp(8))
						isClickable = true
						isFocusable = true
						contentDescription = "Escuchar la pregunta ${qIndex + 1}"
						setOnClickListener { speak { RupiVoice.question(q.statement, q.options.map { it.text }) } }
					}
					qHeaderRow.addView(audioIcon, LinearLayout.LayoutParams(dp(48), dp(48)))
					addView(qHeaderRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(4) })
					addView(label(context, q.statement, 18f, RupiUi.INK, true).apply {
						background = RupiUi.rounded(Color.rgb(240, 248, 252), dp(14).toFloat())
						setPadding(dp(12), dp(10), dp(12), dp(10))
					}, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
					val group = RadioGroup(context)
					val ids = mutableMapOf<Int, String>()
					q.options.forEachIndexed { j, option ->
						val submitted = answer?.selectedOptionId == option.id
						val incorrect = submitted && !solved
						val radio = RadioButton(context).apply {
							id = j + 1
							text = when {
								incorrect -> "✕  ${option.text}"
								submitted -> "✓  ${option.text}"
								else -> option.text
							}
							gravity = Gravity.CENTER_VERTICAL
							minWidth = dp(48)
							minHeight = dp(48)
							setSingleLine(false)
							setHorizontallyScrolling(false)
							compoundDrawablePadding = 0
							isEnabled = !solved && !incorrect
							setTextColor(RupiUi.INK)
						}
						styleOption(radio)
						radio.background = if (incorrect) RupiUi.rounded(Color.rgb(255, 239, 236), dp(14).toFloat(), dp(2), RupiUi.DANGER) else lessonChoiceBackground(context)
						radio.buttonTintList = ColorStateList.valueOf(when { incorrect -> RupiUi.DANGER; submitted -> RupiUi.LEAF; else -> RupiUi.SKY_DARK })
						radio.setPadding(dp(2), dp(8), dp(12), dp(8))
						ids[j + 1] = option.id
						group.addView(radio)
					}
					if (answer != null) {
						val submittedIndex = q.options.indexOfFirst { it.id == answer.selectedOptionId }
						if (submittedIndex >= 0) group.check(submittedIndex + 1)
					}
					addView(group)
					if (answer != null) {
						val explanation = if (solved) answer.explanation.ifBlank { q.explanation } else ""
						val isOk = answer.isCorrect
						val fillCol = if (isOk) Color.rgb(236, 249, 238) else Color.rgb(255, 246, 229)
						val strokeCol = if (isOk) RupiUi.LEAF else RupiUi.SUN_DARK
						val titleCol = if (isOk) RupiUi.LEAF_DARK else Color.rgb(168, 92, 0)
						val alertBox = LinearLayout(context).apply {
							orientation = LinearLayout.VERTICAL
							background = RupiUi.rounded(fillCol, dp(14).toFloat(), dp(2), strokeCol)
							setPadding(dp(12), dp(9), dp(12), dp(9))
						}
						val alertTop = LinearLayout(context).apply {
							orientation = LinearLayout.HORIZONTAL
							gravity = Gravity.CENTER_VERTICAL
						}
						if (isOk) {
							alertTop.addView(ImageView(context).apply {
								setImageResource(R.drawable.ic_check)
								drawable?.mutate()?.setTint(titleCol)
							}, LinearLayout.LayoutParams(dp(16), dp(16)).apply { rightMargin = dp(6) })
						}
						alertTop.addView(TextView(context).apply {
							text = if (isOk) "¡Muy bien!" else "¡Vuelve a intentarlo! Elige otra opción."
							typeface = RupiUi.fontExtraBold(context)
							textSize = 13f
							setTextColor(titleCol)
						}, LinearLayout.LayoutParams(0, -2, 1f))
						if (explanation.isNotBlank()) alertTop.addView(ImageView(context).apply {
							setImageResource(R.drawable.ic_volume_2)
							drawable?.mutate()?.setTint(titleCol)
							scaleType = ImageView.ScaleType.CENTER_INSIDE
							background = RupiUi.rounded(Color.WHITE, dp(10).toFloat(), dp(1), strokeCol)
							setPadding(dp(6), dp(6), dp(6), dp(6))
							isClickable = true
							isFocusable = true
							contentDescription = "Escuchar la explicación ${qIndex + 1}"
							setOnClickListener { speak { explanation } }
						}, LinearLayout.LayoutParams(dp(48), dp(48)))
						alertBox.addView(alertTop, LinearLayout.LayoutParams(-1, -2))
						if (explanation.isNotBlank()) {
							alertBox.addView(TextView(context).apply {
								text = explanation
								typeface = RupiUi.fontBody(context)
								textSize = 13f
								setTextColor(RupiUi.INK)
								setPadding(0, dp(4), 0, 0)
							})
						}
						addView(alertBox, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
						animatePopIn(alertBox, celebratory = isOk)
					}
					if (!solved) {
						val submit = button("Comprobar respuesta", kind = RupiUi.Kind.TANGERINE, enabled = false) {
							val selected = ids[group.checkedRadioButtonId] ?: return@button
							onSubmitAnswer(lesson.activityId, q.id, selected)
						}
						group.setOnCheckedChangeListener { _, checked ->
							submit.isEnabled = ids.containsKey(checked)
							group.findViewById<RadioButton>(checked)?.let { selected ->
								selected.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
								selected.animate().cancel()
								selected.scaleX = 1f
								selected.scaleY = 1f
								selected.animate().scaleX(1.035f).scaleY(1.035f).setDuration(100)
									.withEndAction {
										selected.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
									}.start()
							}
						}
					}
				}

				val isLastQuestion = qIndex == totalQ - 1
				val completed = lesson.state == "COMPLETADO" || node.state == RouteNodeState.COMPLETADO
				if (!solved) return@rebuildBody
				val nextLabel = when {
					isLastQuestion && !completed -> "Finalizar y ver mi experiencia"
					isLastQuestion -> "Ver resumen de la parada"
					else -> "Siguiente pregunta"
				}
				button(
					label = nextLabel,
					kind = RupiUi.Kind.TANGERINE,
					iconRes = if (isLastQuestion) R.drawable.ic_star else R.drawable.ic_chevron_right
				) {
					if (isLastQuestion && !completed && state.completionResult == null) {
						onCompleteNode()
					}
					onStepChange(activeStep + 1)
				}
			}

			else -> {
				val result = state.completionResult
				val topic = StudyTopic(
					routeId = route.versionRouteId,
					nodeId = node.id,
					title = node.title,
					routeTitle = route.title,
					route = route
				)
				val config = context.resources.configuration
				val card = LinearLayout(context).apply {
					orientation = LinearLayout.VERTICAL
					background = RupiUi.rounded(Color.rgb(255, 251, 242), dp(22).toFloat(), dp(2), Color.rgb(236, 192, 111))
					setPadding(dp(12), dp(12), dp(12), dp(16))
				}
				addView(card, LinearLayout.LayoutParams(-1, -2))
				val illustration = ImageView(context).apply {
					setImageResource(R.drawable.lesson_completed_desk)
					scaleType = ImageView.ScaleType.FIT_CENTER
					adjustViewBounds = true
					maxHeight = dp((config.screenHeightDp * .27f).toInt().coerceIn(90, 265))
					importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
				}
				card.addView(illustration, LinearLayout.LayoutParams(-1, -2))
				fun centered(value: String, size: Float, title: Boolean = false) {
					card.addView(label(context, value, size, RupiUi.FOREST, title).apply {
						gravity = Gravity.CENTER
						setPadding(0, dp(5), 0, dp(2))
					}, LinearLayout.LayoutParams(-1, -2))
				}
				centered("¡Parada completada!", 30f, true)
				if (totalQ > 0) centered("$answeredQ de $totalQ preguntas respondidas", 17f)
				if ((result?.experienceEarned ?: 0) > 0) {
					card.addView(label(context, "★  +${result?.experienceEarned} XP ganados", 17f, RupiUi.FOREST, true).apply {
						background = RupiUi.rounded(Color.rgb(255, 223, 137), dp(24).toFloat(), dp(1), Color.rgb(228, 170, 58))
						setPadding(dp(18), dp(6), dp(18), dp(6))
					}, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(8) })
				}
				result?.badgeName?.let { centered("Insignia ganada: $it", 16f) }
				if (result?.isRouteCompleted == true) {
					centered("¡Ruta completada!" + if (result.routeBonusExperience > 0) " +${result.routeBonusExperience} XP extra" else "", 16f)
					button("Ver mi diploma", kind = RupiUi.Kind.SUN, iconRes = R.drawable.ic_award) { onOpenDiploma(route) }
				}
				val menu = LinearLayout(context).apply {
					orientation = LinearLayout.VERTICAL
					background = RupiUi.rounded(RupiUi.CARD_SURFACE, dp(15).toFloat(), dp(1), RupiUi.LINE)
					setPadding(dp(8), dp(2), dp(8), dp(2))
				}
				fun actionRow(name: String, icon: Int, action: () -> Unit) {
					if (menu.childCount > 0) menu.addView(View(context).apply { setBackgroundColor(RupiUi.LINE) }, LinearLayout.LayoutParams(-1, dp(1)))
					menu.addView(android.widget.Button(context).apply {
						text = name
						isAllCaps = false
						typeface = RupiUi.fontBold(context)
						textSize = 16f
						setTextColor(RupiUi.FOREST)
						gravity = Gravity.START or Gravity.CENTER_VERTICAL
						minHeight = dp(54)
						stateListAnimator = null
						val style = android.util.TypedValue()
						context.theme.resolveAttribute(android.R.attr.selectableItemBackground, style, true)
						setBackgroundResource(style.resourceId)
						setPadding(dp(8), dp(8), dp(8), dp(8))
						fun glyph(id: Int) = context.getDrawable(id)?.mutate()?.apply { setTint(RupiUi.LEAF) }
						setCompoundDrawablesRelativeWithIntrinsicBounds(glyph(icon), null, glyph(R.drawable.ic_chevron_right), null)
						compoundDrawablePadding = dp(10)
						setOnClickListener { action() }
					}, LinearLayout.LayoutParams(-1, -2))
				}
				actionRow("Practicar con Rupi (IA)", R.drawable.ic_message_circle) { onOpenAiPractice(topic) }
				actionRow("Repasar con tarjetas", R.drawable.ic_book) { onOpenFlashcards(topic) }
				actionRow("Ver resumen visual", R.drawable.ic_lightning) { onOpenVisualSummary(topic) }
				actionRow("Un ratito para practicar", R.drawable.ic_target) { onOpenReinforcement(route, node) }
				addView(menu, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp((config.screenHeightDp / 28).coerceIn(12, 32)); bottomMargin = dp(8) })
				val next = result?.nextUnlockedNode
				button(if (next != null) "Continuar a la siguiente parada" else "Volver a la ruta", kind = RupiUi.Kind.TANGERINE) {
					if (next != null) onOpenNextNode(route, next) else onBackToRoute(route)
				}
			}
		}
	}
}
