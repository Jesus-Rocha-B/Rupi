package pe.rupi.mobile.ui.screens

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.FlashcardDeck
import pe.rupi.mobile.data.model.FlashcardItem
import pe.rupi.mobile.data.model.StudyTopic
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.state.FlashcardsUiState
import pe.rupi.mobile.ui.state.NoticeTone

/**
 * Repaso con tarjetas, igual que en la web: la pregunta se voltea para ver la respuesta y el
 * estudiante marca "Lo recuerdo" o "Necesito practicar". Las tarjetas las prepara el docente y el
 * avance (tarjeta actual, si está volteada, qué recuerda) vive en el servidor, de modo que se puede
 * seguir en la web o en el celular. No hay puntos: este repaso no cambia las notas ni el XP.
 */
fun renderFlashcardsBody(
 scaffold: ScreenScaffold,
 state: FlashcardsUiState,
 lessonState: pe.rupi.mobile.ui.state.LessonUiState,
 onBackToTopic: (StudyTopic) -> Unit,
 onRefresh: (StudyTopic) -> Unit,
 onAction: (StudyTopic, revision: Long, action: String, cardId: String) -> Unit
) {
 val topic = state.topic ?: return
 scaffold.rebuildBody(preserveScroll = false) {
  val context = currentContainer().context

  heroCard {
   chip("🃏  TARJETAS DE REPASO", RupiUi.LEAF_SOFT, RupiUi.SOFT_LINE, RupiUi.FOREST, iconRes = R.drawable.ic_book)
   text(topic.title, 24)
   muted("Toca la tarjeta para descubrir la respuesta.")
  }

  val deck = state.deck
  when {
   deck == null && state.isLoading -> card { muted("Preparando tus tarjetas…") }
   deck == null -> card {
    text("No pudimos cargar tus tarjetas", 20)
    muted("Revisa tu conexión e inténtalo otra vez.")
    button("Recuperar mi repaso", kind = RupiUi.Kind.QUIET) { onRefresh(topic) }
   }
   deck.cards.isEmpty() -> {
    val cards = lessonRecallCards(topic, lessonState)
    if (cards.isEmpty()) emptyDeck() else lessonRecallDeck(cards)
   }
   else -> deckView(topic, deck, state, onRefresh, onAction)
  }
 }
}

internal data class RecallCard(val question: String, val answer: String)

internal fun lessonRecallCards(topic: StudyTopic, state: pe.rupi.mobile.ui.state.LessonUiState): List<RecallCard> {
 if (state.route?.versionRouteId != topic.routeId || state.node?.id != topic.nodeId) return emptyList()
 return state.lesson?.questions.orEmpty().mapNotNull { question ->
  val feedback = state.answers[question.id]
  val answer = question.options.find { it.id == feedback?.correctOptionId }?.text.orEmpty()
  val explanation = feedback?.explanation.orEmpty().ifBlank { question.explanation }
  val back = listOf(answer, explanation).filter { it.isNotBlank() }.distinct().joinToString("\n\n")
  if (back.isBlank()) null else RecallCard(question.statement, back)
 }
}

/** El repaso de preguntas es local; solo el mazo del docente guarda revisiones en el servidor. */
private fun ScreenScaffold.lessonRecallDeck(cards: List<RecallCard>) {
 val host = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
 addView(host)
 var index = 0
 var revealed = false
 fun draw() {
  host.removeAllViews()
  into(host) {
   val card = cards[index]
   metaLine("Tarjeta ${index + 1} de ${cards.size} · Repaso de tu lección")
   // Como LessonReview.tsx: la respuesta en grande y la explicación debajo.
   val answer = card.answer.substringBefore("\n\n")
   val explanation = card.answer.substringAfter("\n\n", "")
   val face = memoryFace(
    revealed,
    if (revealed) answer else card.question,
    if (revealed) explanation else "",
    if (revealed) "Respuesta. ${card.answer}. Toca para volver a la pregunta." else "Pregunta. ${card.question}. Toca para voltear."
   ) { revealed = !revealed; draw() }
   currentContainer().addView(face)
   // Como en la web, en la última tarjeta la flecha derecha vuelve a la primera.
   val last = index == cards.lastIndex
   cardWithArrows(
    face,
    canPrev = index > 0,
    canNext = cards.size > 1,
    nextLabel = if (last) "Volver a empezar" else "Tarjeta siguiente",
    onPrev = { index--; revealed = false; draw() },
    onNext = { index = if (last) 0 else index + 1; revealed = false; draw() }
   )
   // Con una sola pregunta las flechas quedan apagadas; se explica para que no parezca un fallo.
   if (cards.size == 1) muted("Esta parada tiene una sola tarjeta. Las flechas se activan cuando hay más preguntas para repasar.")
  }
 }
 draw()
}

/**
 * Mazo como en la web: la tarjeta con dos tarjetas inclinadas asomando detrás y una flecha a cada lado
 * para pasar a la anterior o a la siguiente. La tarjeta ya está en el contenedor y aquí se reubica.
 */
private fun ScreenScaffold.cardWithArrows(
 face: View,
 canPrev: Boolean,
 canNext: Boolean,
 onPrev: () -> Unit,
 onNext: () -> Unit,
 nextLabel: String = "Tarjeta siguiente"
) {
 val parent = face.parent as LinearLayout
 val index = parent.indexOfChild(face)
 parent.removeView(face)
 // El mazo mide lo que mide la tarjeta (.memory-deck-stage con padding 10px 18px): antes las capas de
 // atrás tomaban todo el alto disponible y quedaba un gran rectángulo amarillo bajo una tarjeta pequeña.
 val stack = object : android.widget.FrameLayout(context) {
  override fun onMeasure(widthSpec: Int, heightSpec: Int) {
   val lp = face.layoutParams as MarginLayoutParams
   measureChildWithMargins(face, widthSpec, 0, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), 0)
   val height = face.measuredHeight + lp.topMargin + lp.bottomMargin
   super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
  }
 }.apply { clipChildren = false; clipToPadding = false }
 // .memory-deck-back.is-left (celeste, -7°) e .is-right (coral, 6°) de Flashcards.css.
 val backs = listOf(
  Triple(Color.rgb(216, 238, 249), RupiUi.SKY, -7f to -10),
  Triple(Color.rgb(255, 228, 220), RupiUi.ORANGE, 6f to 10)
 )
 for ((fill, border, motion) in backs) {
  stack.addView(View(context).apply {
   rotation = motion.first
   translationX = dp(motion.second).toFloat()
   background = RupiUi.rounded(fill, dp(18).toFloat(), dp(2), border)
   importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
  }, android.widget.FrameLayout.LayoutParams(-1, -1).apply { setMargins(dp(12), dp(24), dp(12), dp(24)) })
 }
 stack.addView(face, android.widget.FrameLayout.LayoutParams(-1, -2).apply { setMargins(dp(12), dp(24), dp(12), dp(24)) })

 val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL; clipChildren = false }
 row.addView(arrowButton(true, "Tarjeta anterior", canPrev, onPrev), LinearLayout.LayoutParams(dp(48), dp(51)))
 row.addView(stack, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(2); rightMargin = dp(2) })
 row.addView(arrowButton(false, nextLabel, canNext, onNext), LinearLayout.LayoutParams(dp(48), dp(51)))
 parent.addView(row, index, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6); bottomMargin = dp(6) })
}

/** Línea «Tarjeta 1 de 2 · Repaso de tu lección» (.recall-meta-line). */
private fun ScreenScaffold.metaLine(value: String) {
 currentContainer().addView(
  label(context, value, 15f, RupiUi.FOREST).apply { typeface = RupiUi.fontExtraBold(context) },
  LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) }
 )
}

/**
 * Cara de la tarjeta como .memory-card / .recall-face de la web: crema con borde y sombra sólida dorada
 * (#b98628) para la pregunta, verde (#31724b) al voltearla. Toda la tarjeta se toca para voltear.
 */
private fun ScreenScaffold.memoryFace(
 revealed: Boolean,
 title: String,
 detail: String,
 description: String,
 onTap: () -> Unit
): LinearLayout = LinearLayout(context).apply {
 orientation = LinearLayout.VERTICAL
 gravity = Gravity.CENTER
 minimumHeight = dp(190)
 val gold = Color.rgb(185, 134, 40)
 background = LeaderboardLook.solidBox(
  context,
  if (revealed) Color.rgb(233, 243, 231) else Color.rgb(255, 245, 216),
  if (revealed) RupiUi.LEAF else gold,
  if (revealed) RupiUi.LEAF else gold,
  18,
  5
 )
 setPadding(dp(16), dp(18), dp(16), dp(23))
 isClickable = true
 isFocusable = true
 contentDescription = description
 setOnClickListener { if (!isBusy) onTap() }
 addView(label(context, if (revealed) "Respuesta · Toca para volver" else "Pregunta · Toca para voltear", 13.5f, RupiUi.FOREST).apply {
  typeface = RupiUi.fontBold(context)
  gravity = Gravity.CENTER
 }, LinearLayout.LayoutParams(-1, -2))
 addView(label(context, title, 19f, RupiUi.FOREST, title = true).apply {
  gravity = Gravity.CENTER
  setLineSpacing(0f, 1.15f)
 }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
 if (detail.isNotBlank()) {
  addView(label(context, detail, 15f, RupiUi.FOREST).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
 }
}

/** Flecha redonda ‹ › (.memory-arrow-btn): crema, borde y sombra sólida verde bosque. */
private fun ScreenScaffold.arrowButton(left: Boolean, label: String, enabled: Boolean, action: () -> Unit) =
 ImageView(context).apply {
  setImageDrawable(context.getDrawable(R.drawable.ic_chevron_right)?.mutate()?.apply { setTint(RupiUi.FOREST) })
  if (left) scaleX = -1f
  val face = LeaderboardLook.solidBox(context, Color.rgb(255, 253, 245), RupiUi.FOREST, RupiUi.FOREST, 24, 3)
  val pressed = LeaderboardLook.solidBox(context, Color.rgb(243, 250, 238), RupiUi.FOREST, RupiUi.FOREST, 24, 1)
  background = android.graphics.drawable.StateListDrawable().apply {
   addState(intArrayOf(android.R.attr.state_pressed), pressed)
   addState(intArrayOf(), face)
  }
  setPadding(dp(13), dp(12), dp(13), dp(15))
  contentDescription = label
  isEnabled = enabled
  isClickable = enabled
  isFocusable = enabled
  alpha = if (enabled) 1f else 0.4f
  setOnClickListener { if (!isBusy) action() }
 }

private fun ScreenScaffold.emptyDeck() {
 val context = currentContainer().context
 val row = LinearLayout(context).apply {
  gravity = Gravity.CENTER_VERTICAL
  background = RupiUi.rounded(RupiUi.LEAF_SOFT, dp(16).toFloat(), dp(2), RupiUi.SOFT_LINE)
  setPadding(dp(14), dp(14), dp(14), dp(14))
 }
 row.addView(ImageView(context).apply {
  setImageResource(R.drawable.ic_rupi_mascot)
  importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
 }, LinearLayout.LayoutParams(dp(52), dp(56)).apply { rightMargin = dp(12) })
 row.addView(
  label(context, "Esta parada todavía no tiene tarjetas ni preguntas con respuesta para repasar.", 15f, RupiUi.FOREST),
  LinearLayout.LayoutParams(0, -2, 1f)
 )
 currentContainer().addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
}

private fun stateChip(item: FlashcardItem): Triple<String, Int, Int> = when (item.state) {
 "PRACTICAR" -> Triple("Necesito practicar", Color.rgb(255, 237, 232), RupiUi.ORANGE_DARK)
 "RECUERDO" -> Triple("Lo recuerdo", Color.rgb(238, 247, 237), Color.rgb(27, 83, 41))
 else -> Triple("Por descubrir", RupiUi.PAPER_DEEP, RupiUi.MUTED)
}

private fun ScreenScaffold.deckView(
 topic: StudyTopic,
 deck: FlashcardDeck,
 state: FlashcardsUiState,
 onRefresh: (StudyTopic) -> Unit,
 onAction: (StudyTopic, revision: Long, action: String, cardId: String) -> Unit
) {
 val context = currentContainer().context
 val index = deck.cards.indexOfFirst { it.id == deck.currentCardId }.coerceAtLeast(0)
 val card = deck.cards[index]
 val revealed = deck.revealed
 fun act(action: String, cardId: String = card.id) = onAction(topic, deck.revision, action, cardId)

 // Posición y estado de esta tarjeta.
 val (stateText, stateBack, stateColor) = stateChip(card)
 val info = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
 info.addView(
  label(context, "Tarjeta ${index + 1} de ${deck.cards.size}", 15f, RupiUi.FOREST).apply {
   typeface = RupiUi.fontExtraBold(context)
  },
  LinearLayout.LayoutParams(0, -2, 1f)
 )
 info.addView(label(context, stateText, 13f, stateColor).apply {
  typeface = RupiUi.fontExtraBold(context)
  background = RupiUi.chip(context, stateBack, stateColor)
  setPadding(dp(12), dp(5), dp(12), dp(5))
 })
 currentContainer().addView(info, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16); bottomMargin = dp(8) })

 // La tarjeta: se toca para voltearla, como en la web.
 val face = memoryFace(
  revealed,
  if (revealed) card.answer else card.question,
  "",
  if (revealed) "Respuesta: ${card.answer}. Toca para volver a la pregunta."
  else "Pregunta: ${card.question}. Toca para ver la respuesta."
 ) { act(if (revealed) "NAVIGATE" else "REVEAL") }
 currentContainer().addView(face, LinearLayout.LayoutParams(-1, -2))
 cardWithArrows(
  face,
  canPrev = index > 0,
  canNext = index < deck.cards.size - 1,
  onPrev = { act("NAVIGATE", deck.cards[index - 1].id) },
  onNext = { act("NAVIGATE", deck.cards[index + 1].id) }
 )
 // Entrada de la tarjeta: se "voltea" al ver la respuesta y se desliza al cambiar de tarjeta.
 face.cameraDistance = 9000f * context.resources.displayMetrics.density
 if (revealed) {
  face.rotationY = 80f
  face.alpha = 0.4f
  face.animate().rotationY(0f).alpha(1f).setDuration(260).start()
 } else {
  face.alpha = 0f
  face.translationX = dp(18).toFloat()
  face.animate().alpha(1f).translationX(0f).setDuration(220).start()
 }

 listen(if (revealed) "la respuesta de la tarjeta" else "la pregunta de la tarjeta") {
  if (revealed) card.answer else card.question
 }

 // La respuesta sale al tocar la tarjeta, como en la web; solo al verla aparecen las marcas.
 if (revealed) {
  // El servidor deja la sesión en la misma tarjeta al marcarla y la reordena (lo que necesita práctica
  // va primero, lo que se recuerda al final). Una vez marcada, el paso natural es la siguiente en ese orden.
  val marked = card.state == "PRACTICAR" || card.state == "RECUERDO"
  val following = deck.cards.firstOrNull { it.id != card.id }
  if (marked && following != null) {
   button("Siguiente tarjeta", kind = RupiUi.Kind.PRIMARY, iconRes = R.drawable.ic_chevron_right) {
    act("NAVIGATE", following.id)
   }
  }
  val title = label(context, if (marked) "¿Cambiaste de idea?" else "¿Cómo te fue?", 15f, RupiUi.FOREST)
   .apply { typeface = RupiUi.fontExtraBold(context) }
  currentContainer().addView(title, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(12) })
  button("Lo recuerdo", kind = RupiUi.Kind.LEAF, iconRes = R.drawable.ic_check) { act("REMEMBER") }
  button("Necesito practicar", kind = RupiUi.Kind.TANGERINE, iconRes = R.drawable.ic_book) { act("PRACTICE") }
 }

 muted("Fuente indicada por tu docente: ${card.source}")
 muted("Primero repasamos lo que necesita práctica, después las tarjetas nuevas y al final lo que recuerdas.")
 if (deck.cards.all { it.state == "RECUERDO" }) {
  feedback("¡Repasaste todos estos conceptos! Puedes volver a revisarlos cuando quieras.", NoticeTone.OK, R.drawable.ic_check)
 }
 button("Volver a repasar", kind = RupiUi.Kind.QUIET) { act("RESTART") }
 if (state.notice?.tone == NoticeTone.ERROR) {
  button("Recuperar mi repaso", kind = RupiUi.Kind.QUIET) { onRefresh(topic) }
 }
}

private fun ScreenScaffold.scaffoldBusy(): Boolean = isBusy
