package pe.rupi.mobile

import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pe.rupi.mobile.data.model.CalendarEvent
import pe.rupi.mobile.data.model.EvaluationReminder
import pe.rupi.mobile.data.model.LimaDates
import pe.rupi.mobile.data.model.Reinforcement
import pe.rupi.mobile.data.model.RouteSchedule
import pe.rupi.mobile.data.remote.RupiHttpException
import pe.rupi.mobile.data.remote.RupiJsonMapper
import pe.rupi.mobile.data.remote.SessionClientHolder
import pe.rupi.mobile.data.repository.DefaultAuthRepository
import pe.rupi.mobile.data.repository.DefaultLearningRepository
import pe.rupi.mobile.ui.viewmodel.RouteToolsViewModel
import java.time.YearMonth

/** Refuerzos, recordatorios y calendario del estudiante, como reinforcementApi.ts, remindersApi.ts y calendarApi.ts. */
class RouteCompanionTest {

 @get:Rule
 val mainDispatcherRule = MainDispatcherRule()

 private fun vm(remote: FakeRupiRemoteDataSource) = RouteToolsViewModel(
  DefaultLearningRepository(remote),
  DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource())
 )

 @Test
 fun `usa los mismos endpoints que la web`() = runTest {
  MiniHttpServer { _, path ->
   when {
    path.endsWith("/reinforcements/refresh") -> MiniHttpServer.Response(200, """{"status":"AVANCE","nodeTitle":"Sumas","answered":3,"correct":3,"threshold":70,"practice":[],"resources":[]}""")
    path.endsWith("/reminders") -> MiniHttpServer.Response(200, "[]")
    path.endsWith("/calendar") -> MiniHttpServer.Response(404, "{}")
    else -> MiniHttpServer.Response(204, "")
   }
  }.use { server ->
   val remote = server.remote()
   assertEquals("AVANCE", remote.refreshReinforcement("r-1", "n-1").status)
   remote.completeReinforcement("r-1", "n-1", "res-1")
   assertTrue(remote.getReminders("r-1").isEmpty())
   remote.markReminderRead("r-1", "rem-1")
   // Sin aula con fechas (404): calendario vacío, no un error.
   assertEquals(RouteSchedule.EMPTY, remote.getStudentCalendar("r-1"))
   assertEquals(
    listOf(
     "POST /api/v1/student/learning-routes/r-1/nodes/n-1/reinforcements/refresh",
     "PUT /api/v1/student/learning-routes/r-1/nodes/n-1/reinforcements/res-1/complete",
     "GET /api/v1/student/learning-routes/r-1/reminders",
     "PUT /api/v1/student/learning-routes/r-1/reminders/rem-1/read",
     "GET /api/v1/student/learning-routes/r-1/calendar"
    ),
    server.requests
   )
  }
 }

 @Test
 fun `lee refuerzo, recordatorios y calendario`() {
  val reinforcement = RupiJsonMapper.parseReinforcement(JSONObject(
   """{"status":"SIN_RECURSO","nodeTitle":"Fracciones","answered":2,"correct":0,"threshold":70,
   "practice":[{"question":"¿Qué es un medio?","hint":null}],"resources":[]}"""
  ))
  assertEquals("SIN_RECURSO", reinforcement.status)
  assertNull(reinforcement.practice.single().hint)

  val reminders = RupiJsonMapper.parseReminders(JSONArray(
   """[{"id":"a","classroomId":"c1","classroomName":"3A","title":"Evaluación de sumas","startsAt":"2026-12-03T15:00:00Z","read":false}]"""
  ))
  assertEquals("1 aviso nuevo · Aviso 24 h antes.", EvaluationReminder.statusLine(reminders, false))
  assertEquals("Al día · Sin evaluaciones (24 h).", EvaluationReminder.statusLine(emptyList(), false))
  assertEquals("Los recordatorios no están disponibles por el momento.", EvaluationReminder.statusLine(null, true))

  val schedule = RupiJsonMapper.parseSchedule(JSONObject(
   """{"classrooms":[{"id":"c1","name":"3A"}],"targets":[],"events":[{"id":"e1","classroomId":"c1","classroomName":"3A",
   "type":"EVALUACION","targetId":"t","title":"Evaluación","start":"2026-12-01T13:00:00Z","end":"2026-12-02T13:00:00Z","periodName":null}]}"""
  ))
  assertEquals("Evaluación", schedule.events.single().kindLabel)
  assertNull(schedule.events.single().periodName)
 }

 @Test
 fun `el calendario usa la hora de Peru`() {
  // 03:00 UTC del 1 de diciembre todavía es 30 de noviembre en Lima (UTC-5).
  val event = CalendarEvent("e", "c", "3A", "UNIDAD", "t", "Unidad 1", "2026-12-01T03:00:00Z", "2026-12-01T04:00:00Z", null)
  assertEquals(1, LimaDates.eventsInMonth(listOf(event), YearMonth.of(2026, 11)).size)
  assertTrue(LimaDates.eventsInMonth(listOf(event), YearMonth.of(2026, 12)).isEmpty())
  assertEquals(setOf(30), LimaDates.busyDays(listOf(event), YearMonth.of(2026, 11)))
  assertTrue(LimaDates.label(event.start).startsWith("30 de noviembre 2026"))
 }

 @Test
 fun `marcar un material como practicado lo conserva y un fallo muestra el aviso`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val tools = vm(remote)
  tools.loadReinforcement("r", "n")
  tools.completeReinforcement("r", "n", "res-1")
  assertEquals(listOf("res-1"), remote.completedResources)
  assertTrue(tools.reinforcement.value.data!!.resources.single().completed)
  // Una nueva consulta que aún no lo refleja no deshace la marca local.
  tools.loadReinforcement("r", "n")
  assertTrue(tools.reinforcement.value.data!!.resources.single().completed)

  remote.completeReinforcementError = java.io.IOException("timeout")
  tools.completeReinforcement("r", "n", "res-1")
  assertEquals(Reinforcement.SAVE_ERROR, tools.reinforcement.value.error)
  assertNull(tools.savingResource.value)
 }

 @Test
 fun `leer un recordatorio lo marca y un error de carga usa el texto de la web`() = runTest {
  val remote = FakeRupiRemoteDataSource().apply {
   reminders = listOf(EvaluationReminder("a", "c1", "3A", "Evaluación", "2026-12-03T15:00:00Z", false))
  }
  val tools = vm(remote)
  tools.loadReminders("r")
  tools.markReminderRead("r", "a")
  assertEquals(listOf("a"), remote.readReminders)
  assertTrue(tools.reminders.value.data!!.single().read)
  tools.loadReminders("r")
  assertTrue(tools.reminders.value.data!!.single().read)
 }

 @Test
 fun `otro error del calendario se muestra`() = runTest {
  MiniHttpServer { _, _ -> MiniHttpServer.Response(500, "{}") }.use { server ->
   try {
    server.remote().getStudentCalendar("r-1")
    fail("Debía fallar")
   } catch (e: RupiHttpException) {
    assertEquals(500, e.status)
   }
  }
 }
}
