package pe.rupi.mobile.ui.screens

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.StudyNotificationItem
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.state.NotificationsUiState

private const val PROFILE_NOTICE_LIMIT = 3

/** Un aviso del docente o de la racha. Sin leer lleva banda azul cielo; leído se apaga. */
fun ScreenScaffold.noticeItem(item: StudyNotificationItem, onMarkAsRead: (String) -> Unit) {
 val context = currentContainer().context
 accentCard(if (item.read) RupiUi.LINE else RupiUi.SKY) {
  addView(
   label(context, item.title, 17f, if (item.read) RupiUi.MUTED else RupiUi.FOREST).apply {
    typeface = RupiUi.fontExtraBold(context)
   }
  )
  addView(
   label(context, item.body, 15f, if (item.read) RupiUi.MUTED else RupiUi.INK),
   LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) }
  )
  if (item.read) {
   chip("Leído", Color.rgb(238, 247, 237), Color.rgb(148, 208, 161), Color.rgb(27, 83, 41), iconRes = R.drawable.ic_check)
  } else {
   button("Marcar como leído", kind = RupiUi.Kind.QUIET, iconRes = R.drawable.ic_check) { onMarkAsRead(item.id) }
  }
 }
}

/** Estado vacío amable: Rupi y una frase corta, sin tecnicismos. */
fun ScreenScaffold.noticesEmpty() {
 val context = currentContainer().context
 val row = LinearLayout(context).apply {
  gravity = Gravity.CENTER_VERTICAL
  background = RupiUi.rounded(RupiUi.LEAF_SOFT, dp(16).toFloat(), dp(2), RupiUi.SOFT_LINE)
  setPadding(dp(14), dp(12), dp(14), dp(12))
 }
 row.addView(ImageView(context).apply {
  setImageResource(R.drawable.ic_rupi_mascot)
  importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
 }, LinearLayout.LayoutParams(dp(44), dp(48)).apply { rightMargin = dp(12) })
 row.addView(
  label(context, "No tienes avisos nuevos. Puedes continuar a tu ritmo.", 15f, RupiUi.FOREST),
  LinearLayout.LayoutParams(0, -2, 1f)
 )
 currentContainer().addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
}

/** Aviso de horario de descanso (los avisos del teléfono están en pausa). */
fun ScreenScaffold.noticesQuiet() {
 val context = currentContainer().context
 currentContainer().addView(
  label(context, "Estás en horario de descanso. Los avisos del celular están en pausa.", 14f, Color.rgb(107, 71, 5)).apply {
   typeface = RupiUi.fontBold(context)
   background = RupiUi.rounded(RupiUi.FLASHCARD_FRONT, dp(14).toFloat(), dp(2), RupiUi.SUN)
   setPadding(dp(14), dp(10), dp(14), dp(10))
  },
  LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
 )
}

/**
 * Tarjeta "Mis avisos" del perfil (mismo contenido que `StudyInbox` de la web): contador de
 * pendientes, los avisos más recientes y acceso a la pantalla completa.
 */
fun renderProfileNotices(
 scaffold: ScreenScaffold,
 host: LinearLayout,
 state: NotificationsUiState,
 onMarkAsRead: (String) -> Unit,
 onOpenAll: () -> Unit,
 onRetry: () -> Unit
) {
 host.removeAllViews()
 val dashboard = state.dashboard
 if (dashboard == null) {
  // Sin datos todavía: o se está cargando, o falló. Nunca se deja el espacio mudo.
  when {
   state.isLoading -> scaffold.into(host) {
    card { muted("Buscando tus avisos…") }
   }
   state.notice != null -> scaffold.into(host) {
    card {
     text("Mis avisos", 20)
     muted("No pudimos cargar tus avisos. Revisa tu conexión e inténtalo otra vez.")
     button("Intentar de nuevo", kind = RupiUi.Kind.QUIET, iconRes = R.drawable.ic_bell) { onRetry() }
    }
   }
  }
  return
 }
 val inbox = dashboard.inbox
 val pending = inbox.items.count { !it.read }
 scaffold.into(host) {
  val context = currentContainer().context
  val header = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
  header.addView(
   iconBox(context, R.drawable.ic_bell, RupiUi.SKY, Color.rgb(232, 241, 247), Color.rgb(184, 214, 232)),
   LinearLayout.LayoutParams(dp(44), dp(44))
  )
  val titles = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
  titles.addView(label(context, "Mis avisos", 20f, RupiUi.FOREST, title = true))
  titles.addView(
   label(
    context,
    if (pending > 0) "$pending sin leer" else "Fechas de evaluación y materiales nuevos de tu profe",
    14f,
    if (pending > 0) RupiUi.SKY_DARK else RupiUi.MUTED
   ).apply { if (pending > 0) typeface = RupiUi.fontExtraBold(context) }
  )
  header.addView(titles, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(12) })
  addView(header, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })

  if (inbox.quiet) noticesQuiet()
  if (inbox.items.isEmpty()) {
   noticesEmpty()
   return@into
  }
  // Primero los pendientes; después los ya leídos si queda lugar.
  val shown = (inbox.items.filter { !it.read } + inbox.items.filter { it.read }).take(PROFILE_NOTICE_LIMIT)
  shown.forEach { noticeItem(it, onMarkAsRead) }
  if (inbox.items.size > shown.size) {
   button("Ver los ${inbox.items.size} avisos", kind = RupiUi.Kind.QUIET, iconRes = R.drawable.ic_chevron_right) { onOpenAll() }
  }
 }
}
