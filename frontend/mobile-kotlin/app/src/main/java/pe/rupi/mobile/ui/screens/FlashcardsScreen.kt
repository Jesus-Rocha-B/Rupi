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
   section("Tarjeta ${index + 1} de ${cards.size}")
   val face = stickerCard(fill = if (revealed) RupiUi.LEAF_SOFT else Color.rgb(255, 246, 216)) {
    chip(if (revealed) "RESPUESTA" else "PREGUNTA", RupiUi.PAPER_DEEP, RupiUi.SOFT_LINE, RupiUi.FOREST)
    text(if (revealed) card.answer else card.question, 22)
    muted(if (revealed) "Toca para volver a la pregunta" else "Toca para voltear")
   }
   stackBehind(face)
   face.minimumHeight = dp(178)
   face.isFocusable = true
   face.contentDescription = if (revealed) "Respuesta. ${card.answer}. Volver a la pregunta" else "Pregunta. ${card.question}. Voltear"
   face.setOnClickListener { revealed = !revealed; draw() }
   button("Anterior", enabled = index > 0, kind = RupiUi.Kind.CREAM, iconRes = R.drawable.ic_arrow_left) {
    index--
    revealed = false
    draw()
   }
   button(if (index == cards.lastIndex) "Volver a empezar" else "Siguiente tarjeta", kind = RupiUi.Kind.MINT, iconRes = R.drawable.ic_chevron_right) {
    index = (index + 1) % cards.size
    revealed = false
    draw()
   }
  }
 }
 draw()
}

private fun ScreenScaffold.stackBehind(face: View) {
 val parent = face.parent as LinearLayout
 val index = parent.indexOfChild(face)
 parent.removeView(face)
 val stack = android.widget.FrameLayout(context)
 val layers = listOf(RupiUi.SKY to -2f, RupiUi.SUN to 2f)
 for ((color, tilt) in layers) {
  stack.addView(View(context).apply {
   rotation = tilt
   background = RupiUi.rounded(color, dp(16).toFloat())
   importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
  }, android.widget.FrameLayout.LayoutParams(-1, -1).apply { setMargins(dp(10), dp(10), dp(10), dp(10)) })
 }
 stack.addView(face, android.widget.FrameLayout.LayoutParams(-1, -2).apply { setMargins(dp(10), dp(14), dp(10), dp(14)) })
 parent.addView(stack, index, LinearLayout.LayoutParams(-1, -2))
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
 val face = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  gravity = Gravity.CENTER
  minimumHeight = dp(210)
  background = RupiUi.stickerCard(context, if (revealed) RupiUi.LEAF_SOFT else RupiUi.CARD_SURFACE)
  setPadding(dp(20), dp(20), dp(20), dp(26))
  isClickable = true
  isFocusable = true
  contentDescription = if (revealed) "Respuesta: ${card.answer}. Toca para volver a la pregunta."
  else "Pregunta: ${card.question}. Toca para ver la respuesta."
  setOnClickListener { if (!scaffoldBusy()) act(if (revealed) "NAVIGATE" else "REVEAL") }
 }
 face.addView(label(
  context,
  if (revealed) "RESPUESTA" else "PREGUNTA",
  12f,
  if (revealed) RupiUi.LEAF_DARK else RupiUi.SKY_DARK
 ).apply { typeface = RupiUi.fontExtraBold(context); gravity = Gravity.CENTER })
 face.addView(
  label(context, if (revealed) card.answer else card.question, 22f, RupiUi.FOREST, title = true).apply {
   gravity = Gravity.CENTER
  },
  LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
 )
 face.addView(
  label(context, if (revealed) "Toca para ver la pregunta" else "Toca para ver la respuesta", 13f, RupiUi.MUTED),
  LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(14) }
 )
 currentContainer().addView(face, LinearLayout.LayoutParams(-1, -2))
 stackBehind(face)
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

 if (!revealed) {
  button("Ver respuesta", kind = RupiUi.Kind.PRIMARY, iconRes = R.drawable.ic_check) { act("REVEAL") }
 } else {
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
  button("Ver pregunta", kind = RupiUi.Kind.QUIET) { act("NAVIGATE") }
 }

 // Anterior y siguiente (la web usa flechas a los lados de la tarjeta).
 val nav = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
 val prev = button("Anterior", kind = RupiUi.Kind.QUIET, iconRes = R.drawable.ic_arrow_left, enabled = index > 0) {
  act("NAVIGATE", deck.cards[index - 1].id)
 }
 val next = button("Siguiente", kind = RupiUi.Kind.QUIET, iconRes = R.drawable.ic_chevron_right, enabled = index < deck.cards.size - 1) {
  act("NAVIGATE", deck.cards[index + 1].id)
 }
 // Los botones ya se agregaron en columna; se pasan a una fila para que quede como en la web.
 (prev.parent as? LinearLayout)?.removeView(prev)
 (next.parent as? LinearLayout)?.removeView(next)
 nav.addView(prev, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
 nav.addView(next, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(6) })
 currentContainer().addView(nav, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })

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
