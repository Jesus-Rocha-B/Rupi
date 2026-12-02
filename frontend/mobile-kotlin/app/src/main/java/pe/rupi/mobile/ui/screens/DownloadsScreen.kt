package pe.rupi.mobile.ui.screens

import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.DownloadItem
import pe.rupi.mobile.data.model.DownloadStatus
import pe.rupi.mobile.data.model.OfficialStudyResource
import pe.rupi.mobile.data.model.RouteDetail
import pe.rupi.mobile.data.model.UnitDownloads
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.state.NoticeTone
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
 onRetryResources: () -> Unit
) {
 scaffold.rebuildBody(preserveScroll = true) {
  heroCard {
   chip("ESTUDIA EN CASA SIN INTERNET", RupiUi.LEAF_SOFT, RupiUi.SOFT_LINE, RupiUi.FOREST, iconRes = R.drawable.ic_download)
   text("Mochila Escolar para Llevar", 22)
   muted("Descarga las fichas y actividades de esta ruta para seguir practicando en tu tableta o computadora cuando no tengas conexión.")
  }
  if (detail == null) {
   card { muted("Abriendo tu ruta…") }
   return@rebuildBody
  }
  chipRow(listOf("Cuaderno completo de la ruta" to !byNode, "Elegir una parada específica" to byNode)) { index -> onScope(index == 1) }
  val items = if (byNode) UnitDownloads.nodes(detail) else UnitDownloads.units(detail)
  items.forEach { item ->
   val status = statuses[(if (item.isNode) "node:" else "unit:") + item.key]
   card {
    text(item.title, 17)
    muted(
     (item.code?.let { "$it · " } ?: "") +
      "${item.stops} ${if (item.stops == 1) "parada de aprendizaje" else "paradas en este paquete"}"
    )
    when (status) {
     DownloadStatus.Loading -> muted("Preparando tu paquete escolar...")
     is DownloadStatus.Failed -> feedback(status.message, NoticeTone.ERROR)
     is DownloadStatus.Done -> feedback("Guardado en ${status.savedWhere}: ${status.fileName}", NoticeTone.OK, iconRes = R.drawable.ic_check)
     null -> Unit
    }
    val label = when {
     status == DownloadStatus.Loading -> "Preparando..."
     status is DownloadStatus.Done -> "Descargar otra vez"
     !item.isNode -> "Descargar cuaderno (ZIP)"
     else -> "Descargar"
    }
    button(label, enabled = status != DownloadStatus.Loading, kind = RupiUi.Kind.LEAF, iconRes = R.drawable.ic_download) {
     onDownload(item)
    }.apply { contentDescription = "Descargar ${item.title}" }
   }
  }
  mascotGuide(
   "Consejo de Rupi para tu hogar",
   "Al descargar estos materiales, podrás ver tus lecturas y fichas en tu tableta o computadora sin gastar datos. Si tienes impresora en casa o en tu colegio, puedes pedir ayuda a un adulto para imprimirlas y resolverlas con lápiz."
  )
  officialResources(resources, onOpenLink, onRetryResources)
 }
}

private fun ScreenScaffold.officialResources(
 state: LoadState<List<OfficialStudyResource>>,
 onOpenLink: (String) -> Unit,
 onRetry: () -> Unit
) {
 val list = state.data
 if (list != null && list.isEmpty()) return
 card {
  text("Biblioteca Escolar MINEDU", 18)
  muted("Cuadernos de trabajo oficiales elaborados por el Ministerio de Educación para tu grado escolar:")
  when {
   state.error != null -> {
    muted(state.error)
    button("Reintentar", kind = RupiUi.Kind.QUIET) { onRetry() }
   }
   list == null -> muted("Cargando libros oficiales de tu grado...")
   else -> list.forEach { resource ->
    text(resource.title, 16)
    muted("${resource.grade}.° de primaria · ${resource.year} · MINEDU")
    if (resource.note.isNotBlank()) muted(resource.note)
    button("Ver libro en MINEDU ↗", kind = RupiUi.Kind.SKY) { onOpenLink(resource.sourceUrl) }
     .apply { contentDescription = "Ver libro en MINEDU: ${resource.title} (necesita internet)" }
   }
  }
 }
}
