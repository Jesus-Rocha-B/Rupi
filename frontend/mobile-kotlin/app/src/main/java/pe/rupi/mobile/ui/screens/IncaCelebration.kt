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
        duration = if (reward) 1150L else 690L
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
        val count = if (reward) 12 else 8
        for (i in 0 until count) {
            val angle = 2 * PI * i / count
            val reach = radius * (.36f + .54f * phase)
            val size = radius * intensity * (if (i % 2 == 0) .10f else .065f)
            canvas.save()
            canvas.translate(cx + cos(angle).toFloat()*reach, cy + sin(angle).toFloat()*reach)
            canvas.scale(size, size)
            brush.color = if (i % 2 == 0) 0xffffb522.toInt() else 0xffffed91.toInt()
            brush.alpha = (255 * intensity).toInt()
            canvas.drawPath(star, brush)
            canvas.restore()
        }
    }
}

internal fun FrameLayout.celebrateAnswer() { addView(Sunburst(context, false), -1, -1) }

internal fun LinearLayout.addIncaPrize(score: Int, animate: Boolean) {
    val ctx = context
    fun dp(value: Int) = (resources.displayMetrics.density * value).roundToInt()
    fun panel(fill: Int, edge: Int) = GradientDrawable().apply {
        cornerRadius = dp(23).toFloat(); setColor(fill); setStroke(dp(2),edge)
    }
    val card = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(12),dp(10),dp(12),dp(14))
        background = panel(0xfffffbef.toInt(),0xffedbd54.toInt())
    }
    addView(card, -1, -2)
    card.addView(TextView(ctx).apply {
        text = "★   $score de 10 aciertos"
        textSize = 19f; typeface = RupiUi.fontExtraBold(ctx)
        setTextColor(0xff704208.toInt()); gravity = Gravity.CENTER
        setPadding(dp(14),dp(4),dp(14),dp(4))
        background = panel(0xffffe49c.toInt(),0xffefba45.toInt())
    })
    val stage = FrameLayout(ctx)
    val height = (resources.configuration.screenHeightDp * .33f).roundToInt().coerceIn(145,315)
    card.addView(stage, -1, dp(height))
    val rupi = ImageView(ctx).apply {
        setImageResource(R.drawable.inca_skin)
        scaleType = ImageView.ScaleType.FIT_CENTER
        contentDescription = "Rupi Inca con su báculo de oro"
    }
    stage.addView(rupi, -1, -1)
    card.addView(TextView(ctx).apply {
        text = "Rupi Inca"; textSize = 29f; typeface = RupiUi.fontExtraBold(ctx)
        setTextColor(0xff194c30.toInt()); gravity = Gravity.CENTER
    })
    if (animate && motionEnabled()) {
        stage.addView(Sunburst(ctx,true), -1,-1)
        rupi.alpha = 0f; rupi.scaleX = .75f; rupi.scaleY = .75f
        rupi.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(170L)
            .setDuration(650L).setInterpolator(OvershootInterpolator(1.2f)).start()
    }
}
