package pe.rupi.mobile.ui.screens

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.content.Intent
import android.content.ActivityNotFoundException
import android.media.AudioAttributes
import android.media.SoundPool
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi

private data class Question(val prompt: String, val options: List<String>, val answer: Int, val recap: String)
private val questions = listOf(
    Question(
        "Según la leyenda, ¿qué señal indicó a Manco Cápac y Mama Ocllo dónde fundar el Cusco?",
        listOf("El bastón de oro se hundió", "Encontraron un puente de cuerda", "Una llama se detuvo a beber"), 0,
        "0:39 · Inti les dio un bastón. Cuando se hundió en un valle fértil, allí fundaron su ciudad."
    ),
    Question(
        "Después de defender el Cusco de los chancas, ¿qué nombre tomó el joven vencedor?",
        listOf("Atahualpa", "Pachacútec", "Huáscar"), 1,
        "1:29 · El defensor del Cusco tomó el nombre de Pachacútec, «el que transforma el mundo»."
    ),
    Question(
        "¿Qué lugar en lo alto de una montaña se construyó como residencia de descanso?",
        listOf("Cajamarca", "El lago Titicaca", "Machu Picchu"), 2,
        "2:04 · El video muestra Machu Picchu con sus terrazas, templos y fuentes."
    ),
    Question(
        "¿Qué idea expresa el nombre Tahuantinsuyo?",
        listOf("Cuatro regiones unidas", "Cuatro tipos de cultivo", "Cuatro templos del Sol"), 0,
        "2:40 · Las cuatro regiones formaban un solo imperio."
    ),
    Question(
        "Si tenías que enviar un mensaje por el Qhapaq Ñan, ¿cómo viajaba?",
        listOf("Lo enviaban río abajo", "Los chasquis corrían por relevos", "Una sola llama llevaba todos los mensajes"), 1,
        "2:51 · El Qhapaq Ñan unía los pueblos. Un chasqui entregaba el mensaje al siguiente."
    ),
    Question(
        "¿Cómo podía un encargado registrar cuántas llamas tenía un pueblo?",
        listOf("Dibujando cada llama en un muro", "Contando los puentes del camino", "Usando los nudos de un quipu"), 2,
        "3:15 · En el quipu, los nudos y su posición permitían registrar cantidades."
    ),
    Question(
        "Una familia ayuda a construir andenes cuando le toca su turno. ¿Qué sistema está practicando?",
        listOf("La mita", "El relevo de chasquis", "El intercambio de quipus"), 0,
        "3:37 · En la mita se aportaba trabajo por turnos para obras de la comunidad."
    ),
    Question(
        "Si un año había mala cosecha, ¿dónde se encontraba la comida guardada?",
        listOf("En los puentes", "En las colcas", "En los quipus"), 1,
        "3:49 · Las colcas eran almacenes donde se conservaban alimentos como el chuño."
    ),
    Question(
        "¿Por qué el imperio estaba debilitado cuando llegaron los españoles?",
        listOf("Porque faltaban caminos", "Porque se abandonaron todos los cultivos", "Por la viruela y la guerra entre Huáscar y Atahualpa"), 2,
        "4:27 · La epidemia y la lucha por el trono debilitaron al imperio."
    ),
    Question(
        "¿Qué ejemplo del final del video muestra que la herencia inca sigue viva?",
        listOf("Millones de personas hablan quechua", "Los chasquis reparten todo el correo", "El sapa inca gobierna desde el Cusco"), 0,
        "6:26 · El quechua se sigue hablando y Machu Picchu continúa recibiendo visitantes."
    )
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
    private var externalVideoOpened = false
    private var pool: SoundPool? = null
    private var sample = 0
    private var stream = 0
    private var loaded = false
    private var video: WebView? = null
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
        externalVideoOpened = state?.getBoolean("externalVideoOpened") ?: false
        watched = state?.getBoolean("watched") ?: IncaSkin.has(this, "watched-XqSdoecnqQw")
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
        disposeVideo()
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
                line("La historia completa de los incas · Del Perú a ti", 18f)
                showYoutubePlayer()
                line("Mira el video con internet. Al terminar se abrirá el cuestionario.", 16f)
                button("Abrir en YouTube", cream) {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=XqSdoecnqQw")))
                        externalVideoOpened = true
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(this, "Abre el video con el reproductor de arriba.", Toast.LENGTH_LONG).show()
                    }
                }
                val continueButton = button("Ya vi el video · Empezar reto", green) { finishVideo() }
                continueButton.visibility = if (externalVideoOpened) View.VISIBLE else View.GONE
                externalContinue = continueButton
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
    private var externalContinue: Button? = null

    private fun openVideo() {
        page = Page.VIDEO
        externalVideoOpened = false
        draw()
    }

    private fun finishVideo() {
        if (page != Page.VIDEO) return
        watched = true
        IncaSkin.mark(this, "watched-XqSdoecnqQw")
        startQuiz()
    }

    private fun disposeVideo() {
        externalContinue = null
        video?.let { view ->
            (view.parent as? android.view.ViewGroup)?.removeView(view)
            view.stopLoading()
            view.destroy()
        }
        video = null
    }

    private fun showYoutubePlayer() {
        val view = WebView(this)
        video = view
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
        }
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(web: WebView, request: WebResourceRequest): Boolean {
                if (!request.isForMainFrame) return false
                if (request.url.toString() == "https://pe.rupi.mobile/ended") {
                    web.post { if (video === web) finishVideo() }
                }
                return true
            }
        }
        column.addView(view, -1, dp(240))
        val html = """
            <meta name="viewport" content="width=device-width,initial-scale=1">
            <style>*{margin:0}html,body,#player{width:100%;height:100%;background:#182820}</style>
            <div id="player"></div><script src="https://www.youtube.com/iframe_api"></script>
            <script>
            function onYouTubeIframeAPIReady(){
              new YT.Player('player',{videoId:'XqSdoecnqQw',
                playerVars:{playsinline:1,hl:'es',origin:'https://pe.rupi.mobile'},
                events:{onStateChange:function(e){
                  if(e.data===YT.PlayerState.ENDED)location.href='/ended';
                }}});
            }
            </script>
        """.trimIndent()
        view.loadDataWithBaseURL("https://pe.rupi.mobile/", html, "text/html", "UTF-8", null)
    }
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
        if (graded) line(q.recap, 16f)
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
        if (page != Page.QUIZ) {
            releaseMusic()
            return
        }
        if (!foreground || muted) {
            if (stream != 0) pool?.pause(stream)
            return
        }
        if (pool == null) {
            val sound = SoundPool.Builder().setMaxStreams(1).setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
            ).build()
            pool = sound
            sound.setOnLoadCompleteListener { source, _, status ->
                if (source === pool && status == 0) {
                    loaded = true
                    syncMusic()
                }
            }
            sample = sound.load(this, R.raw.inca_melody, 1)
        } else if (loaded) {
            if (stream == 0) stream = pool!!.play(sample, .35f, .35f, 1, -1, 1f)
            else pool?.resume(stream)
        }
    }
    private fun releaseMusic() {
        pool?.release()
        pool = null
        loaded = false
        stream = 0
    }
    override fun onResume() {
        super.onResume()
        foreground = true
        video?.onResume()
        if (externalVideoOpened) externalContinue?.visibility = View.VISIBLE
        syncMusic()
    }
    override fun onPause() {
        foreground = false
        syncMusic()
        video?.onPause()
        super.onPause()
    }
    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("page", page.name); out.putInt("index", index); out.putInt("score", score)
        out.putInt("choice", choice); out.putBoolean("graded", graded); out.putBoolean("watched", watched)
        out.putBoolean("muted", muted); out.putBoolean("externalVideoOpened", externalVideoOpened)
    }
    override fun onDestroy() { disposeVideo(); releaseMusic(); super.onDestroy() }
}
