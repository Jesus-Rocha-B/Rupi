package pe.rupi.mobile.ui.screens

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.text.Editable
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.LessonQuestion
import pe.rupi.mobile.data.model.NodeReview
import pe.rupi.mobile.data.model.ReviewSubjects
import pe.rupi.mobile.data.model.ReviewTopic
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.state.NoticeTone
import pe.rupi.mobile.ui.viewmodel.LoadState

/** Filtros de "Mis temas estudiados" (materia y texto), guardados mientras la pantalla está abierta. */
class ReviewLibraryViews(
 val search: EditText,
 val host: LinearLayout,
 val resume: LinearLayout,
 val onOpen: (ReviewTopic) -> Unit,
 val onRetry: () -> Unit
) {
 var subject: String? = null
 var state: LoadState<List<ReviewTopic>> = LoadState()
}

/** ¡Repasar y jugar!: los temas ya estudiados, con buscador y materias, como ReviewLibrary.tsx. */
fun mountReviewLibrary(
 scaffold: ScreenScaffold,
 state: LoadState<List<ReviewTopic>>,
 onOpen: (ReviewTopic) -> Unit,
 onRetry: () -> Unit
): ReviewLibraryViews {
 scaffold.mountPage("Mi repaso")
 lateinit var search: EditText
 val host = LinearLayout(scaffold.context).apply { orientation = LinearLayout.VERTICAL }
 val resume = LinearLayout(scaffold.context)
 lateinit var views: ReviewLibraryViews
 with(scaffold) {
  addView(label(context, "Mi repaso", 30f, RupiUi.FOREST, title = true))
  addView(label(context, "Practica lo que ya aprendiste.", 16f, RupiUi.FOREST).apply {
   typeface = RupiUi.fontBold(context)
  })
  addView(resume, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
  section("Mis temas estudiados")
  search = input(label = "", hintText = "Buscar tema o ruta", imeAction = EditorInfo.IME_ACTION_SEARCH).apply {
   typeface = RupiUi.fontBold(context)
   setHintTextColor(RupiUi.MUTED)
   contentDescription = "Buscar tema o ruta para repasar"
  }
  addView(host, LinearLayout.LayoutParams(-1, -2))
 }
 views = ReviewLibraryViews(search, host, resume, onOpen, onRetry)
 search.addTextChangedListener(object : TextWatcher {
  override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
  override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
  override fun afterTextChanged(s: Editable?) = renderReviewLibrary(scaffold, views, views.state)
 })
 renderReviewLibrary(scaffold, views, state)
 return views
}

fun renderReviewLibrary(scaffold: ScreenScaffold, views: ReviewLibraryViews, state: LoadState<List<ReviewTopic>>) {
 views.state = state
 val onOpen = views.onOpen
 val onRetry = views.onRetry
 views.host.removeAllViews()
 views.resume.removeAllViews()
 if (state.error == null) state.data?.firstOrNull()?.let { first ->
  scaffold.into(views.resume) { reviewResume(first, onOpen) }
 }
 scaffold.into(views.host) {
  val topics = state.data
  when {
   state.error != null -> card {
    feedback(state.error, NoticeTone.ERROR)
    button("Volver a intentar", kind = RupiUi.Kind.QUIET) { onRetry() }
   }
   topics == null -> card { muted("Buscando los temas que ya estudiaste…") }
   else -> {
    val visible = ReviewSubjects.filter(topics, views.subject, views.search.text.toString())
    chipRow(ReviewSubjects.SUBJECTS.map { (if (it.first == "CYT") "Ciencia" else it.second) to (it.first == views.subject) }) { index ->
     val code = ReviewSubjects.SUBJECTS[index].first
     views.subject = if (views.subject == code) null else code
     renderReviewLibrary(scaffold, views, state)
    }
    if (visible.isEmpty()) {
     card {
      muted(
       if (topics.isNotEmpty()) "No encontramos temas con ese filtro. Prueba con otra palabra o materia."
       else "Al completar una parada de tu grado, su tema aparecerá aquí para que puedas repasarlo."
      )
     }
    }
    visible.groupBy { it.route.versionRouteId }.values.forEach { group ->
     addView(label(context, "⌖  " + group.first().route.title, 16f, RupiUi.FOREST, title = true).apply {
      setPadding(0, dp(8), 0, dp(6))
     })
     val list = LinearLayout(context).apply {
      orientation = LinearLayout.VERTICAL
      background = RupiUi.rounded(Color.WHITE, dp(14).toFloat(), dp(1), RupiUi.SOFT_LINE)
      clipToOutline = true
     }
     group.forEachIndexed { index, topic ->
      if (index > 0) list.addView(View(context).apply { setBackgroundColor(RupiUi.SOFT_LINE) },
       LinearLayout.LayoutParams(-1, dp(1)))
      list.addView(reviewRow(topic, onOpen))
     }
     addView(list)
    }
   }
  }
 }
}

private fun ScreenScaffold.reviewResume(topic: ReviewTopic, open: (ReviewTopic) -> Unit) {
 val row = LinearLayout(context).apply {
  gravity = Gravity.CENTER_VERTICAL
  background = RupiUi.rounded(RupiUi.LEAF_SOFT, dp(16).toFloat())
  setPadding(dp(10), dp(8), dp(10), dp(8))
 }
 row.addView(ImageView(context).apply {
  setImageResource(R.drawable.rupi_explorer)
  importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
 }, LinearLayout.LayoutParams(dp(48), dp(48)))
 val titles = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  addView(label(context, "Sigue repasando", 14f, RupiUi.FOREST).apply { typeface = RupiUi.fontBold(context) })
  addView(label(context, topic.node.title, 17f, RupiUi.FOREST, title = true))
 }
 row.addView(titles, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(6), 0, dp(6), 0) })
 row.addView(label(context, "Continuar", 15f, RupiUi.FOREST, title = true).apply {
  gravity = Gravity.CENTER
  minHeight = dp(48)
  setPadding(dp(10), 0, dp(10), dp(4))
  background = RupiUi.tactile(context, RupiUi.Kind.MINT)
  isFocusable = true
  setOnClickListener { open(topic) }
 })
 addView(row, LinearLayout.LayoutParams(-1, -2))
}

private fun ScreenScaffold.reviewRow(topic: ReviewTopic, open: (ReviewTopic) -> Unit): View {
 val title = ReviewSubjects.normalize(topic.node.title)
 val glyph = when {
  "resta" in title -> "➖"
  "mercado" in title || "compra" in title -> "🧺"
  "tejido" in title || "patron" in title -> "🧶"
  "medid" in title || "medimos" in title || "forma" in title -> "📏"
  "retablo" in title -> "🎨"
  "numero" in title -> "🔢"
  else -> when (ReviewSubjects.subjectOf(topic.route.areaName)) {
   "MATEMATICA" -> "🧮"
   "CYT" -> "🔬"
   else -> "📚"
  }
 }
 return LinearLayout(context).apply {
  gravity = Gravity.CENTER_VERTICAL
  minimumHeight = dp(54)
  setPadding(dp(10), dp(5), dp(12), dp(5))
  val ripple = android.util.TypedValue()
  if (context.theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)) {
   foreground = context.getDrawable(ripple.resourceId)
  }
  addView(label(context, glyph, 22f, RupiUi.FOREST).apply {
   gravity = Gravity.CENTER
   background = RupiUi.rounded(RupiUi.LEAF_SOFT, dp(10).toFloat())
  }, LinearLayout.LayoutParams(dp(40), dp(40)))
  addView(label(context, topic.node.title, 17f, RupiUi.FOREST, title = true),
   LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10) })
  addView(label(context, "›", 25f, RupiUi.LEAF, title = true))
  isFocusable = true
  contentDescription = "Repasar ${topic.node.title}"
  setOnClickListener { open(topic) }
 }
}

/** Avance de la práctica de repaso: pregunta actual, opción elegida y si ya se comprobó. */
class ReviewPracticeProgress {
 var index = 0
 var selected: String? = null
 var checked = false

 fun move(to: Int) {
  index = to
  selected = null
  checked = false
 }
}

/**
 * Práctica de un tema como `LessonRecall` de la web: elegir, comprobar y ver la explicación.
 * Usa las tres preguntas de la vuelta actual ([round]).
 */
fun renderReviewPractice(
 scaffold: ScreenScaffold,
 topic: ReviewTopic,
 state: LoadState<NodeReview>,
 round: Int,
 progress: ReviewPracticeProgress,
 onRetry: () -> Unit,
 onBack: () -> Unit
) {
 val redraw = { renderReviewPractice(scaffold, topic, state, round, progress, onRetry, onBack) }
 scaffold.rebuildBody(preserveScroll = true) {
  heroCard {
   chip(topic.route.areaName.ifBlank { "Repaso" }, RupiUi.LEAF_SOFT, RupiUi.SOFT_LINE, RupiUi.FOREST, iconRes = R.drawable.ic_book)
   text(topic.node.title, 21)
   muted(topic.route.title)
   muted("Otros temas de ${topic.route.areaName.ifBlank { "tu materia" }} para tu grado. Son ejercicios de repaso, no las preguntas de tu lección.")
  }
  val review = state.data
  when {
   state.error != null -> card {
    feedback(state.error, NoticeTone.ERROR)
    button("Volver a intentar", kind = RupiUi.Kind.QUIET) { onRetry() }
   }
   review == null -> card { muted("Preparando tu repaso…") }
   else -> practiceCard(review, round, progress, redraw)
  }
  backButton("Volver a mis temas") { onBack() }
 }
}

private fun ScreenScaffold.practiceCard(review: NodeReview, round: Int, progress: ReviewPracticeProgress, redraw: () -> Unit) {
 val usableIds = review.usable.map { it.id }.toSet()
 val questions: List<LessonQuestion> = review.practiceSet(round).filter { it.id in usableIds }
 if (questions.isEmpty()) {
  card { muted("Esta lección todavía no tiene preguntas de repaso disponibles. Puedes volver a leer sus materiales.") }
  return
 }
 val index = progress.index.coerceIn(0, questions.size - 1)
 val question = questions[index]
 val answer = review.answers[question.id]
 val correctText = question.options.firstOrNull { it.id == answer?.correctOptionId }?.text.orEmpty()
 card {
  chip("Pregunta ${index + 1} de ${questions.size}", RupiUi.PAPER_DEEP, RupiUi.LINE, RupiUi.FOREST)
  text(question.statement, 19)
  muted("Repaso de tu lección · No cambia tus notas ni suma puntos.")
  question.options.forEach { option ->
   val isSelected = progress.selected == option.id
   val kind = when {
    progress.checked && option.id == answer?.correctOptionId -> RupiUi.Kind.LEAF
    progress.checked && isSelected -> RupiUi.Kind.DANGER
    isSelected -> RupiUi.Kind.SUN
    else -> RupiUi.Kind.STICKER
   }
   button(option.text, enabled = !progress.checked, kind = kind) {
    progress.selected = option.id
    redraw()
   }.apply { contentDescription = if (isSelected) "${option.text}, elegida" else option.text }
  }
  if (progress.checked && answer != null) {
   val right = progress.selected == answer.correctOptionId
   val explanation = answer.explanation.ifBlank { question.explanation }
   feedback(
    (if (right) "¡Muy bien! " else "Sigamos aprendiendo. La respuesta es: $correctText. ") + explanation,
    if (right) NoticeTone.OK else NoticeTone.RETRY
   )
  }
  button("Comprobar respuesta", enabled = progress.selected != null && !progress.checked, kind = RupiUi.Kind.PRIMARY) {
   progress.checked = true
   redraw()
  }
  if (index > 0) button("Anterior", kind = RupiUi.Kind.QUIET) { progress.move(index - 1); redraw() }
  if (index < questions.size - 1) button("Siguiente", kind = RupiUi.Kind.QUIET) { progress.move(index + 1); redraw() }
  else button("Volver a repasar", kind = RupiUi.Kind.QUIET) { progress.move(0); redraw() }
 }
}
