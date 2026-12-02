package pe.rupi.mobile.ui.screens

import android.graphics.Color
import android.view.Gravity
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.CalendarClassroom
import pe.rupi.mobile.data.model.EvaluationReminder
import pe.rupi.mobile.data.model.LearningRouteSummary
import pe.rupi.mobile.data.model.LimaDates
import pe.rupi.mobile.data.model.Reinforcement
import pe.rupi.mobile.data.model.RouteNode
import pe.rupi.mobile.data.model.RouteSchedule
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.state.NoticeTone
import pe.rupi.mobile.ui.viewmodel.LoadState
import java.time.YearMonth

/** "Un ratito para practicar": refuerzo personal de la parada, con los textos de NodeReinforcement.tsx. */
fun renderReinforcementBody(
 scaffold: ScreenScaffold,
 node: RouteNode,
 state: LoadState<Reinforcement>,
 saving: String?,
 onRetry: () -> Unit,
 onOpenResource: (String) -> Unit,
 onComplete: (String) -> Unit,
 onBack: () -> Unit
) {
 scaffold.rebuildBody(preserveScroll = true) {
  heroCard {
   chip("REFUERZO", RupiUi.LEAF_SOFT, RupiUi.SOFT_LINE, RupiUi.FOREST, iconRes = R.drawable.ic_book)
   text("Un ratito para practicar", 22)
   muted(node.title)
  }
  state.error?.let { error ->
   card {
    feedback(error, NoticeTone.ERROR)
    button("Volver a consultar", kind = RupiUi.Kind.QUIET) { onRetry() }
   }
  }
  val view = state.data
  if (view == null && state.error == null) card { muted("Rupi está revisando tu práctica…") }
  if (view != null) {
   card {
    when (view.status) {
     "SIN_EVIDENCIA" -> muted("Responde al menos dos preguntas de esta parada. Así podremos acompañarte con un refuerzo.")
     "AVANCE" -> muted("¡Tus respuestas muestran avances! Puedes volver a los materiales que ya practicaste.")
     else -> {
      text("Vamos paso a paso con «${view.nodeTitle}». Repasemos juntos estas ideas.", 17)
      if (view.practice.isNotEmpty()) {
       section("Qué podemos repasar")
       view.practice.forEach { item ->
        text(item.question, 15)
        item.hint?.let { muted(it) }
       }
      }
     }
    }
    if (view.status == "SIN_RECURSO") {
     muted("Todavía no tenemos un material MINEDU verificado para este grado y área. Usa las pistas de la parada y pide orientación a tu profe.")
    }
   }
   view.resources.forEach { resource ->
    card {
     chip("Material oficial · MINEDU", Color.rgb(227, 240, 248), Color.rgb(147, 196, 223), RupiUi.SKY_DARK)
     text(resource.title, 18)
     muted("Abre el cuadernillo de tu grado. Con tu profe, elige una actividad relacionada con esta parada y resuélvela en tu cuaderno.")
     muted("El enlace necesita internet y abre el repositorio del Ministerio de Educación. Las pistas de arriba pertenecen a la lección de Rupi.")
     button("Abrir material MINEDU ↗", kind = RupiUi.Kind.SKY) { onOpenResource(resource.url) }
     if (resource.completed) {
      feedback("Ya lo practiqué", NoticeTone.OK, iconRes = R.drawable.ic_check)
     } else {
      button(
       if (saving == resource.id) "Guardando…" else "Ya lo practiqué en mi cuaderno",
       enabled = saving == null,
       kind = RupiUi.Kind.LEAF,
       iconRes = R.drawable.ic_check
      ) { onComplete(resource.id) }
     }
    }
   }
   if (view.resources.isNotEmpty()) {
    muted("Esta marca guarda tu práctica personal. Tu avance en la ruta se obtiene resolviendo las paradas.")
   }
  }
  backButton("Volver a la lección") { onBack() }
 }
}

/** Mes y aula elegidos en el calendario, mientras la pantalla está abierta. */
class CalendarSelection {
 var month: YearMonth = LimaDates.currentMonth()
 var classroomId: String? = null
}

/** Calendario de la ruta y próximas evaluaciones, como RouteCalendar.tsx y EvaluationReminders.tsx (rol estudiante). */
fun renderCalendarBody(
 scaffold: ScreenScaffold,
 route: LearningRouteSummary,
 calendar: LoadState<RouteSchedule>,
 reminders: LoadState<List<EvaluationReminder>>,
 reading: String?,
 selection: CalendarSelection,
 onRetry: () -> Unit,
 onMarkRead: (String) -> Unit,
 onChanged: () -> Unit
) {
 scaffold.rebuildBody(preserveScroll = true) {
  heroCard {
   chip("CALENDARIO", RupiUi.LEAF_SOFT, RupiUi.SOFT_LINE, RupiUi.FOREST, iconRes = R.drawable.ic_clock)
   text("Calendario de la ruta", 22)
   muted("Unidades y evaluaciones · Horario de Perú")
   muted(route.title)
  }
  val data = calendar.data
  calendar.error?.let { error ->
   card {
    feedback(error, NoticeTone.ERROR)
    if (data == null) button("Volver a intentar", kind = RupiUi.Kind.QUIET) { onRetry() }
   }
  }
  if (data == null && calendar.error == null) card { muted("Cargando las fechas…") }
  if (data != null) {
   if (data.classrooms.isEmpty()) {
    card { muted("Aún no hay fechas programadas para esta ruta.") }
   } else {
    val room = data.classrooms.firstOrNull { it.id == selection.classroomId } ?: data.classrooms.first()
    if (data.classrooms.size > 1) {
     muted("Aula")
     chipRow(data.classrooms.map { it.name to (it.id == room.id) }) { index ->
      selection.classroomId = data.classrooms[index].id
      onChanged()
     }
    }
    val events = data.events.filter { it.classroomId == room.id }
    monthCard(selection, events, onChanged)
    val visible = LimaDates.eventsInMonth(events, selection.month)
    if (visible.isEmpty()) card { muted("No hay fechas programadas para este mes.") }
    visible.forEach { event ->
     card {
      chip(event.kindLabel, if (event.type == "UNIDAD") RupiUi.LEAF_SOFT else Color.rgb(255, 246, 218), RupiUi.SOFT_LINE, RupiUi.FOREST)
      text(event.title, 17)
      event.periodName?.let { muted(it) }
      muted("${LimaDates.label(event.start)} hasta ${LimaDates.label(event.end)}")
     }
    }
    remindersCard(room, reminders, reading, onMarkRead)
   }
  }
 }
}

private fun ScreenScaffold.monthCard(selection: CalendarSelection, events: List<pe.rupi.mobile.data.model.CalendarEvent>, onChanged: () -> Unit) {
 val context = currentContainer().context
 card {
  val header = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
  fun nav(label: String, description: String, delta: Long) = TextView(context).apply {
   text = label
   gravity = Gravity.CENTER
   textSize = 20f
   typeface = RupiUi.fontExtraBold(context)
   setTextColor(RupiUi.FOREST)
   background = RupiUi.tactile(context, RupiUi.Kind.QUIET, radiusDp = 14)
   contentDescription = description
   isClickable = true
   isFocusable = true
   setOnClickListener { if (!isBusy) { selection.month = selection.month.plusMonths(delta); onChanged() } }
  }
  header.addView(nav("‹", "Mes anterior", -1), LinearLayout.LayoutParams(dp(48), dp(48)))
  header.addView(TextView(context).apply {
   text = LimaDates.monthLabel(selection.month)
   gravity = Gravity.CENTER
   textSize = 17f
   typeface = RupiUi.fontTitle(context)
   setTextColor(RupiUi.FOREST)
   accessibilityLiveRegion = android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE
  }, LinearLayout.LayoutParams(0, -2, 1f))
  header.addView(nav("›", "Mes siguiente", 1), LinearLayout.LayoutParams(dp(48), dp(48)))
  addView(header, LinearLayout.LayoutParams(-1, -2))

  val busy = LimaDates.busyDays(events, selection.month)
  val grid = GridLayout(context).apply { columnCount = 7 }
  listOf("Lu", "Ma", "Mi", "Ju", "Vi", "Sá", "Do").forEach { grid.addView(dayCell(context, it, header = true, busy = false)) }
  val offset = selection.month.atDay(1).dayOfWeek.value - 1
  repeat(offset) { grid.addView(dayCell(context, "", header = false, busy = false)) }
  for (day in 1..selection.month.lengthOfMonth()) grid.addView(dayCell(context, day.toString(), header = false, busy = day in busy))
  addView(grid, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(8) })
  muted("● Hay una unidad o evaluación programada.")
 }
}

private fun ScreenScaffold.dayCell(context: android.content.Context, label: String, header: Boolean, busy: Boolean) = TextView(context).apply {
 text = if (busy) "$label●" else label
 gravity = Gravity.CENTER
 textSize = if (header) 12f else 14f
 typeface = if (header || busy) RupiUi.fontExtraBold(context) else RupiUi.fontBody(context)
 setTextColor(if (busy) RupiUi.ORANGE_DARK else RupiUi.FOREST)
 if (busy) background = RupiUi.rounded(Color.rgb(255, 246, 218), dp(10).toFloat(), dp(1), RupiUi.SUN)
 if (busy) contentDescription = "Día $label: hay fechas programadas"
 layoutParams = GridLayout.LayoutParams().apply { width = dp(40); height = dp(36) }
}

private fun ScreenScaffold.remindersCard(
 room: CalendarClassroom,
 state: LoadState<List<EvaluationReminder>>,
 reading: String?,
 onMarkRead: (String) -> Unit
) {
 card {
  text("Próximas evaluaciones", 18)
  val visible = state.data?.filter { it.classroomId == room.id }
  muted(EvaluationReminder.statusLine(visible, state.error != null))
  state.error?.let { feedback(it, NoticeTone.ERROR) }
  visible.orEmpty().forEach { item ->
   text(item.title, 16)
   muted(LimaDates.label(item.startsAt))
   muted("${item.classroomName} · Prepara tus materiales y repasa con calma.")
   if (item.read) {
    feedback("Ya lo leíste", NoticeTone.OK, iconRes = R.drawable.ic_check)
   } else {
    button(if (reading == item.id) "Guardando…" else "Ya lo leí", enabled = reading == null, kind = RupiUi.Kind.LEAF) {
     onMarkRead(item.id)
    }.apply { contentDescription = "Marcar como leído: ${item.title}" }
   }
  }
  muted("Rupi enviará un recordatorio dentro de la aplicación durante las 24 horas anteriores a cada evaluación publicada, sin repetirlo para la misma fecha.")
 }
}
