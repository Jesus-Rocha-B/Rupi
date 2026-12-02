package pe.rupi.mobile.data.model

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Refuerzo personal de una parada (`POST .../nodes/{node}/reinforcements/refresh`), como NodeReinforcement.tsx. */
data class Reinforcement(
 /** SIN_EVIDENCIA, AVANCE, REFUERZO o SIN_RECURSO. */
 val status: String,
 val nodeTitle: String,
 val answered: Int,
 val correct: Int,
 val threshold: Int,
 val practice: List<ReinforcementPractice>,
 val resources: List<ReinforcementResource>
) {
 companion object {
  const val LOAD_ERROR = "No pudimos consultar tu refuerzo. Puedes seguir con la lección y volver a intentarlo."
  const val SAVE_ERROR = "No pudimos guardar tu práctica. Inténtalo de nuevo."
 }
}

data class ReinforcementPractice(val question: String, val hint: String?)

data class ReinforcementResource(
 val id: String,
 val title: String,
 val url: String,
 val publisher: String,
 val completed: Boolean
)

/** Recordatorio de evaluación (`GET student/learning-routes/{route}/reminders`), como EvaluationReminders.tsx. */
data class EvaluationReminder(
 val id: String,
 val classroomId: String,
 val classroomName: String,
 val title: String,
 val startsAt: String,
 val read: Boolean
) {
 companion object {
  const val LOAD_ERROR = "No pudimos actualizar los recordatorios. Revisa tu conexión y vuelve a intentarlo."
  const val READ_ERROR = "No pudimos marcar el aviso como leído. Inténtalo nuevamente."

  /** Línea de estado de la web: avisos nuevos o "Al día". */
  fun statusLine(items: List<EvaluationReminder>?, failed: Boolean): String {
   if (items == null) return if (failed) "Los recordatorios no están disponibles por el momento." else "Buscando recordatorios…"
   val unread = items.count { !it.read }
   return if (unread > 0) "$unread ${if (unread == 1) "aviso nuevo" else "avisos nuevos"} · Aviso 24 h antes."
   else "Al día · Sin evaluaciones (24 h)."
  }
 }
}

data class CalendarClassroom(val id: String, val name: String)

data class CalendarEvent(
 val id: String,
 val classroomId: String,
 val classroomName: String,
 /** UNIDAD o EVALUACION. */
 val type: String,
 val targetId: String,
 val title: String,
 val start: String,
 val end: String,
 val periodName: String?
) {
 val kindLabel: String
  get() = if (type == "UNIDAD") "Unidad" else "Evaluación"
}

/** Calendario de la ruta para el estudiante (`GET student/learning-routes/{route}/calendar`), como RouteCalendar.tsx. */
data class RouteSchedule(
 val classrooms: List<CalendarClassroom>,
 val events: List<CalendarEvent>
) {
 companion object {
  const val LOAD_ERROR = "No pudimos cargar el calendario. Vuelve a intentarlo."
  val EMPTY = RouteSchedule(emptyList(), emptyList())
 }
}

/** Fechas en horario de Perú, igual que la web (`timeZone: 'America/Lima'`). */
object LimaDates {
 val ZONE: ZoneId = ZoneId.of("America/Lima")
 private val LOCALE = Locale("es", "PE")
 private val LABEL = DateTimeFormatter.ofPattern("d 'de' MMMM yyyy, HH:mm", LOCALE)
 private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", LOCALE)

 fun parse(iso: String): java.time.ZonedDateTime? = try {
  OffsetDateTime.parse(iso).atZoneSameInstant(ZONE)
 } catch (_: Exception) {
  try { Instant.parse(iso).atZone(ZONE) } catch (_: Exception) { null }
 }

 fun label(iso: String): String = parse(iso)?.format(LABEL) ?: iso

 fun monthOf(iso: String): YearMonth? = parse(iso)?.let { YearMonth.from(it) }

 fun currentMonth(): YearMonth = YearMonth.now(ZONE)

 fun monthLabel(month: YearMonth): String =
  month.atDay(1).format(MONTH).replaceFirstChar { it.titlecase(LOCALE) }

 /** Eventos que tocan el mes elegido (empiezan antes de que termine y terminan después de que empieza). */
 fun eventsInMonth(events: List<CalendarEvent>, month: YearMonth): List<CalendarEvent> =
  events.filter { event ->
   val start = monthOf(event.start) ?: return@filter false
   val end = monthOf(event.end) ?: start
   start <= month && end >= month
  }

 /** Días del mes con alguna unidad o evaluación programada. */
 fun busyDays(events: List<CalendarEvent>, month: YearMonth): Set<Int> {
  val days = mutableSetOf<Int>()
  for (event in events) {
   val start = parse(event.start)?.toLocalDate() ?: continue
   val end = parse(event.end)?.toLocalDate() ?: start
   var day: LocalDate = maxOf(start, month.atDay(1))
   val last = minOf(end, month.atEndOfMonth())
   while (!day.isAfter(last)) {
    days += day.dayOfMonth
    day = day.plusDays(1)
   }
  }
  return days
 }
}
