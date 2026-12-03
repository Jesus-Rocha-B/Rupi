package pe.rupi.mobile.ui.screens

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.ClassroomLeaderboard
import pe.rupi.mobile.data.model.LeaderboardEntry
import pe.rupi.mobile.ui.components.RupiAvatar
import pe.rupi.mobile.ui.components.ScreenScaffold

/**
 * Top de Logros con podio y posiciones siguientes, como ClassroomLeaderboardModal.tsx:
 * los tres primeros en tarjetas oro, plata y bronce (2.°, 1.°, 3.°) con su Rupi vestido, y el resto en filas.
 */
internal object LeaderboardLook {
 /** Colores de cada puesto del podio: fondo, borde, sombra sólida y medalla (fondo, texto). */
 data class Medal(val fill: Int, val border: Int, val shadow: Int, val badgeFill: Int, val badgeText: Int)

 val GOLD = Medal(Color.rgb(255, 253, 245), Color.rgb(245, 158, 11), Color.rgb(217, 119, 6), Color.rgb(254, 243, 199), Color.rgb(146, 64, 14))
 val SILVER = Medal(Color.rgb(248, 250, 252), Color.rgb(148, 163, 184), Color.rgb(100, 116, 139), Color.rgb(241, 245, 249), Color.rgb(71, 85, 105))
 val BRONZE = Medal(Color.rgb(255, 249, 245), Color.rgb(234, 88, 12), Color.rgb(194, 65, 12), Color.rgb(255, 237, 213), Color.rgb(154, 52, 18))

 val ROW_LINE = Color.rgb(220, 212, 195)
 val SELF_FILL = Color.rgb(244, 251, 246)
 val XP_FILL = Color.rgb(255, 248, 230)
 val XP_TEXT = Color.rgb(107, 71, 5)
 val STREAK_FILL = Color.rgb(255, 241, 238)
 val STREAK_TEXT = Color.rgb(163, 49, 27)

 /** Orden visual del podio: 2.° a la izquierda, 1.° al centro y 3.° a la derecha. */
 fun podiumOrder(entries: List<LeaderboardEntry>): List<Pair<LeaderboardEntry, Medal>> = listOfNotNull(
  entries.getOrNull(1)?.let { it to SILVER },
  entries.getOrNull(0)?.let { it to GOLD },
  entries.getOrNull(2)?.let { it to BRONZE }
 )

 fun describe(entry: LeaderboardEntry): String {
  val days = if (entry.streakDays == 1) "1 día" else "${entry.streakDays} días"
  val me = if (entry.isCurrentUser) ", eres tú" else ""
  return "Puesto ${entry.rank}, ${entry.displayName}, ${entry.totalXp} puntos de experiencia, racha de $days$me"
 }

 /** Caja con borde y sombra sólida inferior, como `box-shadow: 0 4px 0` de la web. */
 fun solidBox(context: Context, fill: Int, border: Int, shadow: Int, radiusDp: Int, shadowDp: Int, strokeDp: Int = 2) =
  LayerDrawable(arrayOf(
   RupiUi.rounded(shadow, RupiUi.dp(context, radiusDp).toFloat()),
   RupiUi.rounded(fill, RupiUi.dp(context, radiusDp).toFloat(), RupiUi.dp(context, strokeDp), border)
  )).apply {
   val offset = RupiUi.dp(context, shadowDp)
   setLayerInset(0, 0, offset, 0, 0)
   setLayerInset(1, 0, 0, 0, offset)
  }
}

/** Cabecera: trofeo, título, aula y el puesto del estudiante. */
internal fun ScreenScaffold.leaderboardHeader(board: ClassroomLeaderboard) {
 val context = currentContainer().context
 val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
 row.addView(ImageView(context).apply {
  setImageResource(R.drawable.ic_award)
  setColorFilter(LeaderboardLook.GOLD.badgeText)
  background = LeaderboardLook.solidBox(context, Color.rgb(255, 243, 214), RupiUi.SUN, RupiUi.SUN_DARK, 14, 3)
  setPadding(dp(10), dp(9), dp(10), dp(12))
  importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
 }, LinearLayout.LayoutParams(dp(52), dp(52)))
 val titles = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
 row.addView(titles, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12) })
 into(titles) {
  // Mismos textos que la web desde el Top por RUPI/Comunidad.
  text("Top de Logros", 21)
  muted(
   if (board.isGlobal) "Top global de estudiantes en Rupi · Superación y constancia sana"
   else "${board.classroomName.ifBlank { "Roadmap de Comunidad" }} · Superación y constancia sana"
  )
 }
 addView(row, LinearLayout.LayoutParams(-1, -2))
 if (board.myRank > 0) {
  chip(
   "Puesto #${board.myRank} de ${board.totalStudents}",
   RupiUi.LEAF_SOFT,
   RupiUi.LEAF,
   RupiUi.FOREST,
   iconRes = R.drawable.ic_star
  )
 }
}

/** Podio de los tres primeros lugares. */
internal fun ScreenScaffold.leaderboardPodium(entries: List<LeaderboardEntry>) {
 val places = LeaderboardLook.podiumOrder(entries)
 if (places.isEmpty()) return
 val context = currentContainer().context
 val row = LinearLayout(context).apply {
  gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
  isBaselineAligned = false
 }
 places.forEachIndexed { index, (entry, medal) ->
  val leader = medal == LeaderboardLook.GOLD
  row.addView(
   podiumCard(context, entry, medal, leader),
   LinearLayout.LayoutParams(0, -2, if (leader) 1.18f else 1f).apply { if (index > 0) marginStart = dp(6) }
  )
 }
 addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12); bottomMargin = dp(4) })
}

private fun ScreenScaffold.podiumCard(
 context: Context,
 entry: LeaderboardEntry,
 medal: LeaderboardLook.Medal,
 leader: Boolean
): LinearLayout = LinearLayout(context).apply {
 orientation = LinearLayout.VERTICAL
 gravity = Gravity.CENTER_HORIZONTAL
 background = LeaderboardLook.solidBox(context, medal.fill, medal.border, medal.shadow, 18, if (leader) 6 else 4, 3)
 setPadding(dp(6), dp(if (leader) 10 else 12), dp(6), dp(if (leader) 18 else 16))
 contentDescription = LeaderboardLook.describe(entry)
 importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
 if (leader) {
  addView(ImageView(context).apply {
   setImageResource(R.drawable.ic_award)
   setColorFilter(Color.WHITE)
   background = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(medal.border)
    setStroke(dp(2), Color.WHITE)
   }
   setPadding(dp(6), dp(6), dp(6), dp(6))
  }, LinearLayout.LayoutParams(dp(34), dp(34)).apply { bottomMargin = dp(4) })
 }
 addView(TextView(context).apply {
  text = "${entry.rank}.°"
  typeface = RupiUi.fontTitle(context)
  textSize = 13f
  setTextColor(medal.badgeText)
  background = RupiUi.chip(context, medal.badgeFill, medal.border)
  setPadding(dp(10), dp(2), dp(10), dp(3))
 }, LinearLayout.LayoutParams(-2, -2))
 addView(
  RupiAvatar.image(context, inca = entry.equipped["SKIN"] == IncaSkin.REWARD_CODE, equipped = entry.equipped),
  LinearLayout.LayoutParams(dp(if (leader) 84 else 64), dp(if (leader) 84 else 64)).apply { topMargin = dp(6); bottomMargin = dp(4) }
 )
 addView(TextView(context).apply {
  // Un seudónimo largo (camila_estrella) se achica en una sola línea en vez de partirse a media palabra;
  // el «(Tú)» del servidor sobra aquí porque la tarjeta ya lleva «¡Eres tú!».
  text = entry.displayName.removeSuffix(" (Tú)")
  typeface = RupiUi.fontTitle(context)
  setTextColor(RupiUi.FOREST)
  gravity = Gravity.CENTER
  maxLines = 1
  setAutoSizeTextTypeUniformWithConfiguration(10, if (leader) 16 else 15, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
 }, LinearLayout.LayoutParams(-1, dp(24)))
 addView(statPill(context, R.drawable.ic_star, "${entry.totalXp} XP", LeaderboardLook.XP_FILL, RupiUi.SUN, LeaderboardLook.XP_TEXT), pillParams())
 addView(statPill(context, R.drawable.ic_flame, "${entry.streakDays} d", LeaderboardLook.STREAK_FILL, RupiUi.ORANGE, LeaderboardLook.STREAK_TEXT), pillParams())
 if (entry.isCurrentUser) {
  addView(TextView(context).apply {
   text = iconLabel(R.drawable.ic_user, Color.WHITE, "¡Eres tú!", iconDp = 12)
   typeface = RupiUi.fontExtraBold(context)
   textSize = 12f
   setTextColor(Color.WHITE)
   background = RupiUi.rounded(RupiUi.LEAF, 999f)
   setPadding(dp(9), dp(3), dp(10), dp(4))
  }, pillParams().apply { topMargin = dp(7) })
 }
 for (i in 0 until childCount) getChildAt(i).importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
}

private fun ScreenScaffold.pillParams() = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(4) }

private fun ScreenScaffold.statPill(context: Context, icon: Int, label: String, fill: Int, border: Int, ink: Int) =
 TextView(context).apply {
  text = iconLabel(icon, ink, label, iconDp = 13)
  typeface = RupiUi.fontExtraBold(context)
  textSize = 12.5f
  setTextColor(ink)
  background = RupiUi.rounded(fill, 999f, dp(1), border)
  setPadding(dp(8), dp(2), dp(9), dp(3))
  maxLines = 1
 }

/** Puestos 4.° en adelante: número, mini Rupi, nombre (y seudónimo) con su XP y racha. */
internal fun ScreenScaffold.leaderboardNextPositions(entries: List<LeaderboardEntry>) {
 val rest = entries.drop(3)
 if (rest.isEmpty()) return
 val context = currentContainer().context
 addView(TextView(context).apply {
  text = "POSICIONES SIGUIENTES"
  typeface = RupiUi.fontExtraBold(context)
  textSize = 13f
  letterSpacing = 0.06f
  setTextColor(RupiUi.MUTED)
  if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
 }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(16); bottomMargin = dp(4) })
 rest.forEach { entry -> addView(positionRow(context, entry), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }) }
}

private fun ScreenScaffold.positionRow(context: Context, entry: LeaderboardEntry): LinearLayout = LinearLayout(context).apply {
 gravity = Gravity.CENTER_VERTICAL
 minimumHeight = dp(64)
 val self = entry.isCurrentUser
 background = LeaderboardLook.solidBox(
  context,
  if (self) LeaderboardLook.SELF_FILL else RupiUi.CARD_SURFACE,
  if (self) RupiUi.LEAF else LeaderboardLook.ROW_LINE,
  if (self) RupiUi.LEAF else LeaderboardLook.ROW_LINE,
  16,
  3
 )
 setPadding(dp(10), dp(6), dp(10), dp(9))
 contentDescription = LeaderboardLook.describe(entry)
 addView(TextView(context).apply {
  text = "#${entry.rank}"
  typeface = RupiUi.fontTitle(context)
  textSize = 15f
  setTextColor(RupiUi.MUTED)
  gravity = Gravity.CENTER
 }, LinearLayout.LayoutParams(dp(38), -2))
 addView(RupiAvatar.image(context, inca = entry.equipped["SKIN"] == IncaSkin.REWARD_CODE, equipped = entry.equipped), LinearLayout.LayoutParams(dp(44), dp(44)))
 val info = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
 info.addView(TextView(context).apply {
  text = if (self) "${entry.displayName} · ¡Tú!" else entry.displayName
  typeface = RupiUi.fontExtraBold(context)
  textSize = 15f
  setTextColor(if (self) RupiUi.LEAF_DARK else RupiUi.FOREST)
  maxLines = 1
  ellipsize = TextUtils.TruncateAt.END
 })
 entry.aliasPublico?.takeIf { it != entry.displayName }?.let { alias ->
  info.addView(TextView(context).apply {
   text = "@$alias"
   typeface = RupiUi.fontBody(context)
   textSize = 12.5f
   setTextColor(RupiUi.MUTED)
   maxLines = 1
   ellipsize = TextUtils.TruncateAt.END
  })
 }
 addView(info, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10); marginEnd = dp(6) })
 val stats = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.END }
 // Con parámetros propios: los de por defecto (ancho completo) lo recortaban al ancho de la racha.
 stats.addView(
  statPill(context, R.drawable.ic_star, "${entry.totalXp} XP", LeaderboardLook.XP_FILL, RupiUi.SUN, LeaderboardLook.XP_TEXT),
  LinearLayout.LayoutParams(-2, -2)
 )
 stats.addView(
  statPill(context, R.drawable.ic_flame, "${entry.streakDays} d", LeaderboardLook.STREAK_FILL, RupiUi.ORANGE, LeaderboardLook.STREAK_TEXT),
  LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(4) }
 )
 addView(stats, LinearLayout.LayoutParams(-2, -2))
 for (i in 0 until childCount) getChildAt(i).importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
}
