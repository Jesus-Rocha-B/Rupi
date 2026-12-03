package pe.rupi.mobile.ui.screens

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.LearningRouteSummary
import pe.rupi.mobile.ui.components.ScreenScaffold

/**
 * Roadmaps: la brújula del estudiante. Lista, de la sección elegida (Escuela o Comunidad), todos sus
 * roadmaps con su avance, para saber dónde va y qué sigue. La clasificación la decide el servidor
 * (`category`), la misma que usa la web.
 */
fun renderRoadmapsBody(
 scaffold: ScreenScaffold,
 routes: List<LearningRouteSummary>?,
 catalog: List<LearningRouteSummary>?,
 catalogError: String?,
 retryCatalog: () -> Unit,
 community: Boolean,
 onBack: () -> Unit,
 onSection: (community: Boolean) -> Unit,
 onOpenRoute: (LearningRouteSummary) -> Unit,
 onExplore: () -> Unit = {},
 onOpenDiploma: (LearningRouteSummary) -> Unit = {}
) {
 scaffold.rebuildBody(preserveScroll = true) {
  val context = currentContainer().context

  val enrolled = routes.orEmpty().filter { it.isCommunity == community }
  val mine = if (community) enrolled else (enrolled + catalog.orEmpty()).distinctBy { it.versionRouteId }
  val others = routes?.count { it.isCommunity != community } ?: 0

  heroCard {
   chip(if (community) "COMUNIDAD Y PROFESORES" else "ROADMAPS RUPI", RupiUi.LEAF_SOFT, RupiUi.SOFT_LINE, RupiUi.FOREST, iconRes = R.drawable.ic_compass)
   text(if (community) "Comunidad y Profesores" else "Roadmaps RUPI", 22)
   muted(
    when {
     routes == null -> "Buscando tus roadmaps…"
     community -> "Rutas de tus docentes a las que te has unido con código."
     else -> "Rutas oficiales de 1.° a 6.° de primaria según el Currículo Nacional."
    }
   )
  }

  sectionTabs(community, onSection)
  button("Explorar más roadmaps", kind = RupiUi.Kind.SKY, iconRes = R.drawable.ic_compass) { onExplore() }

  if (!community && catalogError != null) {
   card {
    muted(catalogError)
    button("Volver a cargar las rutas") { retryCatalog() }
   }
  }
  when {
   routes == null || (!community && catalog == null && catalogError == null && mine.isEmpty()) -> card { muted("Un momento, estamos abriendo tu mapa…") }
   mine.isEmpty() && !community && catalogError != null -> Unit
   mine.isEmpty() -> card {
    text(if (community) "Aún no tienes roadmaps de Comunidad / Profesores" else "Aún no hay rutas oficiales disponibles", 18)
    muted(
     if (community) "Rutas de tus docentes a las que te has unido con código."
     else "Las rutas oficiales aparecerán aquí cuando estén publicadas."
    )
    if (others > 0) button(if (community) "Ver Roadmaps RUPI ($others)" else "Ver Comunidad / Profesores ($others)", kind = RupiUi.Kind.QUIET) { onSection(!community) }
   }
   else -> {
    val done = mine.count { it.isCompleted }
    section("${mine.size} ${if (mine.size == 1) "roadmap" else "roadmaps"}", if (done > 0) "$done ${if (done == 1) "completado" else "completados"}" else "Ninguno completado todavía")
    // Primero el que ya empezó, luego los nuevos y al final los terminados.
    val ordered = mine.sortedWith(
     compareBy<LearningRouteSummary> { if (it.isCompleted) 2 else if (it.completedNodes > 0) 0 else 1 }
      .thenBy { it.gradeName }.thenBy { it.title }
    )
    ordered.forEach { roadmapCard(it, community, onOpenRoute, onOpenDiploma) }
   }
  }
 }
}

private fun ScreenScaffold.sectionTabs(community: Boolean, onSection: (Boolean) -> Unit) {
 val context = currentContainer().context
 val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
 listOf("🎓  Roadmaps RUPI" to false, "👥  Comunidad / Profesores" to true).forEachIndexed { index, (title, isCommunity) ->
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
   contentDescription = if (on) "${title.substringAfter("  ")}, sección elegida" else "Ver ${title.substringAfter("  ")}"
   setOnClickListener { if (!isBusy && !on) onSection(isCommunity) }
  }, LinearLayout.LayoutParams(0, dp(52), 1f).apply { if (index > 0) marginStart = dp(8) })
 }
 currentContainer().addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12); bottomMargin = dp(4) })
}

private fun ScreenScaffold.roadmapCard(
 route: LearningRouteSummary,
 community: Boolean,
 onOpen: (LearningRouteSummary) -> Unit,
 onOpenDiploma: (LearningRouteSummary) -> Unit
) {
 val context = currentContainer().context
 card {
  routeCover(route.title, route.areaName)
  chip(
   (if (route.isCompleted) "✓  " else "") + route.areaName.ifBlank { "Roadmap" },
   if (route.isCompleted) Color.rgb(222, 243, 215) else RupiUi.LEAF_SOFT,
   if (route.isCompleted) Color.rgb(140, 199, 128) else RupiUi.SOFT_LINE,
   if (route.isCompleted) Color.rgb(27, 83, 41) else RupiUi.FOREST
  )
  text(route.title, 19)
  muted(
   listOf(
    route.gradeName,
    if (community && route.authorName.isNotBlank()) "Por ${route.authorName}" else null,
    "${route.completedNodes} de ${route.totalNodes} paradas"
   ).filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")
  )
  currentContainer().addView(pathMap(route), LinearLayout.LayoutParams(-1, dp(30)).apply { topMargin = dp(6); bottomMargin = dp(2) })
  val label = when {
   route.isCompleted -> "Repasar el roadmap"
   route.completedNodes > 0 -> "Continuar"
   else -> "Empezar"
  }
  button(label, kind = if (route.isCompleted) RupiUi.Kind.QUIET else RupiUi.Kind.LEAF, iconRes = if (route.isCompleted) null else R.drawable.ic_play) { onOpen(route) }
  if (route.isCompleted) button("Ver mi diploma", kind = RupiUi.Kind.SUN, iconRes = R.drawable.ic_award) { onOpenDiploma(route) }
 }
}

/** Mini mapa del camino: un punto por parada (lleno si ya la hiciste, dorado la que sigue) unidos por una línea. */
private fun ScreenScaffold.pathMap(route: LearningRouteSummary): View {
 val context = currentContainer().context
 val total = route.totalNodes.coerceIn(0, 12)
 val shownDone = if (route.totalNodes <= 12) route.completedNodes else (route.completedNodes * 12f / route.totalNodes).toInt()
 val row = LinearLayout(context).apply {
  orientation = LinearLayout.HORIZONTAL
  gravity = Gravity.CENTER_VERTICAL
  importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
 }
 for (i in 0 until total) {
  val state = when { i < shownDone -> 0; i == shownDone && !route.isCompleted -> 1; else -> 2 }
  row.addView(View(context).apply {
   background = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    when (state) {
     0 -> { setColor(RupiUi.LEAF); setStroke(dp(2), RupiUi.FOREST) }
     1 -> { setColor(RupiUi.SUN); setStroke(dp(2), RupiUi.ORANGE) }
     else -> { setColor(RupiUi.PAPER_DEEP); setStroke(dp(2), RupiUi.LINE) }
    }
   }
  }, LinearLayout.LayoutParams(dp(18), dp(18)))
  if (i < total - 1) row.addView(View(context).apply {
   setBackgroundColor(if (i < shownDone) RupiUi.LEAF else RupiUi.LINE)
  }, LinearLayout.LayoutParams(0, dp(3), 1f))
 }
 return row
}
