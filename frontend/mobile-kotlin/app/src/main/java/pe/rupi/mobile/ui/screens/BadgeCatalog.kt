package pe.rupi.mobile.ui.screens

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.StudentBadge
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.state.AchievementsUiState

/**
 * Vitrina de insignias: el catálogo completo del servidor (el mismo que ve la web), con las
 * ganadas en dorado y las que faltan apagadas, para que el estudiante sepa qué puede conseguir.
 */
fun ScreenScaffold.renderBadgeCatalog(badges: List<StudentBadge>) {
 val context = currentContainer().context
 val earned = badges.count { it.earned }

 val header = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
 header.addView(
  iconBox(context, R.drawable.ic_award, Color.rgb(184, 134, 11), Color.rgb(255, 249, 230), Color.rgb(254, 233, 166)),
  LinearLayout.LayoutParams(dp(44), dp(44))
 )
 val titles = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
 titles.addView(label(context, "Mis insignias", 20f, RupiUi.FOREST, title = true))
 titles.addView(
  label(
   context,
   if (badges.isEmpty()) "Aún no hay insignias para mostrar"
   else "$earned de ${badges.size} ${if (badges.size == 1) "ganada" else "ganadas"}",
   14f,
   Color.rgb(133, 95, 0)
  ).apply { typeface = RupiUi.fontExtraBold(context) }
 )
 header.addView(titles, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(12) })
 addView(header, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })

 badges.forEach { badge -> badgeRow(badge) }

 if (badges.isNotEmpty()) {
  listen("mis insignias") {
   "Tienes $earned de ${badges.size} insignias escolares. ¡Sigue aprendiendo con entusiasmo!"
  }
 }
}

private fun ScreenScaffold.badgeRow(badge: StudentBadge) {
 val context = currentContainer().context
 accentCard(if (badge.earned) RupiUi.SUN else RupiUi.LINE) {
  contentDescriptionForLastCard(
   if (badge.earned) "Insignia ganada: ${badge.name}. ${badge.description.orEmpty()}"
   else "Insignia por descubrir: ${badge.name}. ${badge.description.orEmpty()} Completa más lecciones para desbloquearla."
  )
  val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }

  // Medalla: dorada si se ganó, gris con candado si todavía no.
  val medal = FrameLayout(context).apply {
   background = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    if (badge.earned) {
     setColor(Color.rgb(255, 236, 190))
     setStroke(dp(3), RupiUi.SUN)
    } else {
     setColor(RupiUi.PAPER_DEEP)
     setStroke(dp(3), RupiUi.LINE)
    }
   }
   importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
  }
  medal.addView(ImageView(context).apply {
   setImageDrawable(
    context.getDrawable(if (badge.earned) R.drawable.ic_award else R.drawable.ic_lock)?.mutate()?.apply {
     setTint(if (badge.earned) Color.rgb(184, 134, 11) else Color.rgb(150, 140, 120))
    }
   )
  }, FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER))
  row.addView(medal, LinearLayout.LayoutParams(dp(60), dp(60)))

  val texts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
  texts.addView(
   label(context, badge.name, 17f, if (badge.earned) RupiUi.FOREST else RupiUi.MUTED).apply {
    typeface = RupiUi.fontExtraBold(context)
   }
  )
  badge.description?.let {
   texts.addView(
    label(context, it, 14f, if (badge.earned) RupiUi.INK else RupiUi.MUTED),
    LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) }
   )
  }
  texts.addView(
   if (badge.earned) {
    label(context, "¡Ganada!", 13f, Color.rgb(27, 83, 41)).apply {
     typeface = RupiUi.fontExtraBold(context)
     background = RupiUi.chip(context, Color.rgb(238, 247, 237), Color.rgb(148, 208, 161))
     setPadding(dp(10), dp(3), dp(10), dp(3))
    }
   } else {
    label(context, "Por descubrir · sigue aprendiendo", 13f, RupiUi.MUTED).apply {
     typeface = RupiUi.fontBold(context)
    }
   },
   LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(6) }
  )
  row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(14) })
  addView(row)
 }
}

/** Describe la tarjeta completa para lectores de pantalla (el contenido ya lo lee por partes). */
private fun ScreenScaffold.contentDescriptionForLastCard(description: String) {
 val container = currentContainer()
 container.contentDescription = description
 container.isFocusable = true
}

/**
 * Acceso a las insignias desde el perfil (equivale al botón "Mis Insignias" de la web): una fila
 * de medallas, doradas las ganadas, con el contador. Toda la tarjeta abre la vitrina completa.
 */
fun renderProfileBadges(
 scaffold: ScreenScaffold,
 host: LinearLayout,
 state: AchievementsUiState,
 onOpen: () -> Unit
) {
 host.removeAllViews()
 val badges = state.overview?.badges
 scaffold.into(host) {
  val context = currentContainer().context
  val earned = badges?.count { it.earned } ?: 0
  val card = LinearLayout(context).apply {
   orientation = LinearLayout.VERTICAL
   background = RupiUi.stickerCard(context, RupiUi.FLASHCARD_FRONT)
   setPadding(dp(16), dp(14), dp(14), dp(20))
   minimumHeight = dp(96)
   isClickable = true
   isFocusable = true
   contentDescription = if (badges == null) "Mis insignias. Toca para ver tus medallas."
   else "Mis insignias: $earned de ${badges.size} ganadas. Toca para ver tus medallas."
   val ripple = android.util.TypedValue()
   context.theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
   if (ripple.resourceId != 0) foreground = context.getDrawable(ripple.resourceId)
   setOnClickListener { onOpen() }
  }
  val head = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
  head.addView(
   iconBox(context, R.drawable.ic_award, Color.rgb(184, 134, 11), Color.rgb(255, 249, 230), Color.rgb(254, 233, 166)),
   LinearLayout.LayoutParams(dp(44), dp(44))
  )
  val titles = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
  titles.addView(label(context, "Mis insignias", 20f, RupiUi.FOREST, title = true))
  titles.addView(
   label(
    context,
    if (badges == null) "Toca para ver tus medallas" else "$earned de ${badges.size} ganadas",
    14f,
    Color.rgb(133, 95, 0)
   ).apply { typeface = RupiUi.fontExtraBold(context) }
  )
  head.addView(titles, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(12) })
  head.addView(ImageView(context).apply {
   setImageDrawable(context.getDrawable(R.drawable.ic_chevron_right)?.mutate()?.apply { setTint(RupiUi.FOREST) })
   importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
  }, LinearLayout.LayoutParams(dp(24), dp(24)))
  card.addView(head)

  if (!badges.isNullOrEmpty()) {
   val medals = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
   badges.forEach { badge ->
    val medal = FrameLayout(context).apply {
     background = GradientDrawable().apply {
      shape = GradientDrawable.OVAL
      if (badge.earned) {
       setColor(Color.rgb(255, 236, 190))
       setStroke(dp(3), RupiUi.SUN)
      } else {
       setColor(RupiUi.PAPER_DEEP)
       setStroke(dp(3), RupiUi.LINE)
      }
     }
     importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    medal.addView(ImageView(context).apply {
     setImageDrawable(
      context.getDrawable(if (badge.earned) R.drawable.ic_award else R.drawable.ic_lock)?.mutate()?.apply {
       setTint(if (badge.earned) Color.rgb(184, 134, 11) else Color.rgb(150, 140, 120))
      }
     )
    }, FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
    // Cada medalla es un círculo de 48 dp centrado en su porción, para que no se estiren.
    val slot = FrameLayout(context)
    slot.addView(medal, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER))
    medals.addView(slot, LinearLayout.LayoutParams(0, dp(52), 1f))
   }
   card.addView(medals, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
  }
  addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
 }
}
