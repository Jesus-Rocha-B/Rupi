package pe.rupi.mobile.ui.screens

import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.DownloadItem
import pe.rupi.mobile.data.model.DownloadStatus
import pe.rupi.mobile.data.model.OfficialStudyResource
import pe.rupi.mobile.data.model.RouteDetail
import pe.rupi.mobile.data.model.UnitDownloads
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.viewmodel.LoadState

/** Mochila Escolar para Llevar: descargas por unidad o por parada y libros MINEDU, como UnitDownloadPanel.tsx. */
fun renderDownloadsBody(
 scaffold: ScreenScaffold,
 detail: RouteDetail?,
 byNode: Boolean,
 statuses: Map<String, DownloadStatus>,
 resources: LoadState<List<OfficialStudyResource>>,
 onScope: (byNode: Boolean) -> Unit,
 onDownload: (DownloadItem) -> Unit,
 onOpenLink: (String) -> Unit,
 onRetryResources: () -> Unit,
 /** Abre en Rupi la guía ya descargada; null si este paquete no quedó guardado en la app. */
 onOpenGuide: (DownloadItem) -> Unit = {},
 hasGuide: (DownloadItem) -> Boolean = { false }
) {
 scaffold.rebuildBody(preserveScroll = true) {
  offlinePanel {
   offlinePanelHeader(
    R.drawable.ic_book,
    "ESTUDIA EN CASA SIN INTERNET",
    "Mochila Escolar para Llevar",
    "Descarga las fichas y actividades de esta ruta para seguir practicando en tu tableta o computadora cuando no tengas conexión."
   )
   if (detail == null) {
    muted("Abriendo tu ruta…")
    return@offlinePanel
   }
   scopeSwitcher(byNode, onScope)
   val items = if (byNode) UnitDownloads.nodes(detail) else UnitDownloads.units(detail)
   items.forEach { item ->
    downloadCard(item, statuses[(if (item.isNode) "node:" else "unit:") + item.key], onDownload, hasGuide(item), onOpenGuide)
   }
   officialResources(resources, onOpenLink, onRetryResources)
   rupiTip(
    "Consejo de Rupi para tu hogar",
    "Al descargar estos materiales, podrás ver tus lecturas y fichas en tu tableta o computadora sin gastar datos. Si tienes impresora en casa o en tu colegio, puedes pedir ayuda a un adulto para imprimirlas y resolverlas con lápiz."
   )
  }
 }
}

/** Selector «cuaderno completo / una parada» (.download-scope-switcher): la pestaña elegida es blanca con borde. */
private fun ScreenScaffold.scopeSwitcher(byNode: Boolean, onScope: (byNode: Boolean) -> Unit) {
 val context = currentContainer().context
 val bar = LinearLayout(context).apply {
  orientation = LinearLayout.HORIZONTAL
  background = RupiUi.rounded(OfflineLook.SWITCH_BG, dp(16).toFloat(), dp(2), OfflineLook.SWITCH_LINE)
  setPadding(dp(5), dp(5), dp(5), dp(5))
 }
 listOf(
  Triple("Cuaderno completo de la ruta", R.drawable.ic_folder_down, false),
  Triple("Elegir una parada específica", R.drawable.ic_layers, true)
 ).forEach { (label, iconRes, nodeMode) ->
  val active = nodeMode == byNode
  val ink = if (active) RupiUi.FOREST else OfflineLook.SWITCH_TEXT
  val tab = TextView(context).apply {
   text = iconLabel(iconRes, ink, label, 16)
   typeface = RupiUi.fontExtraBold(context)
   textSize = 13.5f
   setTextColor(ink)
   gravity = Gravity.CENTER
   minHeight = dp(52)
   setPadding(dp(8), dp(8), dp(8), dp(if (active) 11 else 8))
   background = if (active) LeaderboardLook.solidBox(context, Color.WHITE, RupiUi.FOREST, RupiUi.FOREST, 12, 3) else null
   isSelected = active
   isClickable = true
   isFocusable = true
   contentDescription = if (active) "$label, elegido" else label
   setOnClickListener { if (!active && !isBusy) onScope(nodeMode) }
  }
  bar.addView(tab, LinearLayout.LayoutParams(0, -2, 1f).apply { if (nodeMode) marginStart = dp(4) })
 }
 addView(bar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16); bottomMargin = dp(4) })
}

/** Tarjeta blanca de paquete (.unit-download-card) con su botón amarillo de descarga. */
private fun ScreenScaffold.downloadCard(
 item: DownloadItem,
 status: DownloadStatus?,
 onDownload: (DownloadItem) -> Unit,
 saved: Boolean,
 onOpenGuide: (DownloadItem) -> Unit
) {
 val context = currentContainer().context
 val card = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  background = LeaderboardLook.solidBox(context, Color.WHITE, RupiUi.FOREST, RupiUi.FOREST, 18, 4)
  setPadding(dp(14), dp(14), dp(14), dp(18))
 }
 val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
 row.addView(
  OfflineLook.iconBox(context, if (item.isNode) R.drawable.ic_book else R.drawable.ic_folder_down, RupiUi.LEAF, OfflineLook.ICON_BG, RupiUi.LEAF),
  LinearLayout.LayoutParams(dp(46), dp(46))
 )
 val copy = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
 copy.addView(OfflineLook.label(context, item.title, 16f, RupiUi.FOREST, RupiUi.fontExtraBold(context)))
 copy.addView(OfflineLook.label(
  context,
  (item.code?.let { "$it · " } ?: "") + "${item.stops} ${if (item.stops == 1) "parada de aprendizaje" else "paradas en este paquete"}",
  13f, RupiUi.LEAF, RupiUi.fontBold(context)
 ))
 val statusLine = when (status) {
  DownloadStatus.Loading -> iconLabel(R.drawable.ic_clock, RupiUi.SKY, "Preparando tu paquete escolar...", 15) to RupiUi.SKY
  is DownloadStatus.Failed -> status.message to OfflineLook.ERROR
  is DownloadStatus.Done -> iconLabel(R.drawable.ic_check, RupiUi.LEAF, "Guardado en ${status.savedWhere}: ${status.fileName}", 15) to RupiUi.LEAF
  null -> null
 }
 if (statusLine != null) {
  copy.addView(OfflineLook.label(context, statusLine.first, 13f, statusLine.second, RupiUi.fontExtraBold(context)).apply {
   setPadding(0, dp(4), 0, 0)
   accessibilityLiveRegion = android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE
  })
 }
 row.addView(copy, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12) })
 card.addView(row, LinearLayout.LayoutParams(-1, -2))

 val busy = status == DownloadStatus.Loading
 val done = status is DownloadStatus.Done
 val label = when {
  busy -> "Preparando..."
  done || saved -> "Descargar otra vez"
  !item.isNode -> "Descargar cuaderno (ZIP)"
  else -> "Descargar"
 }
 card.addView(Button(context).apply {
  text = iconLabel(if (done) R.drawable.ic_check else R.drawable.ic_download, RupiUi.FOREST, label, 18)
  isAllCaps = false
  isEnabled = !busy
  minHeight = dp(52)
  stateListAnimator = null
  typeface = RupiUi.fontExtraBold(context)
  textSize = 15.5f
  setTextColor(RupiUi.tactileText(RupiUi.Kind.SUN))
  background = if (done) OfflineLook.pressable(context, OfflineLook.DONE_BG, RupiUi.LEAF, RupiUi.LEAF) else RupiUi.tactile(context, RupiUi.Kind.SUN)
  setPadding(dp(16), dp(10), dp(16), dp(14))
  contentDescription = "Descargar ${item.title}"
  setOnClickListener { if (!isBusy) onDownload(item) }
 }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
 // Lo descargado se lee aquí mismo, sin buscar el ZIP ni salir de Rupi.
 if (saved && !busy) {
  card.addView(Button(context).apply {
   text = iconLabel(R.drawable.ic_book, Color.WHITE, "Ver ahora", 18)
   isAllCaps = false
   minHeight = dp(52)
   stateListAnimator = null
   typeface = RupiUi.fontExtraBold(context)
   textSize = 15.5f
   setTextColor(RupiUi.tactileText(RupiUi.Kind.LEAF))
   background = RupiUi.tactile(context, RupiUi.Kind.LEAF)
   setPadding(dp(16), dp(10), dp(16), dp(14))
   contentDescription = "Ver ahora ${item.title}"
   setOnClickListener { if (!isBusy) onOpenGuide(item) }
  }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
 }
 addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
}

/** Biblioteca Escolar MINEDU (.official-study): tarjeta blanca y un renglón verde claro por libro. */
private fun ScreenScaffold.officialResources(
 state: LoadState<List<OfficialStudyResource>>,
 onOpenLink: (String) -> Unit,
 onRetry: () -> Unit
) {
 val list = state.data
 if (list != null && list.isEmpty()) return
 val context = currentContainer().context
 val box = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  background = RupiUi.rounded(Color.WHITE, dp(16).toFloat(), dp(2), OfflineLook.LIB_LINE)
  setPadding(dp(16), dp(16), dp(16), dp(16))
 }
 addView(box, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })
 into(box) {
  addView(OfflineLook.heading(OfflineLook.label(
   context, iconLabel(R.drawable.ic_book, RupiUi.FOREST, "Biblioteca Escolar MINEDU", 18), 16.5f, RupiUi.FOREST, RupiUi.fontExtraBold(context)
  )))
  addView(OfflineLook.label(
   context, "Cuadernos de trabajo oficiales elaborados por el Ministerio de Educación para tu grado escolar:", 14f, OfflineLook.LIB_TEXT, RupiUi.fontBody(context)
  ).apply { setPadding(0, dp(6), 0, dp(4)) })
  when {
   state.error != null -> {
    addView(OfflineLook.label(context, state.error, 14f, OfflineLook.LIB_TEXT, RupiUi.fontBody(context)))
    button("Reintentar", kind = RupiUi.Kind.SUN) { onRetry() }
   }
   list == null -> addView(OfflineLook.label(context, "Cargando libros oficiales de tu grado...", 14f, OfflineLook.LIB_TEXT, RupiUi.fontBody(context)))
   else -> list.forEach { resource -> officialRow(resource, onOpenLink) }
  }
 }
}

private fun ScreenScaffold.officialRow(resource: OfficialStudyResource, onOpenLink: (String) -> Unit) {
 val context = currentContainer().context
 val row = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  background = RupiUi.rounded(OfflineLook.ROW_BG, dp(12).toFloat(), dp(2), OfflineLook.ROW_LINE)
  setPadding(dp(14), dp(12), dp(14), dp(14))
 }
 row.addView(OfflineLook.label(context, resource.title, 15f, RupiUi.FOREST, RupiUi.fontExtraBold(context)))
 row.addView(OfflineLook.label(context, "${resource.grade}.° de primaria · ${resource.year} · MINEDU", 12.5f, RupiUi.LEAF, RupiUi.fontBold(context)))
 if (resource.note.isNotBlank()) {
  row.addView(OfflineLook.label(context, resource.note, 13f, OfflineLook.LIB_TEXT, RupiUi.fontBody(context)).apply { setPadding(0, dp(4), 0, 0) })
 }
 row.addView(Button(context).apply {
  text = "Ver libro en MINEDU"
  isAllCaps = false
  minHeight = dp(48)
  stateListAnimator = null
  typeface = RupiUi.fontExtraBold(context)
  textSize = 14.5f
  setTextColor(Color.WHITE)
  background = OfflineLook.pressable(context, RupiUi.SKY, OfflineLook.LINK_LINE, OfflineLook.LINK_SHADOW, 12, 3)
  val external = context.getDrawable(R.drawable.ic_external_link)?.mutate()?.apply {
   setTint(Color.WHITE)
   setBounds(0, 0, dp(16), dp(16))
  }
  setCompoundDrawablesRelative(null, null, external, null)
  compoundDrawablePadding = dp(8)
  setPadding(dp(18), dp(8), dp(18), dp(11))
  contentDescription = "Ver libro en MINEDU: ${resource.title} (necesita internet)"
  setOnClickListener { if (!isBusy) onOpenLink(resource.sourceUrl) }
 }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10) })
 addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
}
