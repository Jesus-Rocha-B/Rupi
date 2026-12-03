package pe.rupi.mobile.ui.screens

import android.animation.ObjectAnimator
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.widget.TextView
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import pe.rupi.mobile.DailyGoalRing
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.state.DailyGoalUiState

internal fun ScreenScaffold.questsHeader(onReview: (() -> Unit)?): ObjectAnimator {
 val context = currentContainer().context
 val logo = object : TextView(context) {
  private val ink = Rect()
  private val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
   color = Color.rgb(255, 183, 0)
   strokeCap = Paint.Cap.ROUND
  }
  override fun onDraw(canvas: Canvas) {
   super.onDraw(canvas)
   paint.getTextBounds("rupi.", 0, 5, ink)
   val left = (width - paint.measureText("rupi.")) / 2f
   val x = left + paint.measureText("rup") + paint.measureText("i") / 2f
   val y = baseline + ink.top - textSize * 0.07f
   gold.strokeWidth = textSize * 0.1f
   for (direction in -1..1) {
    canvas.drawLine(x + direction * textSize * 0.12f, y,
     x + direction * textSize * 0.21f, y - textSize * (if (direction == 0) 0.18f else 0.1f), gold)
   }
  }
 }.apply {
  text = "rupi."
  textSize = 27f
  typeface = RupiUi.fontTitle(context)
  paint.isFakeBoldText = true
  setTextColor(RupiUi.FOREST)
  gravity = Gravity.CENTER
  setPadding(0, dp(9), 0, 0)
 }
 addView(logo, LinearLayout.LayoutParams(-1, -2))
 addView(label(context, "Misiones", 40f, RupiUi.FOREST, title = true).apply {
  gravity = Gravity.CENTER
  paint.isFakeBoldText = true
  includeFontPadding = false
 }, LinearLayout.LayoutParams(-1, -2))
 val row = LinearLayout(context)
 fun tab(title: String, icon: Int?, kind: RupiUi.Kind, action: (() -> Unit)?) {
  val item = label(context, title, 16f, kind.text, title = true).apply {
   gravity = Gravity.CENTER
   paint.isFakeBoldText = true
   minHeight = dp(48)
   setPadding(dp(8), dp(4), dp(8), dp(6))
   background = RupiUi.tactile(context, kind, radiusDp = 16)
   val symbol = icon?.let { context.getDrawable(it) }?.mutate()?.apply {
    setTint(kind.text)
    setBounds(0, 0, dp(20), dp(20))
   }
   setCompoundDrawablesRelative(symbol, null, null, null)
   compoundDrawablePadding = dp(3)
   isSelected = action == null
   if (action != null) {
    contentDescription = "Mi repaso"
    isFocusable = true
    setOnClickListener { action() }
   }
  }
  row.addView(item, LinearLayout.LayoutParams(0, -2, if (action == null) 1.2f else 1f).apply {
   if (row.childCount > 0) marginStart = dp(5)
  })
 }
 tab("Misiones de hoy", R.drawable.ic_star, RupiUi.Kind.MINT, null)
 if (onReview != null) tab("Mi repaso", R.drawable.ic_book, RupiUi.Kind.CREAM, onReview)
 addView(row, LinearLayout.LayoutParams(-1, -2).apply {
  setMargins(dp(8), dp(6), dp(8), dp(8))
 })
 return ObjectAnimator.ofFloat(logo, View.TRANSLATION_Y, 0f, -dp(6).toFloat(), 0f, -dp(2).toFloat(), 0f).apply {
  duration = 540L
 }
}

/**
 * Progreso real del día en la pestaña Misiones: puntos ganados hoy y avance de la meta diaria,
 * con los mismos datos que la pantalla "Mi meta de hoy" (antes eran imágenes con números fijos).
 */
fun renderQuestsLive(
 scaffold: ScreenScaffold,
 host: LinearLayout,
 state: DailyGoalUiState,
 onOpenGoal: () -> Unit,
 onRetry: () -> Unit
) {
 host.removeAllViews()
 val dashboard = state.dashboard
 scaffold.into(host) {
  val context = currentContainer().context
  if (dashboard == null) {
   when {
    state.isLoading -> card { muted("Buscando tu avance de hoy…") }
    state.notice != null -> card {
     text("Mi avance de hoy", 20)
     muted("No pudimos cargar tu avance. Revisa tu conexión e inténtalo otra vez.")
     button("Intentar de nuevo", kind = RupiUi.Kind.QUIET) { onRetry() }
    }
   }
   return@into
  }
  val goal = dashboard.overview
  val score = dashboard.comparison

  // Puntos de hoy.
  card {
   val head = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
   head.addView(
    iconBox(context, R.drawable.ic_gem, Color.rgb(184, 134, 11), Color.rgb(255, 249, 230), Color.rgb(254, 233, 166)),
    LinearLayout.LayoutParams(dp(44), dp(44))
   )
   val titles = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
   titles.addView(label(context, "Mis puntos de hoy", 18f, RupiUi.FOREST, title = true))
   titles.addView(
    label(context, "Ayer: ${score.yesterdayExperience} XP", 14f, RupiUi.MUTED)
   )
   head.addView(titles, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(12) })
   head.addView(label(context, "${score.todayExperience} XP", 28f, RupiUi.FOREST, title = true))
   addView(head)
  }

  // Meta diaria.
  val lessonsWord = if (goal.targetLessons == 1) "lección" else "lecciones"
  card {
   val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
   row.addView(
    DailyGoalRing(context, goal.completedLessons, goal.targetLessons, goal.isGoalMet).apply {
     importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    },
    LinearLayout.LayoutParams(dp(76), dp(76))
   )
   val copy = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
   copy.addView(label(context, "Mi meta de hoy", 18f, RupiUi.FOREST, title = true))
   copy.addView(
    label(
     context,
     if (goal.isGoalMet) "¡Meta lograda! ${goal.completedLessons} de ${goal.targetLessons} $lessonsWord"
     else "${goal.completedLessons} de ${goal.targetLessons} $lessonsWord",
     15f,
     RupiUi.FOREST
    ).apply { typeface = RupiUi.fontExtraBold(context) }
   )
   if (!goal.isGoalMet) {
    copy.addView(label(context, "Te faltan ${goal.pendingLessons}", 14f, RupiUi.MUTED))
   }
   row.addView(copy, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(14) })
   addView(row)
   button("Ver meta de hoy", kind = RupiUi.Kind.MINT, iconRes = R.drawable.ic_check) { onOpenGoal() }
  }
 }
}

private val CHALLENGE_SKILLS = mapOf(
 "COMPRENSION_LECTORA" to "Comprensión lectora",
 "RAZONAMIENTO_LOGICO" to "Razonamiento lógico"
)

/**
 * Reto del día en la pestaña Misiones con los datos del servidor: título, habilidad, minutos y los XP
 * que de verdad se suman (antes era una imagen fija que prometía «duplicar tus puntos»). Si ya se
 * completó hoy lo dice y el botón pasa a «Ver mi reto».
 */
fun renderQuestsChallenge(
 scaffold: ScreenScaffold,
 host: LinearLayout,
 state: pe.rupi.mobile.ui.state.DailyChallengeUiState,
 onOpen: () -> Unit,
 onRetry: () -> Unit
) {
 host.removeAllViews()
 val challenge = state.challenge
 scaffold.into(host) {
  val context = currentContainer().context
  if (challenge == null) {
   when {
    state.isLoading -> card { muted("Buscando el reto de hoy…") }
    state.notice != null -> card {
     text("Reto del día", 20)
     muted("No pudimos cargar el reto. Revisa tu conexión e inténtalo otra vez.")
     button("Intentar de nuevo", kind = RupiUi.Kind.QUIET) { onRetry() }
    }
   }
   return@into
  }
  val reading = challenge.skill == "COMPRENSION_LECTORA"
  val accent = if (reading) RupiUi.SKY else RupiUi.ORANGE
  card {
   val head = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
   head.addView(
    iconBox(
     context,
     if (challenge.isCompleted) R.drawable.ic_check else R.drawable.ic_lightning,
     if (challenge.isCompleted) RupiUi.LEAF else accent,
     if (challenge.isCompleted) Color.rgb(232, 245, 236) else if (reading) Color.rgb(227, 240, 248) else Color.rgb(255, 238, 232),
     if (challenge.isCompleted) Color.rgb(160, 205, 170) else if (reading) Color.rgb(147, 196, 223) else Color.rgb(250, 180, 160)
    ),
    LinearLayout.LayoutParams(dp(44), dp(44))
   )
   val titles = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
   val skill = CHALLENGE_SKILLS[challenge.skill]
   titles.addView(label(context, if (skill != null) "Reto del día · $skill" else "Reto del día", 13f,
    if (reading) RupiUi.SKY_DARK else RupiUi.FOREST, title = true))
   titles.addView(label(context, challenge.title, 18f, RupiUi.FOREST, title = true))
   head.addView(titles, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(12) })
   addView(head)
   addView(
    label(
     context,
     if (challenge.isCompleted) "¡Reto de hoy completado! Ya sumaste +${challenge.experienceReward} XP. Mañana te espera uno nuevo."
     else "${challenge.estimatedMinutes} min · Complétalo y suma +${challenge.experienceReward} XP.",
     15f,
     if (challenge.isCompleted) RupiUi.LEAF_DARK else RupiUi.MUTED
    ).apply {
     typeface = RupiUi.fontBold(context)
     setPadding(0, dp(8), 0, dp(2))
    }
   )
   if (challenge.isCompleted) {
    button("Ver mi reto", kind = RupiUi.Kind.MINT, iconRes = R.drawable.ic_check) { onOpen() }
   } else {
    button("Comenzar reto", kind = RupiUi.Kind.PRIMARY, iconRes = R.drawable.ic_play) { onOpen() }
   }
  }
 }
}
