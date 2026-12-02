package pe.rupi.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.rupi.mobile.data.model.LearningRouteSummary

/** Escuela y Comunidad se deciden por la categoría del servidor (como en la web), no por el título. */
class RoadmapCategoryTest {
 @Test
 fun `la categoria del servidor manda y no el titulo`() {
  val docente = LearningRouteSummary("1", "Taller de Cuentos y Mitos Andinos", category = "COMUNIDAD", authorName = "Prof. Carlos")
  val oficialConPalabra = LearningRouteSummary("2", "Personal Social: Historia de Nuestra Comunidad", category = "OFICIAL")
  assertTrue(docente.isCommunity)
  assertFalse(oficialConPalabra.isCommunity)
 }

 @Test
 fun `sin categoria se considera oficial y la comparacion no distingue mayusculas`() {
  assertFalse(LearningRouteSummary("3", "Ruta").isCommunity)
  assertTrue(LearningRouteSummary("4", "Ruta", category = "comunidad").isCommunity)
  assertEquals("OFICIAL", LearningRouteSummary("5", "Ruta").category)
 }

 @Test
 fun `una ruta esta completa cuando hizo todas sus paradas`() {
  assertTrue(LearningRouteSummary("6", "Ruta", completedNodes = 6, totalNodes = 6).isCompleted)
  assertFalse(LearningRouteSummary("7", "Ruta", completedNodes = 2, totalNodes = 6).isCompleted)
  assertFalse(LearningRouteSummary("8", "Ruta", completedNodes = 0, totalNodes = 0).isCompleted)
 }
}
