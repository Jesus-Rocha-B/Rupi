package pe.rupi.mobile

import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pe.rupi.mobile.data.model.*
import pe.rupi.mobile.ui.screens.TutorSession

class TutorStopContextTest {
 @After fun clear() = TutorSession.clear()

 @Test fun preparesStopBeforeFirstQuestionAndKeepsConversationsSeparate() {
  val route = LearningRouteSummary("r", "La plaza", "Segundo", "Matemática")
  val node = RouteNode("a", "Contamos pasos", 2, RouteNodeState.COMPLETADO)
  val lesson = LessonDetail("lesson", node.title, "Compara dos decenas.", "COMPLETADO", emptyList(), emptyList())
  TutorSession.openStop(route, node, lesson)
  val key = requireNotNull(TutorSession.selectedKey)
  val prompt = TutorSession.requestHistory(key).single().second
  listOf("Contamos pasos", "Segundo", "Matemática", "Compara dos decenas.").forEach { assertTrue(prompt.contains(it)) }
  TutorSession.add(key, "user", "Mi duda")
  TutorSession.openStop(route, node.copy(id = "b", title = "Restamos"), null)
  val other = TutorSession.requestHistory(requireNotNull(TutorSession.selectedKey)).single().second
  assertTrue(other.contains("Restamos"))
  assertFalse(other.contains("Contamos pasos"))
  assertTrue(TutorSession.requestHistory(TutorSession.GENERAL).isEmpty())
 }
}
