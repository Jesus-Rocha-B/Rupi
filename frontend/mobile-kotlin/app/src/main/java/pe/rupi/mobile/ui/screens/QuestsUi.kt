package pe.rupi.mobile.ui.screens

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import pe.rupi.mobile.DailyGoalRing
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.state.DailyGoalUiState

internal fun ScreenScaffold.questsHeader(onReview: (() -> Unit)?) {
 val context = currentContainer().context
 for ((title, size) in listOf("rupi." to 22f, "Misiones" to 34f)) {
  addView(label(context, title, size, RupiUi.FOREST, title = true).apply {
   gravity = Gravity.CENTER
  }, LinearLayout.LayoutParams(-1, -2))
 }
 val row = LinearLayout(context)
 fun tab(title: String, icon: Int, kind: RupiUi.Kind, action: (() -> Unit)?) {
  val item = label(context, title, 16f, kind.text, title = true).apply {
   gravity = Gravity.CENTER
   minHeight = dp(48)
   setPadding(dp(8), dp(4), dp(8), dp(6))
   background = RupiUi.tactile(context, kind, radiusDp = 16)
   val symbol = context.getDrawable(icon)?.mutate()?.apply {
    setTint(kind.text)
    setBounds(0, 0, dp(20), dp(20))
   }
   setCompoundDrawablesRelative(symbol, null, null, null)
   compoundDrawablePadding = dp(3)
   isSelected = action == null
   if (action != null) {
    isFocusable = true
    setOnClickListener { action() }
   }
  }
  row.addView(item, LinearLayout.LayoutParams(0, -2, if (action == null) 1.2f else 1f).apply {
   if (row.childCount > 0) marginStart = dp(5)
  })
 }
 tab("Misiones de hoy", R.drawable.ic_star, RupiUi.Kind.LEAF, null)
 if (onReview != null) tab("Mi repaso", R.drawable.ic_book, RupiUi.Kind.STICKER, onReview)
 addView(row, LinearLayout.LayoutParams(-1, -2).apply {
  setMargins(dp(8), dp(6), dp(8), dp(8))
 })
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
   button("Ver meta de hoy", kind = RupiUi.Kind.LEAF, iconRes = R.drawable.ic_check) { onOpenGoal() }
  }
 }
}
