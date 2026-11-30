package pe.rupi.mobile.ui.screens

import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathDashPathEffect
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi

/** Cenefa continua. Ajusta el número de escalones al perímetro real, incluso al girar la pantalla. */
internal class IncaBorder(context: android.content.Context) : View(context) {
    private val density = resources.displayMetrics.density
    private val outline = Path()
    private val embroidery = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(163, 87, 12) }

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val inset = 5f * density
        outline.reset()
        if (w <= 2 * inset || h <= 2 * inset) return
        outline.addRoundRect(RectF(inset, inset, w - inset, h - inset),
            8f * density, 8f * density, Path.Direction.CW)
        val perimeter = PathMeasure(outline, true).length
        val repeats = (perimeter / (18f * density)).toInt().coerceAtLeast(1)
        val pitch = perimeter / repeats
        val unit = pitch / 7f
        val rise = 2.8f * density
        val step = Path().apply {
            moveTo(0f, rise)
            lineTo(0f, 0f); lineTo(unit, 0f); lineTo(unit, -rise)
            lineTo(3 * unit, -rise); lineTo(3 * unit, 0f)
            lineTo(4 * unit, 0f); lineTo(4 * unit, rise)
            close()
        }
        embroidery.pathEffect = PathDashPathEffect(step, pitch, 0f, PathDashPathEffect.Style.ROTATE)
        embroidery.style = Paint.Style.STROKE
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawPath(outline, embroidery)
    }
}

internal fun LinearLayout.addIncaVideoContent(
    onBack: () -> Unit,
    mountPlayer: (FrameLayout) -> Unit,
    onYoutube: () -> Unit
) {
    val ctx = context
    val ink = Color.rgb(17, 53, 33)
    val mint = Color.rgb(195, 239, 204)
    val gold = Color.rgb(251, 185, 21)
    fun dp(value: Int) = RupiUi.dp(ctx, value)
    fun label(value: String, size: Float, bold: Boolean = true) = TextView(ctx).apply {
        text = value
        textSize = size
        includeFontPadding = false
        gravity = Gravity.CENTER
        setTextColor(ink)
        typeface = if (bold) RupiUi.fontExtraBold(ctx) else RupiUi.fontBold(ctx)
    }
    fun row(view: View, margin: Int, height: Int = -2) {
        addView(view, LinearLayout.LayoutParams(-1, height).apply { topMargin = dp(margin) })
    }
    fun action(value: String, size: Float, fill: Int, click: () -> Unit) = Button(ctx).apply {
        text = value
        textSize = size
        typeface = RupiUi.fontExtraBold(ctx)
        isAllCaps = false
        setTextColor(ink)
        minHeight = dp(48)
        setPadding(dp(15), dp(4), dp(15), dp(4))
        backgroundTintList = null
        background = RippleDrawable(ColorStateList.valueOf(0x22000000),
            RupiUi.rounded(fill, dp(18).toFloat()), null)
        setOnClickListener { click() }
    }
    addView(action("←  Misiones", 19f, mint, onBack), LinearLayout.LayoutParams(-2, -2).apply {
        gravity = Gravity.START
    })
    val eventHeading = FrameLayout(ctx).apply {
        background = RupiUi.rounded(Color.rgb(255, 237, 171), dp(15).toFloat(), dp(2), gold)
        clipToOutline = true
    }
    eventHeading.addView(label("Gran evento inca", 32f).apply {
        setPadding(dp(19), dp(14), dp(19), dp(14))
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            typeface = android.graphics.Typeface.create(typeface, 900, false)
            isAccessibilityHeading = true
        }
    }, FrameLayout.LayoutParams(-1, -2))
    val headingBorder = IncaBorder(ctx)
    eventHeading.overlay.add(headingBorder)
    eventHeading.addOnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
        headingBorder.layout(0, 0, right - left, bottom - top)
    }
    row(eventHeading, 8)
    row(label("Descubre el mundo de los incas", 29f), 4)
    row(label("Video de Del Perú a ti", 17f, false), 5)

    val frame = object : FrameLayout(ctx) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val innerWidth = View.MeasureSpec.getSize(widthMeasureSpec) - dp(22)
            val height = (innerWidth * 9 / 16).coerceIn(dp(200), dp(360)) + dp(22)
            super.onMeasure(widthMeasureSpec, View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        }
    }.apply {
        background = RupiUi.rounded(gold, dp(12).toFloat())
        clipToOutline = true
    }
    val playerSlot = FrameLayout(ctx)
    frame.addView(playerSlot, FrameLayout.LayoutParams(-1, -1).apply { setMargins(dp(11), dp(11), dp(11), dp(11)) })
    frame.addView(IncaBorder(ctx), -1, -1)
    row(frame, 10)
    mountPlayer(playerSlot)

    val guide = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
    guide.addView(ImageView(ctx).apply {
        setImageResource(R.drawable.inca_video_guide)
        adjustViewBounds = true
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }, LinearLayout.LayoutParams(0, dp(112), .36f))
    guide.addView(label("¡Presta mucha atención al video, Rupi lover!", 19f).apply {
        setPadding(dp(12), dp(10), dp(12), dp(10))
        background = RupiUi.rounded(mint, dp(20).toFloat())
    }, LinearLayout.LayoutParams(0, -2, .64f))
    row(guide, 6)
    val tips = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = RupiUi.rounded(Color.rgb(255, 248, 223), dp(16).toFloat(), dp(2), gold)
        setPadding(dp(12), dp(8), dp(12), dp(8))
    }
    fun tip(icon: Int, message: String) {
        val band = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
        band.addView(ImageView(ctx).apply { setImageResource(icon); setColorFilter(ink) }, dp(26), dp(26))
        band.addView(label(message, 17f).apply { gravity = Gravity.START }, LinearLayout.LayoutParams(0, -2, 1f).apply {
            marginStart = dp(12)
        })
        tips.addView(band, -1, -2)
    }
    tip(android.R.drawable.ic_menu_info_details, "Mira el video con internet. Al terminar, empieza el cuestionario.")
    tips.addView(View(ctx).apply { setBackgroundColor(gold) }, LinearLayout.LayoutParams(-1, dp(1)).apply {
        topMargin = dp(8); bottomMargin = dp(8)
    })
    tip(R.drawable.ic_arrow_left, "Si lo ves en YouTube, vuelve a Rupi para empezar el reto.")
    row(tips, 4)
    addView(View(ctx), LinearLayout.LayoutParams(1, 0, 1f))
    row(action("Abrir en YouTube   ↗", 21f, Color.rgb(255, 163, 65), onYoutube), 10)
}
