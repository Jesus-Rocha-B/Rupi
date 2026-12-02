package pe.rupi.mobile.data.model

import java.text.Normalizer
import java.util.Locale

/** Libro oficial del MINEDU para el grado y área de la ruta (`GET .../study-resources`). */
data class OfficialStudyResource(
 val grade: Int,
 val areaCode: String,
 val title: String,
 val publisher: String,
 val year: Int,
 val sourceUrl: String,
 val note: String
)

/** Paquete descargado: bytes ya verificados con `X-Rupi-Paquete-Sha256` y nombre sugerido por el servidor. */
class DownloadedPackage(val bytes: ByteArray, val contentDisposition: String?)

/** Algo que se puede descargar: una unidad (`units/{key}/package`) o una parada (`nodes/{id}/package`). */
data class DownloadItem(
 val key: String,
 val title: String,
 val code: String?,
 val stops: Int,
 val isNode: Boolean
)

/** Estado de cada descarga, como `Status` de UnitDownloadPanel.tsx. */
sealed interface DownloadStatus {
 data object Loading : DownloadStatus
 data class Done(val fileName: String, val savedWhere: String) : DownloadStatus
 data class Failed(val message: String) : DownloadStatus
}

/** Reglas de unitDownloads.ts y UnitDownloadPanel.tsx. */
object UnitDownloads {
 const val LOOSE_UNIT_KEY = "otras"
 const val INCOMPLETE = "El archivo llegó incompleto. Vuelve a descargarlo."
 const val TIMEOUT = "La descarga tardó mucho. Revisa tu conexión e inténtalo otra vez."
 const val GENERIC = "No pudimos preparar tu paquete. Inténtalo otra vez en un ratito."
 const val RESOURCES_ERROR = "No pudimos consultar las fuentes oficiales en este momento."

 /** Unidades del mapa que se pueden descargar; sin unidades, el cuaderno completo de la ruta. */
 fun units(detail: RouteDetail): List<DownloadItem> {
  val list = detail.unitGroups.map { unit ->
   DownloadItem(
    key = unit.id ?: LOOSE_UNIT_KEY,
    title = unit.title,
    code = if (unit.id != null && unit.code != null && unit.code != "OTRAS") unit.code else null,
    stops = unit.nodes.size,
    isNode = false
   )
  }.filter { it.stops > 0 }
  if (list.isNotEmpty()) return list
  val total = detail.unitGroups.sumOf { it.nodes.size } + detail.ungroupedNodes.size
  return listOf(
   DownloadItem(LOOSE_UNIT_KEY, "Cuaderno completo de ${detail.route.areaName.ifBlank { "la ruta" }}", null, total, false)
  )
 }

 fun nodes(detail: RouteDetail): List<DownloadItem> =
  (detail.unitGroups.flatMap { it.nodes } + detail.ungroupedNodes)
   .sortedBy { it.sequence }
   .map { DownloadItem(it.id, "Parada ${it.sequence} · ${it.title}", null, 1, true) }

 /** Nombre del archivo según Content-Disposition; si no viene, uno seguro a partir del respaldo. */
 fun fileName(header: String?, fallback: String): String {
  Regex("filename\\*=UTF-8''([^;]+)", RegexOption.IGNORE_CASE).find(header.orEmpty())?.groupValues?.get(1)?.let { encoded ->
   try {
    return safeName(java.net.URLDecoder.decode(encoded.trim(), "UTF-8"))
   } catch (_: Exception) {
   }
  }
  Regex("filename=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE).find(header.orEmpty())?.groupValues?.get(1)?.let {
   return safeName(it.trim())
  }
  val ascii = Normalizer.normalize(fallback, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
  val safe = ascii.replace(Regex("[^A-Za-z0-9._-]+"), "-").replace(Regex("-+"), "-").trim('-').lowercase(Locale.ROOT)
  return "${safe.ifEmpty { "rupi-unidad" }}.zip"
 }

 /** Un nombre que viene del servidor nunca debe salir de la carpeta de descargas. */
 private fun safeName(name: String): String {
  val base = name.substringAfterLast('/').substringAfterLast('\\').replace(Regex("[\\u0000-\\u001f]"), "")
  return base.takeIf { it.isNotBlank() && it != "." && it != ".." } ?: "rupi-unidad.zip"
 }
}
