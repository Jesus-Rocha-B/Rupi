package pe.rupi.mobile

import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pe.rupi.mobile.data.model.LearningRouteSummary
import pe.rupi.mobile.data.model.LessonQuestion
import pe.rupi.mobile.data.model.NodeReview
import pe.rupi.mobile.data.model.QuestionOption
import pe.rupi.mobile.data.model.ReviewAnswer
import pe.rupi.mobile.data.model.ReviewSubjects
import pe.rupi.mobile.data.model.ReviewTopic
import pe.rupi.mobile.data.model.RouteNode
import pe.rupi.mobile.data.model.RouteNodeState
import pe.rupi.mobile.data.remote.RupiJsonMapper
import pe.rupi.mobile.data.remote.SessionClientHolder
import pe.rupi.mobile.data.repository.DefaultAuthRepository
import pe.rupi.mobile.data.repository.DefaultLearningRepository
import pe.rupi.mobile.ui.viewmodel.RouteToolsViewModel

/** Repaso por parada como ReviewLibrary.tsx (`GET .../nodes/{node}/review`). */
class NodeReviewTest {

 @get:Rule
 val mainDispatcherRule = MainDispatcherRule()

 private fun question(id: String) = LessonQuestion(id, "¿$id?", "", listOf(QuestionOption("$id-a", "A"), QuestionOption("$id-b", "B")))

 @Test
 fun `las materias de repaso se reconocen por codigo o nombre`() {
  assertEquals("MATEMATICA", ReviewSubjects.subjectOf("MAT"))
  assertEquals("MATEMATICA", ReviewSubjects.subjectOf("Matemática"))
  assertEquals("COMUNICACION", ReviewSubjects.subjectOf("Comunicación"))
  assertEquals("CYT", ReviewSubjects.subjectOf("Ciencia y Tecnología"))
  assertNull(ReviewSubjects.subjectOf("Arte y Cultura"))
 }

 @Test
 fun `el buscador ignora tildes y mayusculas`() {
  val route = LearningRouteSummary("r", "Números del Perú", areaName = "Matemática")
  val topics = listOf(
   ReviewTopic(route, RouteNode("n1", "Fracciones", 1, RouteNodeState.COMPLETADO), "MATEMATICA"),
   ReviewTopic(LearningRouteSummary("r2", "Cuentos", areaName = "Comunicación"), RouteNode("n2", "Leyendas", 1, RouteNodeState.COMPLETADO), "COMUNICACION")
  )
  assertEquals(1, ReviewSubjects.filter(topics, null, "numeros").size)
  assertEquals("n2", ReviewSubjects.filter(topics, "COMUNICACION", "").single().node.id)
  assertTrue(ReviewSubjects.filter(topics, "CYT", "").isEmpty())
 }

 @Test
 fun `cada vuelta muestra tres preguntas que rotan`() {
  val bank = (1..5).map { question("q$it") }
  val review = NodeReview(bank, emptyMap())
  assertEquals(listOf("q1", "q2", "q3"), review.practiceSet(0).map { it.id })
  assertEquals(listOf("q5", "q1", "q2"), review.practiceSet(4).map { it.id })
  assertEquals(2, NodeReview(bank.take(2), emptyMap()).practiceSet(7).size)
 }

 @Test
 fun `lee preguntas y respuestas del repaso`() {
  val json = JSONObject(
   """{"questions":[{"id":"q1","sequence":1,"type":"OPCION","statement":"¿2+2?","explanation":"Suma","points":1,
   "options":[{"id":"o1","sequence":1,"text":"4"},{"id":"o2","sequence":2,"text":"5"}]},
   {"id":"q2","statement":"¿Sin respuesta?","options":[]}],
   "feedback":{"q1":{"correctOptionId":"o1","explanation":"Dos más dos es cuatro"}}}"""
  )
  val review = RupiJsonMapper.parseNodeReview(json)
  assertEquals(2, review.questions.size)
  assertEquals(ReviewAnswer("o1", "Dos más dos es cuatro"), review.answers["q1"])
  assertEquals(listOf("q1"), review.usable.map { it.id })
 }

 @Test
 fun `los temas son las paradas completadas de las materias de repaso`() = runTest {
  val remote = FakeRupiRemoteDataSource().apply {
   routeDetailNodes = mapOf(
    "mat" to listOf(
     RouteNode("n2", "Restas", 2, RouteNodeState.COMPLETADO),
     RouteNode("n1", "Sumas", 1, RouteNodeState.COMPLETADO),
     RouteNode("n3", "Multiplicar", 3, RouteNodeState.DISPONIBLE)
    )
   )
  }
  val repo = DefaultLearningRepository(remote)
  val topics = repo.getReviewTopics(
   listOf(
    LearningRouteSummary("mat", "Matemática 3", areaName = "Matemática", completedNodes = 2, totalNodes = 3),
    LearningRouteSummary("art", "Arte", areaName = "Arte y Cultura", completedNodes = 1, totalNodes = 2),
    LearningRouteSummary("com", "Comunicación", areaName = "Comunicación", completedNodes = 0, totalNodes = 4)
   )
  )
  assertEquals(listOf("n1", "n2"), topics.map { it.node.id })
  assertTrue(topics.all { it.subjectCode == "MATEMATICA" })
 }

 @Test
 fun `abrir otro repaso de la misma materia avanza la vuelta y un fallo muestra el aviso de la web`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val tools = RouteToolsViewModel(DefaultLearningRepository(remote), DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource()))
  val route = LearningRouteSummary("r", "Matemática", areaName = "Matemática")
  val topic = ReviewTopic(route, RouteNode("n1", "Sumas", 1, RouteNodeState.COMPLETADO), "MATEMATICA")
  tools.loadReview(topic, force = true)
  assertEquals(0, tools.reviewRound)
  tools.loadReview(topic, force = true)
  assertEquals(1, tools.reviewRound)
  assertEquals(listOf("r" to "n1", "r" to "n1"), remote.reviewCalls)

  remote.reviewHandler = { _, _ -> throw java.io.IOException("timeout") }
  tools.loadReview(topic, force = true)
  assertEquals(ReviewSubjects.REVIEW_ERROR, tools.review.value.error)
 }
}
