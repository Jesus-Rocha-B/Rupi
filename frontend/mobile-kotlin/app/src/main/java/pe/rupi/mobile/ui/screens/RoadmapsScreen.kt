package pe.rupi.mobile.ui.screens

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.LearningRouteSummary
import pe.rupi.mobile.ui.components.ScreenScaffold

private var roadmapSearchQuery: String = ""
private var roadmapGradeFilter: String = "Todos"
private var roadmapAreaFilter: String = "Todas las materias"
private var roadmapFiltersExpanded: Boolean = false

/**
 * Roadmaps: la brújula del estudiante. Divide en Roadmaps RUPI y Comunidad (con unión por código),
 * buscador y filtros por grado y materia al estilo de la web.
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
 onOpenDiploma: (LearningRouteSummary) -> Unit = {},
 onJoinByCode: (String) -> Unit = {}
) {
 scaffold.rebuildBody(preserveScroll = true) {
  val context = currentContainer().context

  val enrolled = routes.orEmpty().filter { it.isCommunity == community }
  val mine = if (community) enrolled else (enrolled + catalog.orEmpty()).distinctBy { it.versionRouteId }
  val others = routes?.count { it.isCommunity != community } ?: 0

  heroCard {
   text("¡Elige tu próxima gran aventura!", 21)
   muted(
    when {
     routes == null -> "Buscando tus caminos…"
     community -> "Rutas creadas por tus profesores a las que te uniste con código."
     else -> "Descubre los caminos oficiales de Rupi o accede a las rutas de tus profesores."
    }
   )
  }

  sectionTabs(community, onSection)

  if (!community && catalogError != null) {
   card {
    muted(catalogError)
    button("Volver a cargar las rutas") { retryCatalog() }
   }
  }

  when {
   routes == null || (!community && catalog == null && catalogError == null && mine.isEmpty()) ->
    card { muted("Un momento, estamos abriendo tu mapa…") }
   mine.isEmpty() && !community && catalogError != null -> Unit
   mine.isEmpty() -> {
    if (community) joinByCodeCard(onJoinByCode)
    card {
     text(if (community) "Aún no tienes rutas en Comunidad" else "Aún no hay rutas oficiales disponibles", 18)
     muted(
      if (community) "Ingresa arriba el código de tu profesor para entrar a su roadmap."
      else "Las rutas oficiales aparecerán aquí cuando estén publicadas."
     )
     if (others > 0) {
      button(if (community) "Ver Roadmaps RUPI ($others)" else "Ver Comunidad ($others)", kind = RupiUi.Kind.QUIET) {
       onSection(!community)
      }
     }
    }
   }
   else -> {
    val ordered = mine.sortedWith(
     compareBy<LearningRouteSummary> { if (it.isCompleted) 2 else if (it.completedNodes > 0) 0 else 1 }
      .thenBy { it.gradeName }.thenBy { it.title }
    )

    val countLabel = TextView(context).apply {
     typeface = RupiUi.fontBold(context)
     textSize = 13f
     setTextColor(RupiUi.MUTED)
    }
    val listHost = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    val completedFooter = TextView(context).apply {
     typeface = RupiUi.fontBold(context)
     textSize = 13f
     setTextColor(RupiUi.MUTED)
     gravity = Gravity.CENTER_HORIZONTAL
    }

    fun refreshFiltered() {
     val q = roadmapSearchQuery.trim().lowercase()
     val filtered = ordered.filter { r ->
      val matchesQuery = q.isEmpty() ||
       r.title.lowercase().contains(q) ||
       r.areaName.lowercase().contains(q) ||
       r.gradeName.lowercase().contains(q)
      val matchesGrade = when (roadmapGradeFilter) {
       "Todos" -> true
       "Sin grado" -> r.gradeName.isBlank()
       else -> r.gradeName.contains(roadmapGradeFilter.substringBefore(" "), ignoreCase = true)
      }
      val matchesArea = when (roadmapAreaFilter) {
       "Todas las materias" -> true
       else -> r.areaName.contains(roadmapAreaFilter.substringBefore(" "), ignoreCase = true)
      }
      matchesQuery && matchesGrade && matchesArea
     }
     val done = filtered.count { it.isCompleted }
     val scopeText = if (community) "Comunidad" else "Rupi"
     countLabel.text = "Mostrando ${filtered.size} ${if (filtered.size == 1) "roadmap" else "roadmaps"} de $scopeText"
     completedFooter.text = if (done > 0) "$done ${if (done == 1) "completado" else "completados"}" else "Ninguno completado todavía"

     listHost.removeAllViews()
     if (filtered.isEmpty()) {
      into(listHost) {
       card {
        text("No encontramos coincidencias", 16)
        muted("Prueba con otro tema o limpia los filtros de grado y materia.")
       }
      }
     } else {
      into(listHost) {
       filtered.forEach { roadmapCard(it, community, onOpenRoute, onOpenDiploma) }
      }
     }
    }

    // Buscador directo (sin cuadrado externo) + filtros colapsados por defecto
    val searchBox = LinearLayout(context).apply {
     orientation = LinearLayout.HORIZONTAL
     gravity = Gravity.CENTER_VERTICAL
     background = RupiUi.rounded(Color.WHITE, dp(22).toFloat(), dp(2), RupiUi.FOREST)
     setPadding(dp(12), dp(4), dp(8), dp(4))
    }
    val searchIcon = ImageView(context).apply {
     setImageResource(R.drawable.ic_compass)
     val d = drawable.mutate()
     d.setTint(RupiUi.FOREST)
     setImageDrawable(d)
    }
    searchBox.addView(searchIcon, LinearLayout.LayoutParams(dp(18), dp(18)).apply { rightMargin = dp(8) })
    val searchInput = EditText(context).apply {
     hint = "Buscar por tema (ej. suma, cuentos, ecosistema)…"
     setText(roadmapSearchQuery)
     textSize = 13.5f
     typeface = RupiUi.fontBold(context)
     setTextColor(RupiUi.FOREST)
     setHintTextColor(RupiUi.MUTED)
     background = null
     isSingleLine = true
     setPadding(0, dp(6), dp(8), dp(6))
     addTextChangedListener(object : TextWatcher {
      override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
      override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
       roadmapSearchQuery = s?.toString().orEmpty()
       refreshFiltered()
      }
      override fun afterTextChanged(s: Editable?) {}
     })
    }
    searchBox.addView(searchInput, LinearLayout.LayoutParams(0, -2, 1f))

    val filterToggle = TextView(context).apply {
     text = if (roadmapFiltersExpanded) "Ocultar" else "Filtros"
     typeface = RupiUi.fontExtraBold(context)
     textSize = 11.5f
     setTextColor(RupiUi.FOREST)
     background = RupiUi.rounded(RupiUi.SUN, dp(14).toFloat(), dp(1), RupiUi.FOREST)
     setPadding(dp(10), dp(6), dp(10), dp(6))
     isClickable = true
     isFocusable = true
    }
    searchBox.addView(filterToggle, LinearLayout.LayoutParams(-2, -2))

    val filtersBox = LinearLayout(context).apply {
     orientation = LinearLayout.VERTICAL
     visibility = if (roadmapFiltersExpanded) View.VISIBLE else View.GONE
     background = RupiUi.rounded(Color.WHITE, dp(16).toFloat(), dp(1), RupiUi.LINE)
     setPadding(dp(10), dp(8), dp(10), dp(8))
    }

    // Fila de Grado (chips estilo web: activo amarillo SUN con borde FOREST)
    val gradeRowOuter = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
    val gradeRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val gradeOptions = listOf("Todos", "1.° Primaria", "2.° Primaria", "3.° Primaria", "4.° Primaria", "5.° Primaria", "6.° Primaria", "Sin grado")
    fun redrawGrades() {
     gradeRow.removeAllViews()
     gradeRow.addView(TextView(context).apply {
      text = "GRADO:"
      typeface = RupiUi.fontExtraBold(context)
      textSize = 11f
      setTextColor(RupiUi.FOREST)
      setPadding(0, 0, dp(8), 0)
     })
     gradeOptions.forEachIndexed { idx, opt ->
      val active = roadmapGradeFilter == opt
      gradeRow.addView(TextView(context).apply {
       text = opt
       typeface = RupiUi.fontExtraBold(context)
       textSize = 12f
       setTextColor(RupiUi.FOREST)
       background = RupiUi.rounded(
        if (active) RupiUi.SUN else Color.WHITE,
        dp(14).toFloat(),
        dp(1),
        RupiUi.FOREST
       )
       setPadding(dp(12), dp(6), dp(12), dp(6))
       isClickable = true
       isFocusable = true
       setOnClickListener {
        roadmapGradeFilter = opt
        redrawGrades()
        refreshFiltered()
       }
      }, LinearLayout.LayoutParams(-2, -2).apply { if (idx > 0) leftMargin = dp(6) })
     }
    }
    redrawGrades()
    gradeRowOuter.addView(gradeRow)
    filtersBox.addView(gradeRowOuter, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })

    // Fila de Materia (chips estilo web: activo azul SKY con texto blanco e iconos vectoriales)
    val areaRowOuter = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
    val areaRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val areaOptions = listOf(
     "Todas las materias" to null,
     "Comunicación" to R.drawable.ic_book,
     "Matemática" to R.drawable.ic_target,
     "Ciencia y Tecnología" to R.drawable.ic_compass
    )
    fun redrawAreas() {
     areaRow.removeAllViews()
     areaOptions.forEachIndexed { idx, (opt, iconRes) ->
      val active = roadmapAreaFilter == opt
      areaRow.addView(TextView(context).apply {
       text = opt
       typeface = RupiUi.fontExtraBold(context)
       textSize = 12f
       val fg = if (active) Color.WHITE else RupiUi.FOREST
       setTextColor(fg)
       background = RupiUi.rounded(
        if (active) RupiUi.SKY else Color.WHITE,
        dp(14).toFloat(),
        dp(1),
        RupiUi.FOREST
       )
       if (iconRes != null) {
        val d = context.getDrawable(iconRes)?.mutate()?.apply {
         setBounds(0, 0, dp(14), dp(14))
         setTint(fg)
        }
        setCompoundDrawablesRelative(d, null, null, null)
        compoundDrawablePadding = dp(5)
       }
       setPadding(dp(12), dp(6), dp(12), dp(6))
       isClickable = true
       isFocusable = true
       setOnClickListener {
        roadmapAreaFilter = opt
        redrawAreas()
        refreshFiltered()
       }
      }, LinearLayout.LayoutParams(-2, -2).apply { if (idx > 0) leftMargin = dp(6) })
     }
    }
    redrawAreas()
    areaRowOuter.addView(areaRow)
    filtersBox.addView(areaRowOuter, LinearLayout.LayoutParams(-1, -2))

    filterToggle.setOnClickListener {
     roadmapFiltersExpanded = !roadmapFiltersExpanded
     filtersBox.visibility = if (roadmapFiltersExpanded) View.VISIBLE else View.GONE
     filterToggle.text = if (roadmapFiltersExpanded) "Ocultar" else "Filtros"
    }
    currentContainer().addView(searchBox, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10); bottomMargin = dp(8) })
    currentContainer().addView(filtersBox, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
    if (community) {
     joinByCodeCard(onJoinByCode)
    }
    currentContainer().addView(countLabel, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
    currentContainer().addView(listHost, LinearLayout.LayoutParams(-1, -2))
    currentContainer().addView(completedFooter, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6); bottomMargin = dp(16) })

    refreshFiltered()
   }
  }
 }
}

private fun ScreenScaffold.joinByCodeCard(onJoinByCode: (String) -> Unit) {
 val context = currentContainer().context
 val box = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  background = RupiUi.ayacuchoCard(context)
  setPadding(dp(12), dp(10), dp(12), dp(10))
 }
 val head = LinearLayout(context).apply {
  orientation = LinearLayout.HORIZONTAL
  gravity = Gravity.CENTER_VERTICAL
 }
 val keyBadge = ImageView(context).apply {
  setImageResource(R.drawable.ic_lock)
  val d = drawable.mutate()
  d.setTint(RupiUi.FOREST)
  setImageDrawable(d)
  background = RupiUi.rounded(RupiUi.SUN, dp(8).toFloat(), dp(1), RupiUi.FOREST)
  setPadding(dp(6), dp(6), dp(6), dp(6))
 }
 head.addView(keyBadge, LinearLayout.LayoutParams(dp(28), dp(28)).apply { rightMargin = dp(8) })
 head.addView(TextView(context).apply {
  text = "¿Tienes un código de tu profesor?"
  typeface = RupiUi.fontTitle(context)
  textSize = 14.5f
  setTextColor(RupiUi.FOREST)
 }, LinearLayout.LayoutParams(0, -2, 1f))
 box.addView(head, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })

 val row = LinearLayout(context).apply {
  orientation = LinearLayout.HORIZONTAL
  gravity = Gravity.CENTER_VERTICAL
 }
 val input = EditText(context).apply {
  hint = "EJ. PROFCARLOS…"
  textSize = 12.5f
  typeface = RupiUi.fontExtraBold(context)
  setTextColor(RupiUi.FOREST)
  setHintTextColor(RupiUi.MUTED)
  background = RupiUi.rounded(Color.WHITE, dp(12).toFloat(), dp(1), RupiUi.FOREST)
  setPadding(dp(10), dp(8), dp(10), dp(8))
  isSingleLine = true
  filters = arrayOf(InputFilter.AllCaps())
 }
 row.addView(input, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) })
 into(row) {
  val btn = button("Unirme al Roadmap", kind = RupiUi.Kind.TANGERINE) {
   val code = input.text.toString().trim().uppercase()
   if (code.isBlank()) {
    showLocalNotice("Escribe el código que te dio tu profesor.")
   } else {
    onJoinByCode(code)
   }
  }.apply {
   textSize = 12f
   minimumHeight = dp(38)
   minHeight = dp(38)
   setPadding(dp(10), dp(6), dp(10), dp(6))
  }
  btn.layoutParams = LinearLayout.LayoutParams(-2, -2)
 }
 box.addView(row, LinearLayout.LayoutParams(-1, -2))
 currentContainer().addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
}

private fun ScreenScaffold.sectionTabs(community: Boolean, onSection: (Boolean) -> Unit) {
 val context = currentContainer().context
 val shell = LinearLayout(context).apply {
  orientation = LinearLayout.HORIZONTAL
  background = RupiUi.rounded(Color.rgb(242, 246, 241), dp(18).toFloat(), dp(2), RupiUi.FOREST)
  setPadding(dp(5), dp(5), dp(5), dp(5))
 }
 val tabs = listOf(
  Triple("Roadmaps RUPI", R.drawable.ic_book, false),
  Triple("Comunidad", R.drawable.ic_user, true)
 )
 tabs.forEachIndexed { index, (title, iconRes, isCommunity) ->
  val on = community == isCommunity
  val fg = if (on) RupiUi.FOREST else RupiUi.MUTED
  val btn = TextView(context).apply {
   text = title
   gravity = Gravity.CENTER
   textSize = 13.5f
   maxLines = 1
   setPadding(dp(10), dp(6), dp(10), dp(6))
   typeface = RupiUi.fontExtraBold(context)
   setTextColor(fg)
   background = if (on) RupiUi.rounded(Color.WHITE, dp(13).toFloat(), dp(2), RupiUi.FOREST) else null
   val icon = context.getDrawable(iconRes)?.mutate()?.apply {
    setBounds(0, 0, dp(16), dp(16))
    setTint(fg)
   }
   setCompoundDrawablesRelative(icon, null, null, null)
   compoundDrawablePadding = dp(7)
   isClickable = true
   isFocusable = true
   contentDescription = if (on) "$title, sección elegida" else "Ver $title"
   setOnClickListener { if (!isBusy && !on) onSection(isCommunity) }
  }
  shell.addView(btn, LinearLayout.LayoutParams(0, dp(46), 1f).apply { if (index > 0) marginStart = dp(4) })
 }
 currentContainer().addView(shell, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10); bottomMargin = dp(4) })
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
   route.areaName.ifBlank { "Ruta" },
   if (route.isCompleted) Color.rgb(222, 243, 215) else RupiUi.LEAF_SOFT,
   if (route.isCompleted) Color.rgb(140, 199, 128) else RupiUi.SOFT_LINE,
   if (route.isCompleted) Color.rgb(27, 83, 41) else RupiUi.FOREST,
   iconRes = if (route.isCompleted) R.drawable.ic_check else null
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
   route.isCompleted -> "Repasar"
   route.completedNodes > 0 -> "Continuar"
   else -> "Empezar"
  }
  button(label, kind = if (route.isCompleted) RupiUi.Kind.QUIET else RupiUi.Kind.LEAF, iconRes = if (route.isCompleted) null else R.drawable.ic_play) { onOpen(route) }
  if (route.isCompleted) button("Ver mi diploma", kind = RupiUi.Kind.SUN, iconRes = R.drawable.ic_award) { onOpenDiploma(route) }
 }
}

private fun ScreenScaffold.pathMap(route: LearningRouteSummary): LinearLayout {
 val context = currentContainer().context
 val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
 val total = route.totalNodes.coerceIn(1, 7)
 val done = route.completedNodes.coerceIn(0, total)
 for (i in 0 until total) {
  val completed = i < done
  val current = i == done && !route.isCompleted
  if (i > 0) row.addView(View(context).apply { setBackgroundColor(if (completed) RupiUi.LEAF else RupiUi.LINE) }, LinearLayout.LayoutParams(0, dp(3), 1f))
  val size = if (current) dp(18) else dp(14)
  row.addView(View(context).apply {
   background = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(when { completed -> RupiUi.LEAF; current -> RupiUi.SUN; else -> RupiUi.PAPER_DEEP })
    setStroke(dp(2), when { completed -> RupiUi.FOREST; current -> RupiUi.ORANGE; else -> RupiUi.LINE })
   }
  }, LinearLayout.LayoutParams(size, size))
 }
 return row
}
