package pe.rupi.mobile.ui.screens

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.content.Intent
import android.content.ActivityNotFoundException
import android.media.MediaPlayer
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
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import pe.rupi.mobile.data.remote.EventDetailData
import pe.rupi.mobile.data.remote.NetworkErrors

internal data class QuizOption(val label: String, val illustration: Int)
private data class Question(val prompt: String, val options: List<QuizOption>, val answer: Int, val recap: String)
private val questions = listOf(
    Question(
        "Según la leyenda, ¿qué señal indicó a Manco Cápac y Mama Ocllo dónde fundar el Cusco?",
        listOf(
            QuizOption("El bastón de oro se hundió", R.drawable.inca_answer_1_0),
            QuizOption("Encontraron un puente de cuerda", R.drawable.inca_answer_1_1),
            QuizOption("Una llama se detuvo a beber", R.drawable.inca_answer_1_2)
        ), 0,
        "0:39 · Inti les dio un bastón. Cuando se hundió en un valle fértil, allí fundaron su ciudad."
    ),
    Question(
        "Después de defender el Cusco de los chancas, ¿qué nombre tomó el joven vencedor?",
        listOf(
            QuizOption("Atahualpa", R.drawable.inca_answer_2_0),
            QuizOption("Pachacútec", R.drawable.inca_answer_2_1),
            QuizOption("Huáscar", R.drawable.inca_answer_2_2)
        ), 1,
        "1:29 · El defensor del Cusco tomó el nombre de Pachacútec, «el que transforma el mundo»."
    ),
    Question(
        "¿Qué lugar en lo alto de una montaña se construyó como residencia de descanso?",
        listOf(
            QuizOption("Cajamarca", R.drawable.inca_answer_3_0),
            QuizOption("El lago Titicaca", R.drawable.inca_answer_3_1),
            QuizOption("Machu Picchu", R.drawable.inca_answer_3_2)
        ), 2,
        "2:04 · El video muestra Machu Picchu con sus terrazas, templos y fuentes."
    ),
    Question(
        "¿Qué idea expresa el nombre Tahuantinsuyo?",
        listOf(
            QuizOption("Cuatro regiones unidas", R.drawable.inca_answer_4_0),
            QuizOption("Cuatro tipos de cultivo", R.drawable.inca_answer_4_1),
            QuizOption("Cuatro templos del Sol", R.drawable.inca_answer_4_2)
        ), 0,
        "2:40 · Las cuatro regiones formaban un solo imperio."
    ),
    Question(
        "Si tenías que enviar un mensaje por el Qhapaq Ñan, ¿cómo viajaba?",
        listOf(
            QuizOption("Lo enviaban río abajo", R.drawable.inca_answer_5_0),
            QuizOption("Los chasquis corrían por relevos", R.drawable.inca_answer_5_1),
            QuizOption("Una sola llama llevaba todos los mensajes", R.drawable.inca_answer_5_2)
        ), 1,
        "2:51 · El Qhapaq Ñan unía los pueblos. Un chasqui entregaba el mensaje al siguiente."
    ),
    Question(
        "¿Cómo podía un encargado registrar cuántas llamas tenía un pueblo?",
        listOf(
            QuizOption("Dibujando cada llama en un muro", R.drawable.inca_answer_6_0),
            QuizOption("Contando los puentes del camino", R.drawable.inca_answer_6_1),
            QuizOption("Usando los nudos de un quipu", R.drawable.inca_answer_6_2)
        ), 2,
        "3:15 · En el quipu, los nudos y su posición permitían registrar cantidades."
    ),
    Question(
        "Una familia ayuda a construir andenes cuando le toca su turno. ¿Qué sistema está practicando?",
        listOf(
            QuizOption("La mita", R.drawable.inca_answer_7_0),
            QuizOption("El relevo de chasquis", R.drawable.inca_answer_7_1),
            QuizOption("El intercambio de quipus", R.drawable.inca_answer_7_2)
        ), 0,
        "3:37 · En la mita se aportaba trabajo por turnos para obras de la comunidad."
    ),
    Question(
        "Si un año había mala cosecha, ¿dónde se encontraba la comida guardada?",
        listOf(
            QuizOption("En los puentes", R.drawable.inca_answer_8_0),
            QuizOption("En las colcas", R.drawable.inca_answer_8_1),
            QuizOption("En los quipus", R.drawable.inca_answer_8_2)
        ), 1,
        "3:49 · Las colcas eran almacenes donde se conservaban alimentos como el chuño."
    ),
    Question(
        "¿Por qué el imperio estaba debilitado cuando llegaron los españoles?",
        listOf(
            QuizOption("Porque faltaban caminos", R.drawable.inca_answer_9_0),
            QuizOption("Porque se abandonaron todos los cultivos", R.drawable.inca_answer_9_1),
            QuizOption("Por la viruela y la guerra entre Huáscar y Atahualpa", R.drawable.inca_answer_9_2)
        ), 2,
        "4:27 · La epidemia y la lucha por el trono debilitaron al imperio."
    ),
    Question(
        "¿Qué ejemplo del final del video muestra que la herencia inca sigue viva?",
        listOf(
            QuizOption("Millones de personas hablan quechua", R.drawable.inca_answer_10_0),
            QuizOption("Los chasquis reparten todo el correo", R.drawable.inca_answer_10_1),
            QuizOption("El sapa inca gobierna desde el Cusco", R.drawable.inca_answer_10_2)
        ), 0,
        "6:26 · El quechua se sigue hablando y Machu Picchu continúa recibiendo visitantes."
    )
)

/**
 * Copia local del avance del evento en esta cuenta. El dueño del dato es el servidor (`/student/events`):
 * esta copia solo se escribe con lo que el servidor confirma, para que las pantallas que la leen (perfil,
 * rutas, Misiones) muestren lo mismo que la web sin esperar la red. Lo que este celular guardó antes de que
 * el evento viviera en el servidor se le envía una sola vez ([IncaEventSync]).
 */
internal object IncaSkin {
    const val EVENT_CODE = "reto-de-los-incas"
    const val REWARD_CODE = "RUPI_INCA"
    private const val WATCHED = "watched-XqSdoecnqQw"
    private fun store(context: Context) = context.getSharedPreferences("inca_event", Context.MODE_PRIVATE)
    fun identify(context: Context, server: String, student: String) {
        store(context).edit().putString("account", server.trimEnd('/') + "|" + student.trim().lowercase()).apply()
    }
    private fun key(context: Context, flag: String) = store(context).getString("account", null)?.let { "$it:$flag" }
    fun has(context: Context, flag: String) = key(context, flag)?.let { store(context).getBoolean(it, false) } == true
    fun set(context: Context, flag: String, value: Boolean) {
        key(context, flag)?.let { store(context).edit().putBoolean(it, value).apply() }
    }
    fun mark(context: Context, flag: String) = set(context, flag, true)
    fun watched(context: Context) = has(context, WATCHED)
    /** Mejor puntaje del evento en esta cuenta (0 si todavía no terminó el cuestionario). */
    fun bestScore(context: Context): Int = key(context, "best")?.let { store(context).getInt(it, 0) } ?: 0
    /** PROXIMO, ACTIVO o TERMINADO, según la última respuesta del servidor (ACTIVO si nunca se consultó). */
    fun state(context: Context): String = key(context, "state")?.let { store(context).getString(it, null) } ?: "ACTIVO"
    fun endsAt(context: Context): String? = key(context, "endsAt")?.let { store(context).getString(it, null) }
    fun migrated(context: Context) = has(context, "migrated")
    fun hasLocalProgress(context: Context) =
        has(context, "played") || has(context, "won") || has(context, WATCHED) || has(context, "equipped")

    /** Deja la copia local igual a lo que dice el servidor. */
    fun applyServer(context: Context, summary: pe.rupi.mobile.data.remote.EventSummaryData) {
        val account = store(context).getString("account", null) ?: return
        val progress = summary.progress
        val won = progress.completed || summary.reward?.won == true
        store(context).edit()
            .putBoolean("$account:$WATCHED", progress.videoWatched)
            .putBoolean("$account:played", progress.attempts > 0 || won)
            .putBoolean("$account:won", won)
            .putBoolean("$account:equipped", summary.reward?.equipped == true)
            .putInt("$account:best", progress.bestScore ?: 0)
            .putString("$account:state", summary.state)
            .putString("$account:endsAt", summary.endsAt)
            .putBoolean("$account:migrated", true)
            .apply()
    }

    /**
     * Lo equipado que llega del servidor (vestuario o `/accessories/equipped`) también actualiza la skin. Antes
     * de importar el avance de este celular no se toca: esa marca local todavía tiene que viajar al servidor.
     */
    fun applyEquipped(context: Context, equippedByType: Map<String, String>) {
        if (!migrated(context) && hasLocalProgress(context)) return
        set(context, "equipped", equippedByType["SKIN"] == REWARD_CODE)
    }
}

/** Trae el evento del servidor y, la primera vez, le pasa lo que este celular había guardado antes. */
internal object IncaEventSync {
    suspend fun refresh(context: Context, remote: pe.rupi.mobile.data.remote.RupiEventsRemote): pe.rupi.mobile.data.remote.EventSummaryData? {
        var summary = remote.list().firstOrNull { it.code == IncaSkin.EVENT_CODE } ?: return null
        val serverEmpty = summary.progress.attempts == 0 && !summary.progress.videoWatched &&
            !summary.progress.completed && summary.reward?.won != true
        if (!IncaSkin.migrated(context) && IncaSkin.hasLocalProgress(context) && serverEmpty) {
            summary = remote.importLocal(
                IncaSkin.EVENT_CODE,
                best = IncaSkin.bestScore(context).takeIf { IncaSkin.has(context, "played") || it > 0 },
                watched = IncaSkin.watched(context),
                won = IncaSkin.has(context, "won"),
                equipped = IncaSkin.has(context, "equipped")
            )
        }
        IncaSkin.applyServer(context, summary)
        return summary
    }
}

class IncaEventActivity : Activity() {
    private enum class Page { INTRO, VIDEO, QUIZ, RESULT }
    private var page = Page.INTRO
    private var index = 0
    private var score = 0
    private var choice = -1
    private var graded = false
    private var fanfare: MediaPlayer? = null
    private var revealPrize = false
    private var muted = false
    private var watched = false
    private var externalVideoOpened = false
    private var pool: SoundPool? = null
    private var sample = 0
    private var stream = 0
    private var loaded = false
    private var video: WebView? = null
    private lateinit var column: LinearLayout
    // Avance que confirma el servidor (el mismo de la web): preguntas con sus ids, respuestas y calificación.
    private val scope = MainScope()
    private val remote get() = (application as pe.rupi.mobile.RupiApplication).container.eventsRemote
    private var detail: EventDetailData? = null
    private val answers = LinkedHashMap<String, String>()
    private var correctIndex = -1
    private var recap = ""
    private var busy = false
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
        watched = state?.getBoolean("watched") ?: IncaSkin.watched(this)
        correctIndex = state?.getInt("correctIndex") ?: -1
        recap = state?.getString("recap").orEmpty()
        val savedQuestions = state?.getStringArray("answerQuestions")
        val savedOptions = state?.getStringArray("answerOptions")
        if (savedQuestions != null && savedOptions != null) savedQuestions.zip(savedOptions).forEach { (q, o) -> answers[q] = o }
        if (page == Page.QUIZ || page == Page.RESULT) {
            // Sin las preguntas del servidor no se puede seguir el cuestionario: se vuelve a la presentación.
            page = Page.INTRO
        }
        draw()
        loadEvent()
    }

    /** Trae el evento del servidor (y, la primera vez, el avance que este celular tenía guardado). */
    private fun loadEvent(then: (() -> Unit)? = null) {
        scope.launch {
            try {
                val container = (application as pe.rupi.mobile.RupiApplication).container
                if (container.sessionHolder.get() == null) container.authRepository.restoreInitialSession()
                IncaEventSync.refresh(this@IncaEventActivity, remote)
                val loaded = remote.detail(IncaSkin.EVENT_CODE)
                IncaSkin.applyServer(this@IncaEventActivity, loaded.summary)
                detail = loaded
                watched = loaded.summary.progress.videoWatched
                if (page == Page.INTRO) draw()
                then?.invoke()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                toast("Necesitas internet para el evento. ${NetworkErrors.friendlyMessage(e)}")
            }
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    /** El evento solo se juega mientras está abierto; lo ganado se conserva después. */
    private fun playable(): Boolean = when (detail?.summary?.state ?: IncaSkin.state(this)) {
        "TERMINADO" -> { toast("El evento ya terminó. Lo que ganaste sigue siendo tuyo."); false }
        "PROXIMO" -> { toast("El evento todavía no empieza."); false }
        else -> true
    }

    private fun totalQuestions() = detail?.questions?.size ?: IncaEventStatus.QUESTIONS

    private fun equipReward() {
        if (busy) return
        busy = true
        scope.launch {
            try {
                remote.equipReward(IncaSkin.REWARD_CODE, true)
                IncaSkin.set(this@IncaEventActivity, "equipped", true)
                draw()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(NetworkErrors.friendlyMessage(e))
            } finally {
                busy = false
            }
        }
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
            stateListAnimator = null
            // Volumen sólido que se hunde al tocarlo (crema con borde dorado o naranja con borde bosque).
            background = if (light) OfflineLook.pressable(context, fill, gold, RupiUi.SUN_DARK, 18, 4)
                else OfflineLook.pressable(context, RupiUi.ORANGE, RupiUi.FOREST, RupiUi.FOREST, 18, 4)
            setPadding(dp(12), 0, dp(12), dp(4))
            minHeight = dp(56)
            setOnClickListener { action() }
            column.addView(this, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(9) })
        }
    }

    private fun draw() {
        disposeVideo()
        if (page == Page.INTRO) {
            showIncaLanding(watched, IncaSkin.has(this, "won"), IncaSkin.has(this, "equipped"),
                onVideo = ::openVideo, onQuiz = ::startQuiz, onEquip = ::equipReward)
            syncMusic()
            return
        }
        if (page == Page.QUIZ) {
            quiz()
            syncMusic()
            return
        }
        if (page == Page.RESULT && score >= IncaEventStatus.GOAL) {
            showIncaPrize(score, revealPrize, IncaSkin.has(this, "equipped"), onEquip = ::equipReward, onMissions = ::finish)
            syncMusic()
            if (revealPrize && foreground && !muted) {
                fanfare = MediaPlayer.create(this, R.raw.inca_fanfare)?.apply {
                    setVolume(.55f, .55f)
                    setOnCompletionListener { releaseFanfare() }
                    start()
                }
            }
            revealPrize = false
            return
        }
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
        if (page == Page.VIDEO) {
            scroll.setBackgroundColor(Color.WHITE)
            column.setPadding(dp(12), dp(6), dp(12), dp(12))
            column.addIncaVideoContent(::finish, ::showYoutubePlayer, ::openExternalVideo)
            syncMusic()
            return
        }
        val back = Button(this).apply {
            text = iconText(context, R.drawable.ic_arrow_left, ink, "Misiones", 18)
            contentDescription = "Volver a Misiones"
            isAllCaps = false; textSize = 18f
            typeface = RupiUi.fontExtraBold(context); setTextColor(ink)
            backgroundTintList = null; stateListAnimator = null
            background = OfflineLook.pressable(context, RupiUi.Kind.MINT.face, RupiUi.Kind.MINT.border, RupiUi.Kind.MINT.base, 14, 4)
            minWidth = 0; setPadding(dp(14), 0, dp(16), dp(4))
            setOnClickListener { finish() }
        }
        column.addView(LinearLayout(this).apply { addView(back, -2, dp(52)) }, -1, -2)
        line("¡Buen intento!", 29f, true)
        art(R.drawable.inca_divider, 36, "Sol inca")
        // Aquí solo llega el resultado sin la meta (INTRO, QUIZ y VIDEO se dibujan arriba).
        line("$score de ${totalQuestions()} aciertos", 24f, true)
        if (IncaSkin.has(this, "won")) {
            // Volver a jugar no quita lo ganado: el evento sigue completado y la skin es tuya.
            line("Esta vez no llegaste a ${IncaEventStatus.GOAL}, pero el evento ya lo completaste: Rupi Inca sigue siendo tuyo " +
                "(mejor intento: ${IncaSkin.bestScore(this)} de ${totalQuestions()}).", 20f)
        } else {
            line("Necesitas ${IncaEventStatus.GOAL} aciertos. Puedes volver a ver el video y probar otra vez.", 20f)
        }
        button("Volver a ver el video", cream) { openVideo() }
        button("Intentar otra vez", orange) { startQuiz() }
        button("Volver a misiones", cream) { finish() }
        syncMusic()
    }


    private fun openVideo() {
        if (!playable()) return
        page = Page.VIDEO
        externalVideoOpened = false
        draw()
    }

    /** El servidor guarda que se vio el video (así el paso 2 también se abre en la web) y empieza el cuestionario. */
    private fun finishVideo() {
        if (page != Page.VIDEO || busy) return
        busy = true
        scope.launch {
            try {
                val summary = remote.markVideoWatched(IncaSkin.EVENT_CODE)
                IncaSkin.applyServer(this@IncaEventActivity, summary)
                watched = true
                busy = false
                startQuiz()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                busy = false
                toast("No pudimos guardar que viste el video. ${NetworkErrors.friendlyMessage(e)}")
            }
        }
    }

    private fun disposeVideo() {
        video?.let { view ->
            (view.parent as? android.view.ViewGroup)?.removeView(view)
            view.stopLoading()
            view.destroy()
        }
        video = null
    }

    private fun openExternalVideo() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=XqSdoecnqQw")))
            externalVideoOpened = true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Reproduce el video en el marco amarillo.", Toast.LENGTH_LONG).show()
        }
    }

    private fun showYoutubePlayer(container: FrameLayout) {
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
        container.addView(view, -1, -1)
        val html = """
            <meta name="viewport" content="width=device-width,initial-scale=1">
            <style>*{margin:0}html,body,#player{width:100%;height:100%;background:#182820}</style>
            <div id="player"></div>
            <script>
            function onYouTubeIframeAPIReady(){
              new YT.Player('player',{videoId:'XqSdoecnqQw',
                playerVars:{playsinline:1,hl:'es',origin:'https://pe.rupi.mobile'},
                events:{onStateChange:function(e){
                  if(e.data===YT.PlayerState.ENDED)location.replace('https://pe.rupi.mobile/ended');
                }}});
            }
            </script>
            <script src="https://www.youtube.com/iframe_api"></script>
        """.trimIndent()
        view.loadDataWithBaseURL("https://pe.rupi.mobile/", html, "text/html", "UTF-8", null)
    }
    private fun startQuiz() {
        if (!playable()) return
        if (detail == null) {
            loadEvent { startQuiz() }
            return
        }
        answers.clear(); correctIndex = -1; recap = ""
        page = Page.QUIZ; index = 0; score = 0; choice = -1; graded = false; draw()
    }
    private val timer = android.os.Handler(android.os.Looper.getMainLooper())
    private val advance = Runnable { if (foreground && page == Page.QUIZ && graded) nextQuestion() }

    private fun nextQuestion() {
        if (page != Page.QUIZ || !graded || busy) return
        timer.removeCallbacks(advance)
        if (index == totalQuestions() - 1) {
            // El servidor califica el intento completo y guarda solo lo que mejora el avance.
            busy = true
            scope.launch {
                try {
                    val result = remote.submit(IncaSkin.EVENT_CODE, answers)
                    IncaSkin.applyServer(this@IncaEventActivity, result.summary)
                    score = result.score
                    revealPrize = result.reachedGoal
                    page = Page.RESULT
                    busy = false
                    draw()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    busy = false
                    toast("No pudimos guardar tu intento. ${NetworkErrors.friendlyMessage(e)}")
                }
            }
            return
        }
        index++
        choice = -1
        graded = false
        correctIndex = -1
        recap = ""
        draw()
    }

    private fun scheduleAdvance() {
        timer.removeCallbacks(advance)
        if (foreground && page == Page.QUIZ && graded && choice == correctIndex) {
            timer.postDelayed(advance, 1300L)
        }
    }

    /**
     * Ilustración de cada opción: el servidor nombra la imagen (`inca_answer_<pregunta>_<opción>`) y la app la
     * tiene empaquetada en la misma posición del evento; si no la conoce, la opción va sin imagen.
     */
    private fun illustration(questionOrder: Int, optionIndex: Int): Int =
        questions.getOrNull(questionOrder - 1)?.options?.getOrNull(optionIndex)?.illustration ?: 0

    private fun quiz(celebrate: Boolean = false) {
        val server = detail?.questions?.getOrNull(index) ?: run { page = Page.INTRO; draw(); return }
        val options = server.options.mapIndexed { j, o -> QuizOption(o.text, illustration(server.order, j)) }
        showIncaQuestion(index + 1, totalQuestions(), server.prompt, options, if (graded) correctIndex else -1, recap,
            choice, graded, muted, celebrate,
            onMute = { muted = !muted; syncMusic(); muted },
            onSelect = { choice = it },
            onCheck = {
                if (graded) {
                    if (choice != correctIndex) nextQuestion()
                } else if (choice in options.indices && !busy) {
                    val picked = server.options[choice]
                    busy = true
                    scope.launch {
                        try {
                            val checked = remote.check(IncaSkin.EVENT_CODE, server.id, picked.id)
                            answers[server.id] = picked.id
                            correctIndex = server.options.indexOfFirst { it.id == checked.correctOptionId }
                            recap = checked.explanation
                            graded = true
                            if (checked.correct) score++
                            busy = false
                            quiz(celebrate = checked.correct)
                            scheduleAdvance()
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            busy = false
                            toast("No pudimos revisar tu respuesta. ${NetworkErrors.friendlyMessage(e)}")
                        }
                    }
                }
            })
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
    private fun releaseFanfare() {
        fanfare?.release()
        fanfare = null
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
        scheduleAdvance()
        video?.onResume()
        // El reproductor externo solo informa del regreso a Rupi, no del minuto visto: se cuenta como visto
        // (igual que al terminarlo aquí) para que el paso 2 no vuelva a quedar bloqueado la próxima vez.
        if (externalVideoOpened && page == Page.VIDEO) {
            externalVideoOpened = false
            finishVideo()
        }
        syncMusic()
    }
    override fun onPause() {
        foreground = false
        releaseFanfare()
        timer.removeCallbacks(advance)
        syncMusic()
        video?.onPause()
        super.onPause()
    }
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // El video sigue donde iba (la WebView no se recrea); las demás páginas se reacomodan al nuevo tamaño.
        if (page != Page.VIDEO) draw()
    }
    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("page", page.name); out.putInt("index", index); out.putInt("score", score)
        out.putInt("choice", choice); out.putBoolean("graded", graded); out.putBoolean("watched", watched)
        out.putBoolean("muted", muted); out.putBoolean("externalVideoOpened", externalVideoOpened)
        out.putInt("correctIndex", correctIndex); out.putString("recap", recap)
        out.putStringArray("answerQuestions", answers.keys.toTypedArray())
        out.putStringArray("answerOptions", answers.values.toTypedArray())
    }
    override fun onDestroy() { scope.cancel(); disposeVideo(); releaseMusic(); super.onDestroy() }
}
