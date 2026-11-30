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
        textSize = size + 2f
        typeface = if (bold) RupiUi.fontExtraBold(ctx) else RupiUi.fontBold(ctx)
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
    val mint = Color.rgb(153, 234, 128)
    fun surface(fill: Int, border: Int) = android.graphics.drawable.RippleDrawable(
        android.content.res.ColorStateList.valueOf(0x22000000),
        RupiUi.rounded(fill, dp(16).toFloat(), dp(2), border), null
    )
    body.addView(Button(ctx).apply {
        text = "Misiones"
        isAllCaps = false
        textSize = 21f
        typeface = RupiUi.fontExtraBold(ctx)
        setTextColor(forest)
        setPadding(dp(14), dp(4), dp(16), dp(4))
        compoundDrawablePadding = dp(7)
        setCompoundDrawablesRelativeWithIntrinsicBounds(getDrawable(R.drawable.ic_arrow_left)?.mutate()?.apply { setTint(forest) }, null, null, null)
        minHeight = dp(48)
        backgroundTintList = null
        background = surface(mint, Color.rgb(86, 179, 82))
        setOnClickListener { finish() }
    }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(5) })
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
    fun step(number: String, title: String, icon: Int, fill: Int, accent: Int, action: (() -> Unit)?) {
        val band = LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(60)
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = surface(fill, accent)
            if (action != null) {
                isFocusable = true
                setOnClickListener { action() }
            }
        }
        val badge = label(number, 18f, true).apply {
            gravity = Gravity.CENTER
            background = RupiUi.rounded(accent, dp(20).toFloat())
        }
        band.addView(badge, dp(36), dp(36))
        val words = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        words.addView(label(title, 19f, true))
        if (action == null) words.addView(label("Después del video", 14f))
        band.addView(words, LinearLayout.LayoutParams(0, -2, 1f).apply {
            marginStart = dp(10)
            marginEnd = dp(6)
        })
        band.addView(ImageView(ctx).apply {
            setImageResource(icon)
            setColorFilter(forest)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, dp(28), dp(28))
        row(band, 7)
    }
    step("1", "Mira el video", R.drawable.ic_play, Color.rgb(255, 225, 190), Color.rgb(255, 162, 65), onVideo)
    step("2", "Responde 10 preguntas", if (watched) R.drawable.ic_book else R.drawable.ic_lock,
        Color.rgb(255, 244, 179), Color.rgb(251, 198, 58), if (watched) onQuiz else null)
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
        textSize = 22f
        minHeight = dp(54)
        typeface = RupiUi.fontExtraBold(ctx)
        setTextColor(forest)
        backgroundTintList = null
        background = surface(mint, Color.rgb(86, 179, 82))
        setOnClickListener { onVideo() }
    }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
}
