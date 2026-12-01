package pe.rupi.mobile.ui.screens

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.*
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import kotlin.math.*

private fun motionEnabled() = Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled()

/** One soft halo and an outward ring of four-point stars, clipped to the illustration. */
private class Sunburst(context: Context, val reward: Boolean) : View(context) {
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    private val star = Path().apply {
        moveTo(0f,-1f); lineTo(.22f,-.22f); lineTo(1f,0f); lineTo(.22f,.22f)
        lineTo(0f,1f); lineTo(-.22f,.22f); lineTo(-1f,0f); lineTo(-.22f,-.22f); close()
    }
    private val light = RadialGradient(0f, 0f, 1f, 0xffffe28a.toInt(), Color.TRANSPARENT, Shader.TileMode.CLAMP)
    private var phase = 0f
    private val pulse = ValueAnimator.ofFloat(0f,1f).apply {
        duration = if (reward) 1650L else 690L
        addUpdateListener { phase = it.animatedValue as Float; invalidate() }
    }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (motionEnabled()) pulse.start() }
    override fun onDetachedFromWindow() { pulse.cancel(); super.onDetachedFromWindow() }
    override fun onDraw(canvas: Canvas) {
        val intensity = sin(PI * phase).toFloat()
        if (intensity <= 0f) return
        val radius = min(width,height) * .5f
        val cx = width * .5f
        val cy = height * .49f
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(radius, radius)
        brush.shader = light
        brush.alpha = (155 * intensity).toInt()
        canvas.drawCircle(0f, 0f, 1f, brush)
        brush.shader = null
        canvas.restore()
        if (reward) {
            canvas.save()
            canvas.translate(cx, cy)
            brush.color = 0xffffbc37.toInt()
            brush.alpha = (110 * intensity).toInt()
            for (beam in 0 until 16) {
                canvas.rotate(22.5f)
                canvas.drawOval(-radius * .026f, radius * .35f, radius * .026f,
                    radius * (.77f + .62f * phase), brush)
            }
            canvas.restore()
        }
        val count = if (reward) 18 else 8
        for (i in 0 until count) {
            val angle = 2 * PI * i / count
            val reach = radius * (.36f + .54f * phase)
            val size = radius * intensity * (if (reward) .14f else if (i % 2 == 0) .10f else .065f)
            canvas.save()
            canvas.translate(cx + cos(angle).toFloat()*reach*(if (reward) width / (2f * radius) else 1f), cy + sin(angle).toFloat()*reach*(if (reward) height / (2f * radius) else 1f))
            canvas.scale(size, size)
            brush.color = if (i % 2 == 0) 0xffffb522.toInt() else 0xffffed91.toInt()
            brush.alpha = (255 * intensity).toInt()
            canvas.drawPath(star, brush)
            canvas.restore()
        }
    }
}

internal fun FrameLayout.celebrateAnswer() { addView(Sunburst(context, false), -1, -1) }

internal fun android.app.Activity.showIncaPrize(score: Int, animate: Boolean, equipped: Boolean,
    onEquip: () -> Unit, onMissions: () -> Unit) {
    val ctx = this
    val forest = Color.rgb(22, 69, 44)
    val honey = Color.rgb(255, 195, 57)
    val parchment = Color.rgb(255, 250, 236)
    fun dp(n: Int) = (resources.displayMetrics.density * n).roundToInt()
    fun plate(fill: Int, edge: Int, radius: Int) = GradientDrawable().apply {
        setColor(fill); setStroke(dp(2), edge); cornerRadius = dp(radius).toFloat()
    }
    fun title(value: String, size: Int, color: Int) = TextView(ctx).apply {
        text = value; textSize = size.toFloat(); setTextColor(color)
        typeface = RupiUi.fontExtraBold(ctx); gravity = Gravity.CENTER
        includeFontPadding = false
    }
    val root = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(parchment)
        systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        setOnApplyWindowInsetsListener { v, i ->
            v.setPadding(i.systemWindowInsetLeft, i.systemWindowInsetTop, i.systemWindowInsetRight, i.systemWindowInsetBottom)
            i
        }
    }
    val scroll = ScrollView(ctx).apply { isFillViewport = true }
    root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
    val body = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(16), dp(12), dp(16), dp(6))
    }
    scroll.addView(body)
    body.addView(title("✦   GRAN EVENTO INCA   ✦", 15, forest).apply {
        setPadding(dp(20),dp(7),dp(20),dp(7))
        background = plate(0xffffdf85.toInt(),honey,24)
    }, -2,-2)
    body.addView(title("¡Felicitaciones, aventurero!", 32, forest).apply {
        setPadding(0,dp(8),0,0)
    },-1,-2)
    body.addView(title("¡Obtuviste a Rupi Inca!", 24, 0xff995000.toInt()).apply {
        setPadding(0,dp(3),0,dp(12))
    },-1,-2)

    val frame = FrameLayout(ctx).apply {
        background = plate(0xffffe7a4.toInt(),0xffca811c.toInt(),20)
        clipToOutline = true
    }
    // Fill the available height on phones; keep the illustration scrollable on short screens.
    body.addView(frame, LinearLayout.LayoutParams(-1, dp(218), 1f))
    val surround = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(13),dp(14),dp(13),dp(13))
    }
    frame.addView(surround,-1,-1)
    val stage = FrameLayout(ctx).apply {
        background = plate(0xfffffbef.toInt(),0xffe8b33c.toInt(),14)
        clipToOutline = true
    }
    surround.addView(stage,LinearLayout.LayoutParams(-1,0,1f))
    val rupi = ImageView(ctx).apply {
        setImageResource(R.drawable.inca_skin)
        scaleType = ImageView.ScaleType.FIT_CENTER
        setPadding(dp(7),dp(6),dp(7),dp(6))
        contentDescription = "Rupi Inca con su báculo de oro"
    }
    stage.addView(rupi,-1,-1)
    surround.addView(title("★   $score de 10 aciertos   ★", 20, Color.WHITE).apply {
        background = plate(forest,0xff286342.toInt(),12)
        setPadding(dp(12),dp(7),dp(12),dp(7))
    },LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(6) })
    frame.addView(IncaBorder(ctx),-1,-1)
    val footer = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16),dp(4),dp(16),dp(10))
    }
    root.addView(footer,-1,-2)
    fun action(label: String, fill: Int, edge: Int, color: Int, click: () -> Unit): Button {
        val base = plate(edge,edge,24)
        val face = plate(fill,edge,24)
        val layers = android.graphics.drawable.LayerDrawable(arrayOf(base,face)).apply {
            setLayerInset(1,0,0,0,dp(2))
        }
        return Button(ctx).apply {
            text = label; isAllCaps = false; textSize = 21f; typeface = RupiUi.fontExtraBold(ctx)
            setTextColor(color); backgroundTintList = null; stateListAnimator = null
            background = android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x44ffffff),layers,null)
            minHeight = dp(54); setPadding(dp(12),dp(8),dp(12),dp(12))
            setOnClickListener { click() }
            footer.addView(this,LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(5) })
        }
    }
    action(if (equipped) "✓   Skin equipada" else "✦   Equipar skin",0xffa9ec82.toInt(),
        0xff74b85b.toInt(),forest,onEquip)
    action("❖   Volver a misiones",0xffffdf87.toInt(),0xffe4ab45.toInt(),forest,onMissions)
    setContentView(root)
    if (animate && motionEnabled()) {
        stage.addView(Sunburst(ctx,true),-1,-1)
        rupi.alpha = 0f; rupi.scaleX = .55f; rupi.scaleY = .55f
        rupi.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(160L)
            .setDuration(850L).setInterpolator(OvershootInterpolator(1.15f)).start()
    }
}
