package pe.rupi.mobile.data.model

import java.text.Normalizer
import java.time.LocalDate
import java.time.YearMonth

/** Enlace de la web que la app sabe abrir (mismo esquema que appPaths.ts de la web). */
sealed interface DeepLink {
 /** /mi-camino/<slug o id>; ref vacío = Mi Camino. */
 data class Camino(val ref: String) : DeepLink
 /** /perfil/<alias>; alias vacío = mi perfil. */
 data class Profile(val alias: String) : DeepLink
 /** /reto-diario/<D-M-AAAA>; date vacío = el reto de hoy. */
 data class DailyChallenge(val date: String) : DeepLink
 /** /repaso/<slug de la parada>; slug vacío = la lista de temas. */
 data class Review(val slug: String) : DeepLink
 data object Login : DeepLink
}

/**
 * Lectura de los enlaces `https://<servidor>/mi-camino/…`, `/perfil/…`, `/reto-diario/…`, `/repaso/…` y `/login`,
 * con las mismas reglas de slug que appPaths.ts (y RouteSlugs del backend). La app no depende de que el
 * servidor acepte slugs: los compara con las rutas y paradas que ya cargó.
 */
object DeepLinks {
 private const val MAX_ALIAS_LENGTH = 30
 private const val MAX_NODE_SLUG_LENGTH = 60
 private const val MAX_SEGMENT_LENGTH = 120

 const val ROUTE_NOT_FOUND =
  "No encontramos esta ruta. Revisa que el enlace esté bien escrito. Puede que la ruta ya no esté disponible o que no estés inscrito."
 const val PROFILE_NOT_FOUND = "No encontramos este perfil. Ese enlace no corresponde a tu cuenta o el perfil no existe."
 const val CHALLENGE_NOT_FOUND = "No hay reto para esa fecha. Revisa la fecha del enlace. Cada día Rupi trae un reto nuevo."
 const val REVIEW_NOT_FOUND = "No encontramos este repaso. Revisa que el enlace esté bien escrito o que la parada siga disponible."
 const val LOGIN_FIRST = "Inicia sesión para abrir el enlace."

 private fun slugify(text: String?, maxLength: Int): String {
  if (text.isNullOrEmpty()) return ""
  val slug = Normalizer.normalize(text, Normalizer.Form.NFD)
   .replace(Regex("\\p{M}+"), "")
   .lowercase()
   .replace(Regex("[^a-z0-9]+"), "-")
   .trim('-')
  return if (slug.length > maxLength) slug.take(maxLength).trimEnd('-') else slug
 }

 /** "Ana Gómez_2" → "ana-gomez-2" (máx. 30), como slugifyAlias. */
 fun slugifyAlias(text: String?): String = slugify(text, MAX_ALIAS_LENGTH)

 /** "Parada 1: Números mágicos" → "numeros-magicos"; sin título, parada-<n>. */
 fun nodeSlug(title: String?, sequence: Int): String {
  val withoutPrefix = (title ?: "").replace(Regex("^\\s*parada\\s*\\d+\\s*[:.\\-–—]?\\s*", RegexOption.IGNORE_CASE), "")
  return slugify(withoutPrefix, MAX_NODE_SLUG_LENGTH).ifEmpty { "parada-$sequence" }
 }

 /** id → slug de todas las paradas de una ruta; si se repite, la segunda lleva -2, la tercera -3… */
 fun buildNodeSlugs(nodes: List<RouteNode>): Map<String, String> {
  val result = LinkedHashMap<String, String>()
  val used = HashSet<String>()
  for (node in nodes.sortedBy { it.sequence }) {
   val base = nodeSlug(node.title, node.sequence)
   var slug = base
   var n = 2
   while (slug in used) slug = "$base-${n++}"
   used += slug
   result[node.id] = slug
  }
  return result
 }

 /** "02-12-2026" o "2-12-2026" → "2-12-2026"; null si no es una fecha real. */
 fun normalizeChallengeDate(raw: String?): String? {
  val match = Regex("^(\\d{1,2})-(\\d{1,2})-(\\d{4})$").find(raw ?: "") ?: return null
  val (day, month, year) = match.destructured.toList().map { it.toInt() }
  if (month !in 1..12 || day < 1) return null
  if (day > YearMonth.of(year, month).lengthOfMonth()) return null
  return "$day-$month-$year"
 }

 /** "2026-12-02" (de la API) → "2-12-2026"; si no es válida, la fecha de [today]. */
 fun challengeDateFromIso(iso: String?, today: LocalDate = LocalDate.now()): String {
  val match = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").find(iso ?: "")
  val fromApi = match?.let { normalizeChallengeDate("${it.groupValues[3]}-${it.groupValues[2]}-${it.groupValues[1]}") }
  return fromApi ?: "${today.dayOfMonth}-${today.monthValue}-${today.year}"
 }

 private fun decode(segment: String): String = try {
  java.net.URLDecoder.decode(segment.replace("+", "%2B"), "UTF-8")
 } catch (_: Exception) {
  segment
 }

 /** Ruta del enlace → vista de la app, igual que parseAppPath; null si no es una ruta conocida. */
 fun parse(path: String?): DeepLink? {
  val parts = (path ?: "").split('/').filter { it.isNotEmpty() }.map(::decode)
  if (parts.isEmpty() || parts.any { it.length > MAX_SEGMENT_LENGTH || it.any { c -> c.code < 0x20 } }) return null
  val first = parts[0]
  val rest = parts.drop(1)
  return when {
   rest.size > 1 -> null
   first == "mi-camino" -> DeepLink.Camino(rest.firstOrNull().orEmpty())
   first == "perfil" -> DeepLink.Profile(rest.firstOrNull().orEmpty())
   first == "reto-diario" -> DeepLink.DailyChallenge(rest.firstOrNull().orEmpty())
   first == "repaso" -> DeepLink.Review(rest.firstOrNull().orEmpty())
   first == "login" && rest.isEmpty() -> DeepLink.Login
   else -> null
  }
 }

 /**
  * Solo se aceptan enlaces https del servidor configurado (`rupiServerUrl`); sin servidor https configurado
  * la app no abre enlaces.
  */
 fun fromUri(scheme: String?, host: String?, path: String?, expectedHost: String): DeepLink? {
  if (expectedHost.isBlank()) return null
  if (!scheme.equals("https", ignoreCase = true)) return null
  if (!host.equals(expectedHost, ignoreCase = true)) return null
  return parse(path)
 }

 /** La ruta del enlace entre las ya cargadas: por slug o por versionRouteId. */
 fun findRoute(routes: List<LearningRouteSummary>, ref: String): LearningRouteSummary? {
  if (ref.isBlank()) return null
  return routes.firstOrNull { !it.slug.isNullOrBlank() && it.slug.equals(ref, ignoreCase = true) }
   ?: routes.firstOrNull { it.versionRouteId.equals(ref, ignoreCase = true) }
 }

 /** true si el alias del enlace no es el del estudiante (sin nombre de usuario conocido no se puede saber). */
 fun isForeignProfile(linkAlias: String, myUsername: String?): Boolean {
  val mine = slugifyAlias(myUsername)
  return mine.isNotEmpty() && linkAlias.isNotEmpty() && slugifyAlias(linkAlias) != mine
 }
}
