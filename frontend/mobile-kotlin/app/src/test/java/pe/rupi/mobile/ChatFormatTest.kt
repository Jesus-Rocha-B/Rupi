package pe.rupi.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.rupi.mobile.ui.components.ChatFormat

class ChatFormatTest {
 @Test
 fun `quita los asteriscos y marca la negrita`() {
  val parsed = ChatFormat.parse("El resultado es **29**. **En la vida real:** monedas")
  assertEquals("El resultado es 29. En la vida real: monedas", parsed.text)
  assertEquals(listOf(16..17, 20..35), parsed.bold)
  assertEquals("29", parsed.text.substring(parsed.bold[0].first, parsed.bold[0].last + 1))
 }

 @Test
 fun `las listas con guion salen con vineta y una marca sin cerrar queda como texto`() {
  val parsed = ChatFormat.parse("Pistas:\n- Suma las unidades\n- Luego las **decenas\n* otra")
  assertEquals("Pistas:\n• Suma las unidades\n• Luego las **decenas\n• otra", parsed.text)
  assertTrue(parsed.bold.isEmpty())
 }
}
