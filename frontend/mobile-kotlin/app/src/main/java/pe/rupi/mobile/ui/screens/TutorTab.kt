package pe.rupi.mobile.ui.screens

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.LessonDetail
import pe.rupi.mobile.data.model.RouteNode
import pe.rupi.mobile.data.model.LearningRouteSummary
import pe.rupi.mobile.data.model.TutorConsent
import pe.rupi.mobile.data.model.TutorSupport
import pe.rupi.mobile.ui.components.ChatFormat
import pe.rupi.mobile.ui.components.ScreenScaffold

/**
 * Conversaciones del tutor por ruta, solo en memoria: se conservan al moverse por la app y se
 * borran al cerrar sesión (una tableta escolar puede compartirse; no se guardan en el disco).
 */
internal object TutorSession {
 data class Stop(val route: LearningRouteSummary, val node: RouteNode, val material: String) {
  val key = "stop:${route.versionRouteId}:${node.id}"
  val contextTurn = "Repasemos la parada ${node.sequence}, «${node.title}», de la ruta «${route.title}». " +
   "Materia: ${route.areaName}. Grado: ${route.gradeName}. Material de esta lección: $material"
 }
 var stop: Stop? = null
  private set

 fun openStop(route: LearningRouteSummary, node: RouteNode, lesson: LessonDetail?) {
  val material = (listOfNotNull(lesson?.instructions?.take(700)) +
   lesson?.blocks.orEmpty().mapNotNull { it.text?.take(350) }.take(4) +
   lesson?.questions.orEmpty().map { it.statement.take(180) }.take(4))
   .filter(String::isNotBlank).distinct().joinToString(" ")
  stop = Stop(route, node, material).also { selectedKey = it.key }
 }

 fun requestHistory(key: String): List<Pair<String, String>> {
  val stopContext = stop?.takeIf { it.key == key } ?: return history(key).takeLast(10)
  return listOf("user" to stopContext.contextTurn.take(4000)) + history(key).takeLast(9)
 }

 const val GENERAL = "general"
 private const val MAX_MESSAGES = 40

 /** Ruta elegida por el estudiante; null mientras no haya elegido (se usa la más adelantada). */
 var selectedKey: String? = null
 private val chats = mutableMapOf<String, MutableList<Pair<String, String>>>()

 fun history(key: String): List<Pair<String, String>> = chats[key]?.toList() ?: emptyList()

 fun add(key: String, role: String, content: String) {
  val list = chats.getOrPut(key) { mutableListOf() }
  list.add(role to content)
  while (list.size > MAX_MESSAGES) list.removeAt(0)
 }

 fun removeLastUser(key: String) {
  val list = chats[key] ?: return
  if (list.lastOrNull()?.first == "user") list.removeAt(list.lastIndex)
 }

 fun clear() {
  stop = null
  chats.clear()
  selectedKey = null
 }
}

private var refreshTutorRoutesHook: (() -> Unit)? = null
private var refreshTutorGreetingHook: (() -> Unit)? = null

/** El estudiante abrió la pestaña: vuelve a leer sus rutas por si cambiaron. */
internal fun refreshTutorRoutes() { refreshTutorRoutesHook?.invoke() }

/** Llegó el nombre real del estudiante: actualiza el saludo de la conversación. */
internal fun refreshTutorGreeting() { refreshTutorGreetingHook?.invoke() }

/** Ruta con la que se abre el tutor si el estudiante aún no eligió: la más adelantada sin terminar. */
private fun defaultRoute(routes: List<LearningRouteSummary>): LearningRouteSummary? =
 routes.filter { !it.isCompleted }.maxByOrNull { it.completedNodes } ?: routes.firstOrNull()

private fun generateOfflineTutorResponse(question: String): String {
 val q = question.lowercase()
 return when {
  q.contains("fraccion") || q.contains("matematica") || q.contains("sumar") || q.contains("restar") ->
   "Piensa en una fracción como una pizza que compartes en partes iguales: el número de abajo dice en cuántas partes se dividió y el de arriba cuántas tomaste."
  q.contains("fotosintesis") || q.contains("planta") || q.contains("ciencia") ->
   "La fotosíntesis es cuando las plantas usan la luz del sol, agua y aire para hacer su alimento y darnos oxígeno."
  q.contains("inca") || q.contains("historia") || q.contains("castilla") || q.contains("peru") ->
   "Los incas construyeron caminos por los Andes (el Qhapaq Ñan) y terrazas de cultivo llamadas andenes."
  else ->
   "Avanza una parada a la vez y con calma. Lee con atención cada pregunta: equivocarse es parte normal de aprender."
 }
}

/**
 * Pestaña "Tutor IA": chat con Rupi que habla con el servidor (no con la IA directamente) sobre la
 * ruta que el estudiante elige. El servidor arma el contexto y aplica el modo de ayuda del docente.
 */
fun buildTutorTab(
 scaffold: ScreenScaffold,
 routesProvider: () -> List<LearningRouteSummary>,
 onAsk: (routeId: String?, message: String, history: List<Pair<String, String>>, onReply: (String) -> Unit, onError: (String) -> Unit) -> Unit,
 onLoadConsent: ((TutorConsent) -> Unit) -> Unit = {},
 onLoadSupport: (routeId: String, (TutorSupport) -> Unit) -> Unit = { _, _ -> }
) {
 val context = scaffold.currentContainer().context
 val dp = { n: Int -> scaffold.dp(n) }

 var pending = false
 var degraded = false // la IA no respondió la última vez: se muestra "ayuda básica"
 var routes: List<LearningRouteSummary> = emptyList()
 lateinit var statusText: TextView
 lateinit var statusDot: View
 lateinit var chipsRow: LinearLayout
 lateinit var chatHistoryLayout: LinearLayout
 var greetingView: TextView? = null

 fun currentKey(): String {
  val selected = TutorSession.selectedKey
  if (selected != null && selected == TutorSession.stop?.key) return selected
  if (selected == TutorSession.GENERAL) return TutorSession.GENERAL
  if (selected != null && routes.any { it.versionRouteId == selected }) return selected
  return defaultRoute(routes)?.versionRouteId ?: TutorSession.GENERAL
 }

 fun activeStop() = TutorSession.stop?.takeIf { it.key == currentKey() }
 fun currentRoute(): LearningRouteSummary? = activeStop()?.route ?: routes.firstOrNull { it.versionRouteId == currentKey() }

 fun greeting(): String {
  val route = currentRoute()
  val who = StudentIdentity.greetingSuffix()
  activeStop()?.let { return "¡Hola$who! Acabas de completar «${it.node.title}». ¿Te doy una pista o practicamos con otro ejemplo?" }
  return if (route == null) "¡Hola$who! Soy Rupi. ¿Qué practicamos hoy?"
  else "¡Hola$who! Estamos en «${route.title}». ¿Qué duda tienes?"
 }

 fun updateStatus() {
  val route = currentRoute()
  statusText.text = when {
   degraded -> "Rupi descansa · te doy ayuda básica"
   activeStop() != null -> "Parada: ${activeStop()?.node?.title}"
   route != null -> "Hablemos de: ${route.title}"
   else -> "Ayuda general"
  }
  statusDot.background = RupiUi.rounded(
   if (degraded) Color.rgb(245, 158, 11) else Color.rgb(74, 222, 128), dp(4).toFloat(), 0, 0
  )
 }

 val chatBox = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  background = RupiUi.rounded(Color.rgb(255, 246, 227), dp(20).toFloat(), dp(1), RupiUi.LINE)
  setPadding(dp(14), dp(16), dp(14), dp(14))
 }

 // CABECERA: avatar, nombre y estado real.
 val chatHeader = LinearLayout(context).apply {
  orientation = LinearLayout.HORIZONTAL
  gravity = Gravity.CENTER_VERTICAL
  background = RupiUi.rounded(Color.WHITE, dp(16).toFloat())
  setPadding(dp(10), dp(8), dp(10), dp(8))
 }
 chatHeader.addView(
  ImageView(context).apply {
   setImageResource(R.drawable.ic_rupi_mascot)
   scaleType = ImageView.ScaleType.FIT_CENTER
   background = RupiUi.rounded(Color.rgb(28, 42, 34), dp(22).toFloat(), dp(1), Color.rgb(45, 68, 55))
   setPadding(dp(4), dp(4), dp(4), dp(4))
   importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
  },
  LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(10) }
 )
 val headerTexts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
 headerTexts.addView(label(context, "Tutor Rupi", 17.5f, RupiUi.FOREST, title = true))
 val statusRow = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
 statusDot = View(context)
 statusRow.addView(statusDot, LinearLayout.LayoutParams(dp(7), dp(7)).apply { rightMargin = dp(6) })
 statusText = label(context, "", 12f, RupiUi.LEAF).apply {
  setSingleLine(true)
  ellipsize = android.text.TextUtils.TruncateAt.END
 }
 statusRow.addView(statusText, LinearLayout.LayoutParams(0, -2, 1f))
 headerTexts.addView(statusRow)
 chatHeader.addView(headerTexts, LinearLayout.LayoutParams(0, -2, 1f))
 chatBox.addView(chatHeader)

 // MODO DEL DOCENTE (HU-15): pistas guiadas o explicación directa para la ruta elegida.
 val supportByRoute = mutableMapOf<String, TutorSupport>()
 val modeNote = label(context, "", 12.5f, RupiUi.FOREST).apply {
  setPadding(dp(12), dp(8), dp(12), dp(8))
  visibility = View.GONE
  accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
 }
 fun showSupport() {
  val key = currentRoute()?.versionRouteId ?: TutorSession.GENERAL
  val support = if (key == TutorSession.GENERAL) null else supportByRoute[key]
  // La nota verde de pistas guiadas («Rupi te da pistas…») ya no se muestra: es el modo normal del tutor.
  if (support == null || !support.isDirect) {
   modeNote.visibility = View.GONE
   return
  }
  modeNote.text = (if (support.isDirect) "▤  " else "➜  ") + support.note
  modeNote.setTextColor(if (support.isDirect) RupiUi.SKY_DARK else RupiUi.FOREST)
  modeNote.background = RupiUi.rounded(
   if (support.isDirect) Color.rgb(232, 243, 250) else Color.rgb(237, 244, 233), dp(12).toFloat(), dp(1),
   if (support.isDirect) RupiUi.SKY_DARK else RupiUi.SOFT_LINE
  )
  modeNote.visibility = View.VISIBLE
 }
 fun loadSupport() {
  val key = currentRoute()?.versionRouteId ?: TutorSession.GENERAL
  showSupport()
  if (key == TutorSession.GENERAL || !TutorSupport.canAsk(key)) return
  onLoadSupport(key) { support ->
   supportByRoute[key] = support
   if (currentRoute()?.versionRouteId == key) showSupport()
  }
 }

 // SELECTOR DE RUTA: sobre qué ruta habla el tutor.
 val chipsScroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
 chipsRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
 chipsScroll.addView(chipsRow)
 chatBox.addView(chipsScroll, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10); bottomMargin = dp(6) })
 chatBox.addView(modeNote, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })

 chatHistoryLayout = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  setPadding(0, dp(4), 0, dp(4))
 }

 fun appendMessage(text: String, isUser: Boolean): TextView {
  val bubbleRow = LinearLayout(context).apply {
   orientation = LinearLayout.HORIZONTAL
   gravity = if (isUser) Gravity.END else Gravity.START
   setPadding(0, dp(5), 0, dp(5))
  }
  if (!isUser) {
   bubbleRow.addView(
    ImageView(context).apply {
     setImageResource(R.drawable.ic_rupi_mascot)
     scaleType = ImageView.ScaleType.FIT_CENTER
     background = RupiUi.rounded(Color.rgb(28, 42, 34), dp(16).toFloat(), 0, 0)
     setPadding(dp(3), dp(3), dp(3), dp(3))
     importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    },
    LinearLayout.LayoutParams(dp(32), dp(32)).apply { rightMargin = dp(8); topMargin = dp(2) }
   )
  }
  val bubble = LinearLayout(context).apply {
   orientation = LinearLayout.VERTICAL
   background = if (isUser) RupiUi.rounded(Color.rgb(228, 248, 203), dp(16).toFloat(), 0, 0)
   else RupiUi.rounded(Color.rgb(255, 253, 246), dp(16).toFloat(), dp(1), RupiUi.LINE)
   setPadding(dp(14), dp(10), dp(14), dp(10))
  }
  bubble.addView(label(context, text, 14f, RupiUi.FOREST).apply {
   setLineSpacing(0f, 1.25f)
   // Lo que escribe Rupi trae **negrita** y guiones; lo que escribe el niño se muestra tal cual.
   if (!isUser) this.text = ChatFormat.toSpannable(text, RupiUi.fontExtraBold(context))
  })
  bubbleRow.addView(bubble, LinearLayout.LayoutParams(-2, -2).apply {
   if (isUser) leftMargin = dp(36) else rightMargin = dp(28)
  })
  chatHistoryLayout.addView(bubbleRow)
  return bubble.getChildAt(0) as TextView
 }

 var refreshSuggestions: () -> Unit = {}
 fun renderConversation() {
  refreshSuggestions()
  chatHistoryLayout.removeAllViews()
  greetingView = appendMessage(greeting(), isUser = false)
  TutorSession.history(currentKey()).forEach { (role, content) -> appendMessage(content, role == "user") }
 }

 fun renderChips() {
  chipsRow.removeAllViews()
  val selected = currentKey()
  fun chip(key: String, title: String) {
   val on = key == selected
   chipsRow.addView(
    Button(context).apply {
     text = if (title.length > 26) title.take(25) + "…" else title
     contentDescription = if (on) "$title, seleccionado" else "Hablar sobre $title"
     isAllCaps = false
     minHeight = dp(48)
     stateListAnimator = null
     typeface = if (on) RupiUi.fontExtraBold(context) else RupiUi.fontBold(context)
     textSize = 12.5f
     setTextColor(if (on) Color.WHITE else RupiUi.FOREST)
     background = if (on) RupiUi.rounded(RupiUi.FOREST, dp(16).toFloat(), dp(2), RupiUi.FOREST)
     else RupiUi.rounded(Color.WHITE, dp(16).toFloat(), dp(1), RupiUi.LINE)
     setPadding(dp(14), dp(8), dp(14), dp(8))
     setOnClickListener {
      if (TutorSession.selectedKey != key) {
       TutorSession.selectedKey = key
       renderChips()
       renderConversation()
       updateStatus()
       loadSupport()
      }
     }
    },
    LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(8) }
   )
  }
  TutorSession.stop?.let { chip(it.key, it.node.title) }
  routes.forEach { chip(it.versionRouteId, it.title) }
  chip(TutorSession.GENERAL, "Ayuda general")
 }

 fun refreshAll(keepConversation: Boolean) {
  routes = routesProvider()
  renderChips()
  if (!keepConversation) renderConversation()
  updateStatus()
  loadSupport()
 }

 val conversation = FrameLayout(context)
 conversation.addView(ImageView(context).apply {
  setImageResource(R.drawable.tutor_landscape)
  scaleType = ImageView.ScaleType.FIT_XY
  importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
 }, FrameLayout.LayoutParams(-1, dp(155), Gravity.BOTTOM))
 val historyScroll = ScrollView(context).apply { addView(chatHistoryLayout) }
 conversation.addView(historyScroll)
 chatHistoryLayout.addOnLayoutChangeListener { _, _, _, _, bottom, _, _, _, oldBottom ->
  if (bottom > oldBottom) historyScroll.post { historyScroll.smoothScrollTo(0, chatHistoryLayout.height) }
 }
 chatBox.addView(
  conversation,
  LinearLayout.LayoutParams(-1, dp((context.resources.configuration.screenHeightDp - 420).coerceAtLeast(220)))
 )

 lateinit var chatInput: EditText
 lateinit var askQuestion: (String) -> Unit

 askQuestion = ask@{ qText: String ->
  val question = qText.trim()
  if (question.isEmpty() || pending || TutorConsentStore.blocked) return@ask
  val key = currentKey()
  val routeId = currentRoute()?.versionRouteId
  // El historial va sin la pregunta nueva; el servidor la agrega al final.
  val before = TutorSession.requestHistory(key)
  appendMessage(question, isUser = true)
  TutorSession.add(key, "user", question)

  val thinking = label(context, "Rupi está pensando...", 12.5f, RupiUi.FOREST).apply {
   setPadding(dp(40), dp(4), dp(14), dp(4))
  }
  chatHistoryLayout.addView(thinking)
  pending = true

  onAsk(routeId, question, before, { reply ->
   pending = false
   degraded = false
   TutorSession.add(key, "assistant", reply)
   if (currentKey() == key) {
    chatHistoryLayout.removeView(thinking)
    appendMessage(reply, isUser = false)
   }
   updateStatus()
  }, { message ->
   pending = false
   TutorSession.removeLastUser(key)
   // El servidor exige el permiso del apoderado (403): se bloquea el chat como en la web.
   if (message.contains("apoderado", ignoreCase = true)) {
    TutorConsentStore.update(TutorConsentStore.current?.copy(granted = false) ?: TutorConsent(false, "PENDIENTE"))
   }
   // Si la IA no está disponible se avisa con claridad y se da una ayuda básica, sin fingir que es Rupi IA.
   val unavailable = message.startsWith("Rupi no puede responder")
   degraded = unavailable
   if (currentKey() == key) {
    chatHistoryLayout.removeView(thinking)
    appendMessage(
     if (unavailable) "$message\n\nMientras tanto, una ayuda básica: ${generateOfflineTutorResponse(question)}"
     else message,
     isUser = false
    )
   }
   updateStatus()
  })
 }

 // PREGUNTAS RÁPIDAS (van al tutor real, igual que cualquier pregunta).
 val suggestionsContainer = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  setPadding(0, dp(6), 0, dp(10))
 }
 suggestionsContainer.addView(label(context, "Preguntas rápidas:", 12f, RupiUi.FOREST).apply {
  typeface = RupiUi.fontExtraBold(context)
  setPadding(0, 0, 0, dp(6))
 })
 val suggestions = listOf(
  "¿Cómo resuelvo fracciones de primaria?",
  "¿Qué es la fotosíntesis en ciencias?",
  "¿Quiénes fueron los Incas en el Perú?",
  "Dame un consejo para mi meta de hoy"
 )
 val stopPrompts = listOf("Dame una pista sobre esta parada.", "Explícame un ejemplo de esta lección.", "Hazme una pregunta sobre este tema.", "Ayúdame a repasar lo más importante.")
 val stopLabels = listOf("Una pista", "Un ejemplo", "Una pregunta", "Lo importante")
 val quickButtons = mutableListOf<Button>()
 val labels = listOf("½  Fracciones", "☘  Fotosíntesis", "⌂  Los incas", "◎  Mi meta de hoy")
 suggestions.chunked(2).forEachIndexed { rowIndex, prompts ->
  val row = LinearLayout(context)
  suggestionsContainer.addView(row)
  prompts.forEachIndexed { column, prompt ->
   row.addView(
    Button(context).apply {
     text = labels[rowIndex * 2 + column]
     isAllCaps = false
     minHeight = dp(48)
     typeface = RupiUi.fontBody(context)
     textSize = 12.5f
     background = RupiUi.rounded(Color.rgb(242, 249, 223), dp(12).toFloat(), dp(1), RupiUi.LEAF)
     setTextColor(RupiUi.FOREST)
     setPadding(dp(12), dp(6), dp(12), dp(6))
     setOnClickListener { askQuestion(if (activeStop() != null) stopPrompts[rowIndex * 2 + column] else prompt) }
     quickButtons.add(this)
    },
    LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) }
   )
  }
 }
 refreshSuggestions = {
  val choices = if (activeStop() != null) stopLabels else labels
  quickButtons.forEachIndexed { i, button -> button.text = choices[i] }
 }
 chatBox.addView(suggestionsContainer)

 // AVISO DE PERMISO: mismo texto que la web cuando el apoderado aún no activó la Tutoría IA.
 val consentNotice = label(context, TutorConsent.BLOCKED_MESSAGE, 13f, RupiUi.Tone.RETRY.text).apply {
  typeface = RupiUi.fontBold(context)
  background = RupiUi.rounded(RupiUi.Tone.RETRY.back, dp(12).toFloat(), dp(1), RupiUi.Tone.RETRY.border)
  setPadding(dp(12), dp(10), dp(12), dp(10))
  visibility = View.GONE
  accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
 }
 chatBox.addView(consentNotice, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })

 // BARRA DE ESCRITURA
 val inputBar = LinearLayout(context).apply {
  orientation = LinearLayout.HORIZONTAL
  gravity = Gravity.CENTER_VERTICAL
  background = RupiUi.rounded(Color.WHITE, dp(24).toFloat(), dp(1), RupiUi.LINE)
  setPadding(dp(14), dp(4), dp(6), dp(4))
 }
 chatInput = EditText(context).apply {
  hint = "Escribe tu duda escolar aquí..."
  setHintTextColor(RupiUi.MUTED)
  setTextColor(RupiUi.FOREST)
  textSize = 13.5f
  typeface = RupiUi.fontBody(context)
  background = null
  isSingleLine = true
 }
 inputBar.addView(chatInput, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
 val sendButton = ImageView(context)
 inputBar.addView(
  sendButton.apply {
   contentDescription = "Enviar pregunta"
   setImageDrawable(context.getDrawable(R.drawable.ic_send)?.mutate()?.apply { setTint(Color.WHITE) })
   background = RupiUi.rounded(RupiUi.ORANGE, dp(20).toFloat(), 0, 0)
   setPadding(dp(10), dp(10), dp(10), dp(10))
   isClickable = true
   isFocusable = true
   setOnClickListener {
    val message = chatInput.text.toString().trim()
    if (message.isNotBlank()) {
     chatInput.setText("")
     askQuestion(message)
    }
   }
  },
  LinearLayout.LayoutParams(dp(40), dp(40))
 )
 chatBox.addView(inputBar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

 fun applyConsent(consent: TutorConsent?) {
  val blocked = consent?.granted == false
  consentNotice.visibility = if (blocked) View.VISIBLE else View.GONE
  chatInput.isEnabled = !blocked
  chatInput.hint = if (blocked) "Permiso del apoderado requerido en Mi Perfil..." else "Escribe tu duda escolar aquí..."
  sendButton.isEnabled = !blocked
  sendButton.alpha = if (blocked) 0.45f else 1f
  quickButtons.forEach { it.isEnabled = !blocked; it.alpha = if (blocked) 0.45f else 1f }
 }
 TutorConsentStore.listen("tutor") { applyConsent(it) }
 applyConsent(TutorConsentStore.current)
 onLoadConsent { TutorConsentStore.update(it) }

 refreshAll(keepConversation = false)
 refreshTutorRoutesHook = {
  onLoadConsent { TutorConsentStore.update(it) }
  val before = currentKey()
  routes = routesProvider()
  renderChips()
  if (currentKey() != before) renderConversation()
  updateStatus()
  loadSupport()
 }
 refreshTutorGreetingHook = { greetingView?.text = greeting() }
 scaffold.addView(chatBox, LinearLayout.LayoutParams(-1, -2))
}
