package pe.rupi.mobile.ui.screens

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.LearningRouteSummary
import pe.rupi.mobile.data.model.RouteDiploma
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.state.NoticeTone
import pe.rupi.mobile.ui.viewmodel.LoadState

/** Diploma de la ruta completada: hoja de cuaderno con el sello dorado de Rupi. */
fun renderDiplomaBody(
 scaffold: ScreenScaffold,
 route: LearningRouteSummary,
 state: LoadState<RouteDiploma>,
 onRetry: () -> Unit,
 onBack: () -> Unit
) {
 scaffold.rebuildBody(preserveScroll = true) {
  val diploma = state.data
  when {
   diploma != null -> diplomaSheet(diploma)
   state.error != null -> card {
    feedback(state.error, NoticeTone.ERROR)
    button("Intentar de nuevo", kind = RupiUi.Kind.QUIET) { onRetry() }
   }
   else -> card {
    text(route.title, 18)
    muted("Un momento, estamos preparando tu diploma…")
   }
  }
  backButton("Volver a la ruta") { onBack() }
 }
}

private fun ScreenScaffold.diplomaSheet(diploma: RouteDiploma) {
 val context = currentContainer().context
 val sheet = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  gravity = Gravity.CENTER_HORIZONTAL
  background = RupiUi.rounded(Color.rgb(255, 250, 236), dp(18).toFloat(), dp(3), RupiUi.GOLD_STROKE)
  setPadding(dp(18), dp(18), dp(18), dp(20))
  contentDescription = "Diploma de ${diploma.studentName} por completar ${diploma.routeTitle}"
 }
 val seal = android.widget.FrameLayout(context).apply {
  background = RupiUi.rounded(RupiUi.SUN, dp(40).toFloat(), dp(3), RupiUi.GOLD_STROKE)
  importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
 }
 seal.addView(ImageView(context).apply {
  setImageResource(R.drawable.ic_rupi_mascot)
  scaleType = ImageView.ScaleType.FIT_CENTER
 }, android.widget.FrameLayout.LayoutParams(dp(60), dp(60), Gravity.CENTER))
 sheet.addView(seal, LinearLayout.LayoutParams(dp(80), dp(80)).apply { bottomMargin = dp(10) })

 fun line(value: String, size: Float, color: Int, title: Boolean = false, top: Int = 4) {
  if (value.isBlank()) return
  sheet.addView(TextView(context).apply {
   text = value
   textSize = size
   gravity = Gravity.CENTER
   setTextColor(color)
   typeface = if (title) RupiUi.fontTitle(context) else RupiUi.fontBody(context)
   setPadding(0, dp(top), 0, 0)
  }, LinearLayout.LayoutParams(-1, -2))
 }

 line("DIPLOMA ESCOLAR", 12f, RupiUi.SUN_DARK, title = true, top = 0)
 line("Se otorga a", 14f, RupiUi.MUTED, top = 8)
 line(diploma.studentName, 24f, RupiUi.FOREST, title = true)
 line(diploma.schoolName, 14f, RupiUi.MUTED)
 line("por completar la ruta", 14f, RupiUi.MUTED, top = 12)
 line(diploma.routeTitle, 20f, RupiUi.LEAF_DARK, title = true)
 line(listOf(diploma.areaName, diploma.gradeName).filter { it.isNotBlank() }.joinToString(" · "), 14f, RupiUi.MUTED)
 line(
  "${diploma.completedNodes} de ${diploma.totalNodes} paradas · ${diploma.totalExperience} XP",
  15f, RupiUi.FOREST, title = true, top = 12
 )
 if (diploma.completedAt.isNotBlank()) line("Completada el ${diploma.completedOnText()}", 14f, RupiUi.MUTED)
 addView(sheet, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

 if (diploma.badgeName.isNotBlank()) {
  card {
   chip("Insignia de graduación", RupiUi.LEAF_SOFT, RupiUi.SOFT_LINE, RupiUi.FOREST, iconRes = R.drawable.ic_award)
   text(diploma.badgeName, 18)
   if (diploma.badgeDescription.isNotBlank()) muted(diploma.badgeDescription)
  }
 }
 if (diploma.competencies.isNotEmpty()) {
  card {
   text("Competencias que trabajaste", 17)
   diploma.competencies.forEach { muted("• $it") }
  }
 }
 if (diploma.honorMessage.isNotBlank()) {
  mascotGuide("Rupi te dice", diploma.honorMessage)
 }
}
