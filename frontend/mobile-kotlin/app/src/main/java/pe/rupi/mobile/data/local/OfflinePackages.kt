package pe.rupi.mobile.data.local

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Locale
import java.util.zip.ZipInputStream

/** Un PDF de una guía guardada (guía de estudio, repaso Rupi o material del docente). */
data class OfflineDocument(val label: String, val file: File)

/** Guía de la Mochila guardada dentro de la app para abrirla sin internet. */
data class OfflinePackage(
 val id: String,
 val title: String,
 val routeTitle: String,
 val savedAtMillis: Long,
 val sizeBytes: Long,
 val documents: List<OfflineDocument>
)

/**
 * Copia privada de los paquetes de la Mochila: del ZIP solo se guardan sus PDF (lo que se puede leer en la
 * tableta), en `files/mochila/<id>/` junto a un `guia.json` con su nombre. Bajar la misma unidad otra vez
 * reemplaza la copia anterior.
 */
class OfflinePackages(filesDir: File) {
 private val root = File(filesDir, "mochila")

 fun save(routeId: String, itemKey: String, isNode: Boolean, title: String, routeTitle: String, zip: ByteArray): OfflinePackage {
  val id = idFor(routeId, itemKey, isNode)
  val target = folder(id)
  val staging = File(root, "$id.tmp")
  staging.deleteRecursively()
  staging.mkdirs()
  try {
   val docs = JSONArray()
   var total = 0L
   ZipInputStream(ByteArrayInputStream(zip)).use { input ->
    var entry = input.nextEntry
    while (entry != null) {
     // Solo el nombre del archivo, nunca su ruta: un ZIP no puede escribir fuera de la carpeta de la guía.
     val name = entry.name.substringAfterLast('/').substringAfterLast('\\')
     if (!entry.isDirectory && name.lowercase(Locale.ROOT).endsWith(".pdf") && !name.startsWith(".")) {
      val safe = sanitize(name.dropLast(4)).ifBlank { "documento" } + ".pdf"
      val out = File(staging, safe)
      if (!out.exists()) {
       out.outputStream().use { stream ->
        val buffer = ByteArray(16 * 1024)
        var written = 0L
        while (true) {
         val read = input.read(buffer)
         if (read < 0) break
         written += read
         require(written <= MAX_PDF_BYTES) { "El archivo de la guía es demasiado grande." }
         stream.write(buffer, 0, read)
        }
        total += written
       }
       docs.put(JSONObject().put("file", safe).put("label", labelFor(safe)))
      }
     }
     input.closeEntry()
     entry = input.nextEntry
    }
   }
   require(docs.length() > 0) { "El paquete no trae guías para leer." }
   val meta = JSONObject()
    .put("title", title)
    .put("routeTitle", routeTitle)
    .put("savedAt", System.currentTimeMillis())
    .put("size", total)
    .put("documents", docs)
   File(staging, META).writeText(meta.toString(), Charsets.UTF_8)
   target.deleteRecursively()
   check(staging.renameTo(target)) { "No pudimos guardar la guía en Rupi." }
  } catch (e: Exception) {
   staging.deleteRecursively()
   throw e
  }
  return read(target) ?: error("No pudimos guardar la guía en Rupi.")
 }

 /** Guías guardadas, de la más reciente a la más antigua. Las carpetas dañadas se ignoran. */
 fun list(): List<OfflinePackage> =
  root.listFiles { file -> file.isDirectory && !file.name.endsWith(".tmp") }
   .orEmpty()
   .mapNotNull { read(it) }
   .sortedByDescending { it.savedAtMillis }

 fun find(id: String): OfflinePackage? = folder(id).takeIf { it.isDirectory }?.let { read(it) }

 fun delete(id: String) {
  folder(id).deleteRecursively()
 }

 private fun read(dir: File): OfflinePackage? = runCatching {
  val meta = JSONObject(File(dir, META).readText(Charsets.UTF_8))
  val docs = meta.getJSONArray("documents")
  val documents = List(docs.length()) { i ->
   val doc = docs.getJSONObject(i)
   OfflineDocument(doc.getString("label"), File(dir, File(doc.getString("file")).name))
  }.filter { it.file.isFile }
  if (documents.isEmpty()) return null
  OfflinePackage(
   id = dir.name,
   title = meta.optString("title"),
   routeTitle = meta.optString("routeTitle"),
   savedAtMillis = meta.optLong("savedAt"),
   sizeBytes = meta.optLong("size"),
   documents = documents.sortedBy { order(it.file.name) }
  )
 }.getOrNull()

 private fun folder(id: String): File = File(root, sanitize(id))

 companion object {
  private const val META = "guia.json"
  private const val MAX_PDF_BYTES = 20L * 1024 * 1024

  fun idFor(routeId: String, itemKey: String, isNode: Boolean): String =
   sanitize(routeId) + "_" + (if (isNode) "parada_" else "unidad_") + sanitize(itemKey)

  internal fun sanitize(raw: String): String =
   raw.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9_-]+"), "-").trim('-').take(80)

  internal fun labelFor(fileName: String): String = when (fileName.removeSuffix(".pdf")) {
   "guia-de-estudio" -> "Guía de estudio"
   "repaso-rupi" -> "Repaso Rupi"
   else -> fileName.removeSuffix(".pdf").replace('-', ' ').replace('_', ' ')
    .replaceFirstChar { it.titlecase(Locale.forLanguageTag("es-PE")) }
  }

  private fun order(fileName: String): Int = when (fileName) {
   "guia-de-estudio.pdf" -> 0
   "repaso-rupi.pdf" -> 1
   else -> 2
  }

  /** «2,4 MB» o «850 KB», para que se vea cuánto espacio ocupa cada guía. */
  fun sizeText(bytes: Long): String =
   if (bytes >= 1024 * 1024) String.format(Locale.forLanguageTag("es-PE"), "%.1f MB", bytes / (1024.0 * 1024.0))
   else "${maxOf(1, bytes / 1024)} KB"
 }
}
