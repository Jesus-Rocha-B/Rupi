package pe.rupi.mobile.ui.screens

import android.app.Activity
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.*
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi

internal fun Activity.showIncaLanding(
    watched: Boolean, won: Boolean, equipped: Boolean,
    onVideo: () -> Unit, onQuiz: () -> Unit, onEquip: () -> Unit
) {
    val ctx = this
    val forest = Color.rgb(14, 54, 39)
    val secondary = Color.rgb(72, 86, 77)
    fun dp(n: Int) = RupiUi.dp(ctx, n)
    fun label(value: String, size: Float, bold: Boolean = false) = TextView(ctx).apply {
        text = value
        textSize = size
        typeface = if (bold) RupiUi.fontExtraBold(ctx) else RupiUi.fontBody(ctx)
        setTextColor(if (bold) forest else secondary)
        includeFontPadding = false
    }
    val frame = FrameLayout(ctx).apply {
        setBackgroundColor(Color.WHITE)
        setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            insets
        }
    }
    val page = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), 0, dp(14), dp(8))
    }
    frame.addView(page, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
    frame.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
        val width = (v.width - v.paddingLeft - v.paddingRight).coerceAtMost(dp(640))
        if (width > 0 && page.layoutParams.width != width) {
            page.layoutParams = (page.layoutParams as FrameLayout.LayoutParams).apply { this.width = width }
        }
    }
    setContentView(frame)
    val scroll = ScrollView(ctx).apply { isFillViewport = true }
    page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
    val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    scroll.addView(body)
    fun row(view: View, gap: Int = 0) {
        body.addView(view, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(gap) })
    }
    row(label("←   Misiones", 19f, true).apply {
        gravity = Gravity.CENTER_VERTICAL
        minHeight = dp(48)
        isFocusable = true
        setOnClickListener { finish() }
    })
    row(label("Reto diario", 15f), 5)
    row(label("El reto de los incas", 31f, true), 4)
    row(ImageView(ctx).apply {
        setImageResource(R.drawable.inca_chasquis)
        adjustViewBounds = true
        scaleType = ImageView.ScaleType.FIT_CENTER
        contentDescription = "Ver video. Dos chasquis se pasan un mensaje en los Andes junto a Rupi."
        isFocusable = true
        setOnClickListener { onVideo() }
    }, 12)
    row(label("¿Cómo viajaba un mensaje por los Andes?", 20f, true), 10)
    row(label("Los chasquis corrían por turnos por el Qhapaq Ñan, la red de caminos que unía el Tahuantinsuyo.", 16f), 4)
    fun step(number: String, title: String, action: (() -> Unit)?) {
        val band = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
        val badge = label(number, 17f, true).apply {
            gravity = Gravity.CENTER
            background = RupiUi.rounded(Color.rgb(255, 196, 45), dp(24).toFloat())
        }
        band.addView(badge, dp(32), dp(32))
        band.addView(label(title, 18f, true), LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(10) })
        if (action != null) {
            band.minimumHeight = dp(48)
            band.isFocusable = true
            band.setOnClickListener { action() }
            if (number == "2") band.addView(label("›", 22f, true))
        }
        row(band, 6)
    }
    step("1", "Mira el video", onVideo)
    step("2", "Responde 10 preguntas", if (watched) onQuiz else null)
    // En pantallas amplias reparte el espacio; con letra grande el contenido se desplaza.
    body.addView(View(ctx), LinearLayout.LayoutParams(1, 0, 1f))
    val prize = LinearLayout(ctx).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(9), dp(8), dp(9), dp(8))
        background = RupiUi.rounded(Color.rgb(255, 245, 205), dp(16).toFloat())
    }
    prize.addView(ImageView(ctx).apply { setImageResource(R.drawable.inca_tunic) }, dp(56), dp(52))
    val caption = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    caption.addView(label("Rupi Inca", 21f, true))
    caption.addView(label(when {
        equipped -> "✓ Skin equipada"
        won -> "Equipar skin  ›"
        else -> "Se desbloquea con 8 aciertos"
    }, 15f))
    prize.addView(caption, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(10) })
    if (won && !equipped) {
        prize.isFocusable = true
        prize.setOnClickListener { onEquip() }
    }
    row(prize, 10)
    page.addView(Button(ctx).apply {
        text = "▶   Ver video"
        isAllCaps = false
        textSize = 20f
        minHeight = dp(54)
        typeface = RupiUi.fontExtraBold(ctx)
        setTextColor(Color.WHITE)
        backgroundTintList = null
        background = RupiUi.tactile(ctx, RupiUi.Kind.LEAF)
        setOnClickListener { onVideo() }
    }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
}
