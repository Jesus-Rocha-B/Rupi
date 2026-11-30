package pe.rupi.mobile.ui.screens

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi

private data class Question(val prompt: String, val options: List<String>, val answer: Int)
private val questions = listOf(
    Question("¿En qué cordillera vivieron los incas?", listOf("Los Alpes", "Los Andes", "El Himalaya"), 1),
    Question("¿Cuántos suyos tenía el Tahuantinsuyo?", listOf("Dos", "Seis", "Cuatro"), 2),
    Question("¿Cuál fue la capital del Tahuantinsuyo?", listOf("Cusco", "Chan Chan", "Caral"), 0),
    Question("¿Qué era el Qhapaq Ñan?", listOf("Un templo", "Una red de caminos", "Un cultivo"), 1),
    Question("¿Quién corría para llevar mensajes?", listOf("El agricultor", "El tejedor", "El chasqui"), 2),
    Question("¿Para qué servían los andenes?", listOf("Para cultivar en laderas", "Para guardar mensajes", "Para transportar agua en vasijas"), 0),
    Question("¿Cómo llegaba el agua a los cultivos?", listOf("En quipus", "Por canales de riego", "Por puentes"), 1),
    Question("¿Qué animal ayudaba a transportar cargas?", listOf("El cóndor", "El puma", "La llama"), 2),
    Question("¿Qué usarías para registrar cantidades con nudos?", listOf("Un quipu", "Una terraza", "Un canal"), 0),
    Question("¿A qué llamaban Inti los incas?", listOf("A la Luna", "Al Sol", "Al mar"), 1)
)

internal object IncaSkin {
    private fun store(context: Context) = context.getSharedPreferences("inca_event", Context.MODE_PRIVATE)
    fun identify(context: Context, server: String, student: String) {
        store(context).edit().putString("account", server.trimEnd('/') + "|" + student.trim().lowercase()).apply()
    }
    private fun key(context: Context, flag: String) = store(context).getString("account", null)?.let { "$it:$flag" }
    fun has(context: Context, flag: String) = key(context, flag)?.let { store(context).getBoolean(it, false) } == true
    fun mark(context: Context, flag: String) {
        key(context, flag)?.let { store(context).edit().putBoolean(it, true).apply() }
    }
}

class IncaEventActivity : Activity() {
    private enum class Page { INTRO, VIDEO, QUIZ, RESULT }
    private var page = Page.INTRO
    private var index = 0
    private var score = 0
    private var choice = -1
    private var graded = false
    private var muted = false
    private var watched = false
    private var position = 0
    private var player: MediaPlayer? = null
    private var video: VideoView? = null
    private lateinit var column: LinearLayout
    private val ink = Color.rgb(21, 61, 35)
    private val cream = Color.rgb(255, 249, 232)
    private val green = Color.rgb(35, 116, 38)
    private val orange = Color.rgb(211, 79, 0)
    private val gold = Color.rgb(246, 191, 69)
    private fun dp(v: Int) = (resources.displayMetrics.density * v + .5f).toInt()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        page = Page.valueOf(state?.getString("page") ?: "INTRO")
        index = state?.getInt("index") ?: 0
        score = state?.getInt("score") ?: 0
        choice = state?.getInt("choice") ?: -1
        graded = state?.getBoolean("graded") ?: false
        muted = state?.getBoolean("muted") ?: false
        position = state?.getInt("position") ?: 0
        watched = state?.getBoolean("watched") ?: IncaSkin.has(this, "watched")
        draw()
    }

    private fun line(label: String, size: Float, bold: Boolean = false) {
        column.addView(TextView(this).apply {
            text = label
            textSize = size
            gravity = Gravity.CENTER
            setTextColor(ink)
            typeface = if (bold) RupiUi.fontExtraBold(context) else RupiUi.fontBody(context)
            setPadding(0, dp(7), 0, dp(7))
        }, -1, -2)
    }
    private fun art(id: Int, height: Int, label: String): ImageView =
        ImageView(this).apply {
            setImageResource(id)
            contentDescription = label
            scaleType = ImageView.ScaleType.FIT_CENTER
            column.addView(this, -1, dp(height))
        }
    private fun button(label: String, fill: Int, action: () -> Unit): Button {
        val light = fill == cream || fill == gold
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 18f
            typeface = RupiUi.fontExtraBold(context)
            setTextColor(if (light) ink else Color.WHITE)
            backgroundTintList = null
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(fill)
                setStroke(dp(2), if (light) gold else fill)
            }
            minHeight = dp(52)
            setOnClickListener { action() }
            column.addView(this, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(9) })
        }
    }

    private fun draw() {
        video?.stopPlayback()
        video = null
        val scroll = ScrollView(this).apply { setBackgroundColor(cream); isFillViewport = true }
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
            insets
        }
        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(12), dp(18), dp(18))
        }
        scroll.addView(column)
        setContentView(scroll)
        val back = TextView(this).apply {
            text = "‹   Misiones"; textSize = 17f; setTextColor(green)
            gravity = Gravity.CENTER_VERTICAL; isFocusable = true
            setOnClickListener { finish() }
        }
        column.addView(back, -1, dp(48))
        line(when (page) {
            Page.INTRO -> "Retos diarios"
            Page.RESULT -> if (score >= 8) "¡Skin desbloqueada!" else "¡Buen intento!"
            else -> "Gran evento inca"
        }, 29f, true)
        art(R.drawable.inca_divider, 36, "Sol inca")
        when (page) {
            Page.INTRO -> {
                line("Gran evento inca", 29f, true)
                art(R.drawable.inca_cover, 205, "Ver video sobre los incas").setOnClickListener { openVideo() }
                line("Descubre el mundo de los incas", 23f, true)
                line("Mira el video y responde 10 preguntas. Con 8 aciertos ganas a Rupi Inca.", 19f)
                button("▶   Ver video", orange) { openVideo() }
                if (watched) button("Ir al cuestionario", green) { startQuiz() }
                if (IncaSkin.has(this, "won")) equipButton()
            }
            Page.VIDEO -> {
                line("Descubre el mundo de los incas", 22f, true)
                val view = VideoView(this)
                video = view
                column.addView(view, -1, dp(230))
                view.setMediaController(MediaController(this).apply { setAnchorView(view) })
                view.setOnPreparedListener { if (!isFinishing) { view.seekTo(position); if (hasWindowFocus()) view.start() } }
                view.setOnCompletionListener {
                    watched = true
                    IncaSkin.mark(this, "watched")
                    position = 0
                    startQuiz()
                }
                view.setOnErrorListener { _, _, _ ->
                    Toast.makeText(this, "Vuelve a abrir el video para reproducirlo.", Toast.LENGTH_LONG).show()
                    page = Page.INTRO; draw(); true
                }
                view.setVideoURI(Uri.parse("android.resource://$packageName/${R.raw.inca_journey}"))
                line("Después del video empieza el reto de 10 preguntas.", 18f)
            }
            Page.QUIZ -> quiz()
            Page.RESULT -> {
                line("$score de 10 aciertos", 24f, true)
                if (score >= 8) {
                    val skin = art(R.drawable.inca_skin, 290, "Rupi Inca con su báculo de oro")
                    skin.scaleX = .65f; skin.scaleY = .65f; skin.alpha = 0f
                    skin.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(750)
                        .setInterpolator(android.view.animation.OvershootInterpolator()).start()
                    line("Rupi Inca", 27f, true)
                    equipButton()
                } else {
                    line("Necesitas 8 aciertos. Puedes volver a ver el video y probar otra vez.", 20f)
                    button("Volver a ver el video", cream) { openVideo() }
                    button("Intentar otra vez", orange) { startQuiz() }
                }
                button("Volver a misiones", cream) { finish() }
            }
        }
        syncMusic()
    }
    private fun openVideo() { page = Page.VIDEO; position = 0; draw() }
    private fun startQuiz() {
        page = Page.QUIZ; index = 0; score = 0; choice = -1; graded = false; draw()
    }
    private fun equipButton() {
        val equipped = IncaSkin.has(this, "equipped")
        button(if (equipped) "✓   Skin equipada" else "Equipar skin", green) {
            IncaSkin.mark(this, "equipped")
            finish()
        }
    }
    private fun quiz() {
        val q = questions[index]
        line("Pregunta ${index + 1} de 10", 19f, true)
        column.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = questions.size; progress = index + 1
            progressTintList = android.content.res.ColorStateList.valueOf(gold)
        }, -1, dp(10))
        line(q.prompt, 26f, true)
        q.options.forEachIndexed { i, option ->
            button(if (graded && i == q.answer) "✓   $option" else option,
                when { graded && i == q.answer -> green; i == choice -> gold; else -> cream }
            ) { if (!graded) { choice = i; draw() } }
        }
        if (graded) line(if (choice == q.answer) "¡Correcto!" else "La respuesta es ${q.options[q.answer]}.", 18f, true)
        val next = button(if (!graded) "Comprobar" else if (index == 9) "Ver resultado" else "Siguiente", orange) {
            if (!graded) {
                graded = true
                if (choice == q.answer) score++
            } else if (index == questions.lastIndex) {
                page = Page.RESULT
                if (score >= 8) IncaSkin.mark(this, "won")
            } else {
                index++; choice = -1; graded = false
            }
            draw()
        }
        next.isEnabled = graded || choice >= 0
        next.alpha = if (next.isEnabled) 1f else .55f
        button(if (muted) "Activar música" else "Silenciar música", cream) { muted = !muted; draw() }
    }
    private var foreground = false
    private fun syncMusic() {
        if (page != Page.QUIZ || muted || !foreground) {
            player?.release(); player = null
        } else if (player == null) {
            player = MediaPlayer.create(this, R.raw.inca_melody)?.apply {
                isLooping = true; setVolume(.30f, .30f); start()
            }
        }
    }
    override fun onResume() { super.onResume(); foreground = true; syncMusic(); video?.start() }
    override fun onPause() {
        foreground = false; syncMusic()
        video?.let { position = it.currentPosition; it.pause() }
        super.onPause()
    }
    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("page", page.name); out.putInt("index", index); out.putInt("score", score)
        out.putInt("choice", choice); out.putBoolean("graded", graded); out.putBoolean("watched", watched)
        out.putBoolean("muted", muted); out.putInt("position", video?.currentPosition ?: position)
    }
    override fun onDestroy() { video?.stopPlayback(); player?.release(); super.onDestroy() }
}
