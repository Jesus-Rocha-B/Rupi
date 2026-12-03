package pe.rupi.mobile.ui.screens

import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.ExploreCatalog
import pe.rupi.mobile.data.model.RouteSearchResult
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.viewmodel.ExploreUiState

/** Acciones de Explorar roadmaps, para no atar la pantalla al ViewModel. */
class ExploreActions(
 val onTab: (community: Boolean) -> Unit,
 val onQuery: (String) -> Unit,
 val onGrade: (Int?) -> Unit,
 val onArea: (String?) -> Unit,
 val onRetry: () -> Unit,
 val onOpenRoute: (RouteSearchResult) -> Unit,
 val onJoinByCode: (String) -> Unit
)

/** Partes fijas de Explorar: el buscador no se vuelve a crear al llegar resultados (no pierde el foco). */
class ExploreViews(
 val search: EditText,
 val codeCard: View,
 val dynamicHost: LinearLayout
)

/**
 * Explorar roadmaps, igual que ExploreRoadmapsView.tsx: pestañas Roadmaps RUPI / Comunidad y Profesores,
 * buscador por tema con sugerencias de materias, filtros por grado y materia, y tarjetas para unirse o abrir.
 */
fun mountExploreScreen(scaffold: ScreenScaffold, initial: ExploreUiState, actions: ExploreActions): ExploreViews {
 scaffold.mountPage("Explorar roadmaps")
 lateinit var search: EditText
 lateinit var codeCard: View
 val host = LinearLayout(scaffold.context).apply { orientation = LinearLayout.VERTICAL }
 with(scaffold) {
  heroCard {
   chip("EXPLORAR", RupiUi.LEAF_SOFT, RupiUi.SOFT_LINE, RupiUi.FOREST, iconRes = R.drawable.ic_compass)
   text("¡Elige tu próxima gran aventura!", 22)
   muted("Descubre los caminos de aprendizaje oficiales creados por RUPI o accede a las rutas creadas por tus profesores para tu aula.")
  }
  search = input(
   label = "Buscar por tema",
   hintText = "Ej. suma, cuentos, animales, ecosistema",
   imeAction = EditorInfo.IME_ACTION_SEARCH
  ).apply {
   inputType = InputType.TYPE_CLASS_TEXT
   contentDescription = "Buscar roadmaps por tema o palabra clave"
   setText(initial.query)
   addTextChangedListener(object : TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
    override fun afterTextChanged(s: Editable?) = actions.onQuery(s?.toString().orEmpty())
   })
  }
  codeCard = card {
   text("¿Tienes un código de tu profesor?", 18)
   muted("Ingresa el código que te dio tu maestro o maestra para entrar a su roadmap escolar (por ejemplo, PROFCARLOS).")
   val code = input(label = "", hintText = "Escribe el código (ej. PROFCARLOS)", imeAction = EditorInfo.IME_ACTION_DONE).apply {
    contentDescription = "Código de clase del profesor"
    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    filters = arrayOf(InputFilter.LengthFilter(30), InputFilter.AllCaps())
   }
   button("Unirme al Roadmap", kind = RupiUi.Kind.TANGERINE, iconRes = R.drawable.ic_star) {
    val value = code.text.toString().trim().uppercase().filter { it.isLetterOrDigit() || it == '_' || it == '-' }
    if (value.length < 3) {
     scaffold.showLocalNotice("Ingresa un código de clase válido (mínimo 3 letras o números).", pe.rupi.mobile.ui.state.NoticeTone.ERROR)
    } else {
     actions.onJoinByCode(value)
    }
   }
  }
  addView(host, LinearLayout.LayoutParams(-1, -2))
 }
 val views = ExploreViews(search, codeCard, host)
 renderExploreResults(scaffold, views, initial, actions)
 return views
}

/** Vuelve a dibujar solo pestañas, filtros, sugerencias y resultados. */
fun renderExploreResults(scaffold: ScreenScaffold, views: ExploreViews, state: ExploreUiState, actions: ExploreActions) {
 views.codeCard.visibility = if (state.community) View.VISIBLE else View.GONE
 views.dynamicHost.removeAllViews()
 scaffold.into(views.dynamicHost) {
  exploreTabs(state.community, actions.onTab)

  if (state.suggestions.isNotEmpty() && state.query.isNotBlank()) {
   muted("Materias sugeridas")
   chipRow(state.suggestions.map { it to false }) { index ->
    val subject = state.suggestions[index]
    views.search.setText(subject)
    views.search.setSelection(subject.length)
   }
  }

  muted("Grado")
  val grades = listOf<Pair<String, Int?>>("Todos" to null) + (1..6).map { "$it.° Primaria" to it } + listOf("Sin grado" to 0)
  chipRow(grades.map { it.first to (it.second == state.grade) }) { index -> actions.onGrade(grades[index].second) }

  muted("Materia")
  val areas = listOf<Pair<String, String?>>("Todas las materias" to null) + ExploreCatalog.areasFor(state.community).map { it.second to it.first }
  chipRow(areas.map { it.first to (it.second == state.area) }) { index -> actions.onArea(areas[index].second) }

  state.error?.let { message ->
   card {
    feedback(message, pe.rupi.mobile.ui.state.NoticeTone.ERROR)
    button("Intentar de nuevo", kind = RupiUi.Kind.QUIET) { actions.onRetry() }
   }
  }

  val routes = state.visibleRoutes
  val tabName = if (state.community) "Comunidad y Profesores" else "Roadmaps RUPI"
  section(
   "Mostrando ${routes.size} ${if (routes.size == 1) "roadmap" else "roadmaps"} en $tabName",
   if (state.isLoading) "Buscando rutas…" else null
  )

  if (!state.isLoading && state.loaded && routes.isEmpty() && state.error == null) {
   card {
    if (state.community) {
     text("¡Explora las rutas de tu comunidad escolar!", 18)
     muted("No encontramos roadmaps publicados con los filtros actuales. Prueba seleccionando \"Todos los grados\" o ingresa el código de tu profesor en la casilla superior para acceder a su aula.")
    } else {
     text("No encontramos roadmaps con estos filtros", 18)
     muted("Intenta seleccionando \"Todos los grados\" o borrando el texto de búsqueda.")
    }
    if (state.query.isNotBlank()) button("Borrar búsqueda", kind = RupiUi.Kind.QUIET) { views.search.setText("") }
    if (state.grade != null) button("Ver todos los grados", kind = RupiUi.Kind.QUIET) { actions.onGrade(null) }
    if (state.area != null) button("Ver todas las materias", kind = RupiUi.Kind.QUIET) { actions.onArea(null) }
   }
  }

  routes.forEach { route -> exploreCard(route, state.enrollingId, actions.onOpenRoute) }
 }
}

private fun ScreenScaffold.exploreTabs(community: Boolean, onTab: (Boolean) -> Unit) {
 val context = currentContainer().context
 val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
 listOf("🎓  Roadmaps RUPI" to false, "👥  Comunidad y Profesores" to true).forEachIndexed { index, (title, isCommunity) ->
  val on = community == isCommunity
  row.addView(TextView(context).apply {
   text = title
   gravity = Gravity.CENTER
   textSize = 13.5f
   setPadding(dp(8), dp(4), dp(8), dp(4))
   typeface = RupiUi.fontExtraBold(context)
   val kind = if (!on) RupiUi.Kind.QUIET else if (!isCommunity) RupiUi.Kind.LEAF else RupiUi.Kind.TANGERINE
   setTextColor(kind.text)
   background = RupiUi.tactile(context, kind, radiusDp = 14)
   isClickable = true
   isFocusable = true
   contentDescription = if (on) "${title.substringAfter("  ")}, pestaña elegida" else "Ver ${title.substringAfter("  ")}"
   setOnClickListener { if (!isBusy && !on) onTab(isCommunity) }
  }, LinearLayout.LayoutParams(0, dp(52), 1f).apply { if (index > 0) marginStart = dp(8) })
 }
 currentContainer().addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12); bottomMargin = dp(4) })
}

/** Fila deslizable de chips (botones de 48 dp de alto); el elegido va en verde hoja. */
internal fun ScreenScaffold.chipRow(items: List<Pair<String, Boolean>>, onPick: (Int) -> Unit) {
 val context = currentContainer().context
 val scroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
 val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
 items.forEachIndexed { index, (label, selected) ->
  row.addView(TextView(context).apply {
   text = label
   gravity = Gravity.CENTER
   textSize = 14f
   minHeight = dp(48)
   setPadding(dp(14), dp(4), dp(14), dp(6))
   typeface = RupiUi.fontExtraBold(context)
   val kind = if (selected) RupiUi.Kind.LEAF else RupiUi.Kind.QUIET
   setTextColor(kind.text)
   background = RupiUi.tactile(context, kind, radiusDp = 24)
   isClickable = true
   isFocusable = true
   contentDescription = if (selected) "$label, elegido" else label
   setOnClickListener { if (!isBusy) onPick(index) }
  }, LinearLayout.LayoutParams(-2, dp(48)).apply { if (index > 0) marginStart = dp(8) })
 }
 scroll.addView(row)
 currentContainer().addView(scroll, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4); bottomMargin = dp(8) })
}

private fun ScreenScaffold.exploreCard(route: RouteSearchResult, enrollingId: String?, onOpen: (RouteSearchResult) -> Unit) {
 card {
  routeCover(route.title, route.areaName)
  chip(
   route.areaName.ifBlank { "Roadmap" } + if (route.isEnrolled) "  ·  Inscrito" else "",
   RupiUi.LEAF_SOFT,
   RupiUi.SOFT_LINE,
   RupiUi.FOREST
  )
  text(route.title, 19)
  muted(
   listOf(
    route.gradeName,
    if (route.isCommunity && route.authorName.isNotBlank()) "Por ${route.authorName}" else null,
    "${route.totalNodes} ${if (route.totalNodes == 1) "parada" else "paradas"}"
   ).filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")
  )
  if (route.description.isNotBlank()) muted(route.description)
  val enrolling = enrollingId == route.versionRouteId
  val label = when {
   enrolling -> "Uniéndote…"
   route.isEnrolled -> "Abrir roadmap"
   else -> "Unirme y empezar"
  }
  button(
   label,
   enabled = enrollingId == null,
   kind = if (route.isEnrolled) RupiUi.Kind.QUIET else RupiUi.Kind.LEAF,
   iconRes = if (route.isEnrolled) null else R.drawable.ic_play
  ) { onOpen(route) }
 }
}
