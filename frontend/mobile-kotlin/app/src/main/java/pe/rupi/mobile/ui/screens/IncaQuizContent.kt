package pe.rupi.mobile.ui.screens

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import pe.rupi.mobile.RupiUi
import kotlin.math.roundToInt

internal fun Activity.showIncaQuestion(
    number: Int, total: Int, prompt: String, options: List<QuizOption>, correct: Int,
    recap: String, selected: Int, graded: Boolean, muted: Boolean, celebrate: Boolean,
    onMute: () -> Boolean, onSelect: (Int) -> Unit, onCheck: () -> Unit
) {
    fun dp(n: Int) = (resources.displayMetrics.density * n).roundToInt()
    val ink = Color.rgb(21, 56, 37)
    val cream = Color.rgb(255, 250, 237)
    val green = Color.rgb(39, 133, 49)
    val amber = Color.rgb(205, 92, 9)
    val neutral = Color.rgb(210, 202, 182)
    fun box(fill: Int, stroke: Int = fill, width: Int = 1) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(14).toFloat()
        setStroke(dp(width), stroke)
    }
    fun label(value: String, sp: Int) = TextView(this).apply {
        text = value
        textSize = sp.toFloat()
        setTextColor(ink)
        typeface = RupiUi.fontExtraBold(context)
        gravity = Gravity.CENTER
    }
    fun control(value: String) = Button(this).apply {
        text = value
        isAllCaps = false
        textSize = 17f
        typeface = RupiUi.fontExtraBold(context)
        setTextColor(ink)
        backgroundTintList = null
        background = box(Color.rgb(223, 246, 209))
        minWidth = 0
        setPadding(dp(12), 0, dp(12), 0)
    }
    val root = FrameLayout(this).apply { setBackgroundColor(cream) }
    root.setOnApplyWindowInsetsListener { view, insets ->
        view.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
            insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
        insets
    }
    val screen = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(5), dp(14), dp(8))
    }
    root.addView(screen, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
    root.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        val width = (root.width - root.paddingLeft - root.paddingRight).coerceAtMost(dp(640))
        if (width > 0 && screen.layoutParams.width != width) {
            screen.layoutParams = screen.layoutParams.apply { this.width = width }
        }
    }
    val toolbar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    toolbar.addView(control("‹  Misiones").apply { setOnClickListener { finish() } }, -2, dp(48))
    toolbar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
    val audio = control("")
    fun soundState(off: Boolean) {
        audio.text = if (off) "🔇" else "🔊"
        audio.contentDescription = if (off) "Activar música" else "Silenciar música"
    }
    soundState(muted)
    audio.setOnClickListener { soundState(onMute()) }
    toolbar.addView(audio, dp(52), dp(48))
    screen.addView(toolbar, -1, -2)
    val scroll = ScrollView(this).apply { isFillViewport = true }
    val body = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
    }
    scroll.addView(body)
    screen.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
    val title = FrameLayout(this).apply { background = box(Color.rgb(255, 222, 123)); clipToOutline = true }
    title.addView(label("Gran evento inca", 24).apply { setPadding(dp(14), dp(8), dp(14), dp(8)) }, -1, -2)
    val border = IncaBorder(this)
    title.overlay.add(border)
    title.addOnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
        border.layout(0, 0, right - left, bottom - top)
    }
    body.addView(title, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
    body.addView(label("Pregunta $number de $total", 16).apply { gravity = Gravity.START; setPadding(0, dp(7), 0, dp(3)) }, -1, -2)
    body.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = total; progress = number
        progressTintList = android.content.res.ColorStateList.valueOf(green)
    }, -1, dp(8))
    body.addView(label(prompt, 22).apply {
        gravity = Gravity.START; setPadding(0, dp(7), 0, dp(7))
    }, -1, -2)
    val cards = mutableListOf<LinearLayout>()
    val submit = control(if (!graded) "Comprobar" else if (selected == correct) "¡Correcto!" else if (number == total) "Ver resultado" else "Siguiente")
    var current = selected
    fun refresh() {
        cards.forEachIndexed { i, card ->
            val border = when {
                graded && i == correct -> green
                !graded && i == current -> amber
                else -> neutral
            }
            card.background = box(Color.WHITE, border, if (border == neutral) 1 else 3)
            card.isSelected = i == current
            card.contentDescription = options[i].label + if (graded && i == correct) ", respuesta correcta" else ""
        }
        submit.isEnabled = current >= 0 && !(graded && current == correct)
        submit.background = box(if (current >= 0) green else Color.rgb(218, 223, 213))
        submit.setTextColor(if (current >= 0) Color.WHITE else ink)
    }
    val imageHeight = (resources.configuration.screenHeightDp / 8).coerceIn(76, 126)
    options.chunked(2).forEachIndexed { rowIndex, pair ->
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER; weightSum = 2f }
        pair.forEachIndexed { col, option ->
            val i = rowIndex * 2 + col
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setPadding(dp(5), dp(5), dp(5), dp(5))
                isFocusable = true
                if (!graded) setOnClickListener { current = i; onSelect(i); refresh() }
            }
            val picture = FrameLayout(this)
            picture.addView(ImageView(this).apply {
                setImageResource(option.illustration)
                scaleType = ImageView.ScaleType.FIT_CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, -1, -1)
            if (celebrate && i == correct) picture.celebrateAnswer()
            card.addView(picture, -1, dp(imageHeight))
            card.addView(label(option.label, 16).apply {
                setPadding(dp(3), dp(3), dp(3), 0)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, -1, -2)
            cards.add(card)
            row.addView(card, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
        }
        body.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
    }
    if (graded && current != correct) {
        body.addView(label("Respuesta correcta: "+options[correct].label+"\n"+recap, 16).apply {
            setPadding(dp(8), dp(6), dp(8), dp(8))
        }, -1, -2)
    }
    submit.setOnClickListener { onCheck() }
    screen.addView(submit, -1, dp(52))
    refresh()
    setContentView(root)
}
