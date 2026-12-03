package pe.rupi.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.rupi.mobile.data.model.*
import pe.rupi.mobile.ui.screens.lessonRecallCards
import pe.rupi.mobile.ui.state.LessonUiState

class LessonRecallCardsTest {
 @Test fun usesOnlyUsableQuestionsFromTheRequestedStop() {
  val route = LearningRouteSummary("r", "Medidas")
  val node = RouteNode("n", "Medimos el camino", 1, RouteNodeState.COMPLETADO)
  val question = LessonQuestion("q", "¿Con qué medimos?", "", listOf(QuestionOption("a", "Una regla")))
  val lesson = LessonDetail("activity", node.title, null, "COMPLETADO", emptyList(), listOf(
   question, question.copy(id = "other", explanation = "Un metro equivale a cien centímetros."), question.copy(id = "empty")
  ))
  val state = LessonUiState(route = route, node = node, lesson = lesson,
   answers = mapOf("q" to QuestionFeedback("q", true, "a", "La regla tiene una escala.")))
  val topic = StudyTopic("r", "n", node.title, route.title)
  assertEquals(listOf("Una regla\n\nLa regla tiene una escala.", "Un metro equivale a cien centímetros."),
   lessonRecallCards(topic, state).map { it.answer })
  assertTrue(lessonRecallCards(topic.copy(nodeId = "otra"), state).isEmpty())
 }
}
