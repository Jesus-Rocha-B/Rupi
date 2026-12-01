package pe.rupi.mobile.ui.screens

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.app.TimePickerDialog
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.CheckBox
import android.widget.Spinner
import android.widget.TextView
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.StudyPreferences
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.state.NoticeTone
import pe.rupi.mobile.ui.state.NotificationsUiState

/** Campo de hora con selector del sistema (en vez de escribir "HH:mm" a mano). */
private class TimeField(initial: String) {
 var value: String = normalize(initial)

 private fun normalize(raw: String): String {
  val parts = raw.split(":")
  val h = parts.getOrNull(0)?.toIntOrNull()?.takeIf { it in 0..23 } ?: 17
  val m = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..59 } ?: 0
  return "%02d:%02d".format(h, m)
 }

 fun hour() = value.substringBefore(":").toInt()
 fun minute() = value.substringAfter(":").toInt()
 fun set(h: Int, m: Int) { value = "%02d:%02d".format(h, m) }
}

private fun ScreenScaffold.timeField(context: Context, label: String, initial: String): TimeField {
 val field = TimeField(initial)
 addView(TextView(context).apply {
  text = label
  typeface = RupiUi.fontExtraBold(context)
  textSize = 14f
  setTextColor(RupiUi.FOREST)
  setPadding(0, dp(10), 0, dp(4))
 })
 val box = TextView(context).apply {
  typeface = RupiUi.fontExtraBold(context)
  textSize = 20f
  setTextColor(RupiUi.INK)
  gravity = Gravity.CENTER_VERTICAL
  minHeight = dp(56)
  background = RupiUi.field(context)
  isFocusable = true
  setPadding(dp(16), dp(10), dp(16), dp(10))
  compoundDrawablePadding = dp(12)
  setCompoundDrawablesRelativeWithIntrinsicBounds(
   context.getDrawable(R.drawable.ic_clock)?.mutate()?.apply { setTint(RupiUi.LEAF) }, null, null, null
  )
 }
 fun refresh() {
  box.text = field.value
  box.contentDescription = "$label, ${field.value}. Toca para cambiar la hora."
 }
 refresh()
 box.setOnClickListener {
  TimePickerDialog(context, R.style.RupiPickerDialog, { _, h, m -> field.set(h, m); refresh() }, field.hour(), field.minute(), true).show()
 }
 addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
 return field
}

fun renderNotificationsBody(
 context: Context,
 scaffold: ScreenScaffold,
 state: NotificationsUiState,
 onRefresh: () -> Unit,
 onSavePreferences: (StudyPreferences) -> Unit,
 onMarkAsRead: (String) -> Unit
) {
 scaffold.rebuildBody(preserveScroll = true) {
  val dashboard = state.dashboard ?: return@rebuildBody
  val status = dashboard.status
  val prefs = status.preferences
  val inbox = dashboard.inbox

  // 1. Primero lo que el estudiante viene a ver: sus avisos.
  val pending = inbox.items.count { !it.read }
  section("Mis avisos", if (pending > 0) "$pending sin leer" else null)
  if (inbox.quiet) noticesQuiet()
  if (inbox.items.isEmpty()) noticesEmpty()
  inbox.items.forEach { noticeItem(it, onMarkAsRead) }

  // 2. Después, cómo quiere recibirlos.
  section("Metas y recordatorios")
  card {
   muted("Completaste ${status.completedToday} ${if (status.completedToday == 1) "actividad" else "actividades"} hoy. Las metas no cambian tus notas; las horas son de Perú.")
   addView(TextView(context).apply {
    text = "Mi meta diaria"
    typeface = RupiUi.fontExtraBold(context)
    textSize = 14f
    setTextColor(RupiUi.FOREST)
    setPadding(0, dp(8), 0, dp(6))
   })
   val goal = Spinner(context).apply {
    minimumHeight = dp(52)
    contentDescription = "Mi meta diaria"
    background = RupiUi.field(context)
    setPadding(dp(10), dp(6), dp(10), dp(6))
    adapter = ArrayAdapter(
     context,
     android.R.layout.simple_spinner_dropdown_item,
     (1..5).map { "$it ${if (it == 1) "actividad" else "actividades"}" }
    )
    setSelection((prefs.dailyGoal - 1).coerceIn(0, 4))
   }
   addView(goal)

   addView(TextView(context).apply {
    text = "¿Qué avisos quieres?"
    typeface = RupiUi.fontExtraBold(context)
    textSize = 14f
    setTextColor(RupiUi.FOREST)
    setPadding(0, dp(16), 0, dp(2))
   })

   fun toggle(label: String, checked: Boolean) = CheckBox(context).apply {
    text = label
    isChecked = checked
    minHeight = dp(52)
    setSingleLine(false)
    setHorizontallyScrolling(false)
    setPadding(dp(8), dp(12), dp(8), dp(12))
    textSize = 16f
    typeface = RupiUi.fontBold(context)
    setTextColor(RupiUi.INK)
    buttonTintList = ColorStateList.valueOf(RupiUi.LEAF)
    addView(this)
   }

   val goals = toggle("Recordar mi meta pendiente y mi racha", prefs.goals)
   val evaluations = toggle("Avisos de mi docente: fechas de evaluación y materiales nuevos", prefs.evaluations)
   val system = toggle("Permitir avisos en Android", prefs.system)
   val at = timeField(context, "Hora del recordatorio", prefs.remindAt)
   val from = timeField(context, "Descansar desde", prefs.quietFrom)
   val until = timeField(context, "Volver a recibir avisos a las", prefs.quietUntil)

   button("Guardar mis preferencias", iconRes = R.drawable.ic_check) {
    onSavePreferences(
     StudyPreferences(
      dailyGoal = goal.selectedItemPosition + 1,
      goals = goals.isChecked,
      evaluations = evaluations.isChecked,
      system = system.isChecked,
      remindAt = at.value,
      quietFrom = from.value,
      quietUntil = until.value,
      revision = prefs.revision
     )
    )
   }
  }

  button("Recargar preferencias guardadas", kind = RupiUi.Kind.QUIET) { onRefresh() }
  muted("Android consulta periódicamente con conexión. El ahorro de batería puede retrasar los avisos. Si cierras la sesión, se detienen.")
 }
}
