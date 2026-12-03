package pe.rupi.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import pe.rupi.mobile.data.local.OfflinePackages
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class OfflinePackagesTest {
 @get:Rule
 val temp = TemporaryFolder()

 private fun zip(vararg entries: Pair<String, String>): ByteArray {
  val out = ByteArrayOutputStream()
  ZipOutputStream(out).use { zip ->
   entries.forEach { (name, body) ->
    zip.putNextEntry(ZipEntry(name))
    zip.write(body.toByteArray())
    zip.closeEntry()
   }
  }
  return out.toByteArray()
 }

 @Test
 fun `guarda solo los pdf del paquete con su nombre para leer`() {
  val store = OfflinePackages(temp.root)
  val guide = store.save(
   "ruta-1", "u1", false, "Unidad 1", "Matemática 3.º",
   zip(
    "repaso-rupi.pdf" to "%PDF repaso",
    "guia-de-estudio.pdf" to "%PDF guia",
    "ABRIR.html" to "<html>",
    "manifest.json" to "{}"
   )
  )
  assertEquals(listOf("Guía de estudio", "Repaso Rupi"), guide.documents.map { it.label })
  assertEquals("Unidad 1", guide.title)
  assertEquals(listOf(guide.id), store.list().map { it.id })
 }

 @Test
 fun `un zip no puede escribir fuera de la carpeta de la guia`() {
  val store = OfflinePackages(temp.root)
  val guide = store.save("r", "u", false, "U", "", zip("../../fuera.pdf" to "%PDF x"))
  assertFalse(File(temp.root, "fuera.pdf").exists())
  assertTrue(guide.documents.single().file.canonicalPath.startsWith(File(temp.root, "mochila").canonicalPath))
 }

 @Test
 fun `descargar otra vez reemplaza la copia y borrar la quita`() {
  val store = OfflinePackages(temp.root)
  store.save("r", "u", true, "Parada", "", zip("guia-de-estudio.pdf" to "%PDF uno"))
  val second = store.save("r", "u", true, "Parada", "", zip("guia-de-estudio.pdf" to "%PDF dos"))
  assertEquals(1, store.list().size)
  assertEquals("%PDF dos", second.documents.single().file.readText())
  store.delete(second.id)
  assertNull(store.find(second.id))
 }

 @Test(expected = IllegalArgumentException::class)
 fun `un paquete sin pdf no se guarda`() {
  OfflinePackages(temp.root).save("r", "u", false, "U", "", zip("ABRIR.html" to "<html>"))
 }
}
