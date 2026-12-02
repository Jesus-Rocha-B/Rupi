package pe.rupi.mobile.data.model

import java.net.URLEncoder

/** Un roadmap del catálogo (`GET student/learning-routes/search`), con los mismos campos que usa la web. */
data class RouteSearchResult(
 val versionRouteId: String,
 val title: String,
 val description: String = "",
 val gradeNumber: Int = 0,
 val gradeName: String = "",
 val areaCode: String = "",
 val areaName: String = "",
 val totalNodes: Int = 0,
 val isEnrolled: Boolean = false,
 val enrollmentState: String = "",
 val category: String = "OFICIAL",
 val authorName: String = ""
) {
 val isCommunity: Boolean
  get() = category.equals("COMUNIDAD", ignoreCase = true)

 fun toSummary(): LearningRouteSummary = LearningRouteSummary(
  versionRouteId = versionRouteId,
  title = title,
  gradeName = gradeName,
  areaName = areaName,
  totalNodes = totalNodes,
  category = category,
  authorName = authorName
 )
}

data class RouteSearchResponse(
 val query: String,
 val suggestedSubjects: List<String>,
 val routes: List<RouteSearchResult>,
 val totalResults: Int
)

/**
 * Filtros del catálogo, con los mismos parámetros de query que `searchAlternativeRoutes` de la web:
 * `q`, `grade`, `area` y `limit` (la web pide 50 en Explorar).
 */
data class RouteSearchFilters(
 val query: String = "",
 val grade: Int? = null,
 val area: String? = null,
 val limit: Int = 50
) {
 fun toQueryString(): String {
  val params = mutableListOf<String>()
  val q = query.trim()
  if (q.isNotEmpty()) params += "q=" + encode(q)
  if (grade != null) params += "grade=$grade"
  if (!area.isNullOrBlank()) params += "area=" + encode(area)
  if (limit > 0) params += "limit=$limit"
  return if (params.isEmpty()) "" else "?" + params.joinToString("&")
 }

 companion object {
  fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())
 }
}

/** Pestañas, grados y materias de Explorar, iguales a ExploreRoadmapsView.tsx. */
object ExploreCatalog {
 val OFFICIAL_AREA_CODES = setOf("COM", "MAT", "CYT")

 val AREAS: List<Pair<String, String>> = listOf(
  "COM" to "Comunicación",
  "MAT" to "Matemática",
  "CYT" to "Ciencia y Tecnología",
  "SOC" to "Personal Social",
  "ART" to "Arte y Cultura",
  "REL" to "Educación Religiosa",
  "EFI" to "Educación Física",
  "ING" to "Inglés",
  "TOE" to "Tutoría",
  "TIC" to "Computación TIC"
 )

 const val CATALOG_ERROR = "No pudimos cargar el catálogo de roadmaps. Revisa tu conexión e intenta de nuevo."

 fun areasFor(community: Boolean): List<Pair<String, String>> =
  if (community) AREAS else AREAS.filter { it.first in OFFICIAL_AREA_CODES }

 /** Mismo criterio que la web: Comunidad incluye rutas de autores que no son RUPI. */
 fun filterByTab(results: List<RouteSearchResult>, community: Boolean): List<RouteSearchResult> =
  if (!community) results.filter { !it.isCommunity }
  else results.filter { it.isCommunity || (it.authorName.isNotBlank() && !it.authorName.contains("RUPI")) }
}
