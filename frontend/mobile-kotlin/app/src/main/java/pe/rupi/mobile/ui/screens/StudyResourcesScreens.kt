package pe.rupi.mobile.ui.screens

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.text.InputFilter
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.RupiVoice
import pe.rupi.mobile.data.model.FlashcardItem
import pe.rupi.mobile.data.model.QuestionHint
import pe.rupi.mobile.data.model.SavedVisualSummary
import pe.rupi.mobile.data.model.StudyTopic
import pe.rupi.mobile.data.model.VisualSummaryResource
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.state.AiPracticeUiState
import pe.rupi.mobile.ui.state.FlashcardsUiState
import pe.rupi.mobile.ui.state.NoticeTone
import pe.rupi.mobile.ui.state.SavedSummariesUiState
import pe.rupi.mobile.ui.state.VisualSummaryUiState
import kotlin.math.abs

fun renderAiPracticeBody(
 context: Context,
 scaffold: ScreenScaffold,
 state: AiPracticeUiState,
 onBackToLesson: (StudyTopic) -> Unit,
 onRefresh: (StudyTopic) -> Unit,
 onOpenFlashcards: (StudyTopic) -> Unit,
 onStartPractice: (StudyTopic) -> Unit,
 onSubmitAnswer: (StudyTopic, practiceId: String, questionId: String, optionId: String) -> Unit,
 onRequestHint: (practiceId: String, questionId: String) -> Unit,
 onReportQuestion: (StudyTopic, practiceId: String, questionId: String, reason: String) -> Unit
) {
 val topic = state.topic ?: return
 scaffold.rebuildBody(preserveScroll = true) {
  button("Consultar mi práctica", kind = RupiUi.Kind.QUIET) { onRefresh(topic) }
  button("Repasar con tarjetas", kind = RupiUi.Kind.LEAF) { onOpenFlashcards(topic) }

  val status = state.status ?: return@rebuildBody
  val practice = status.practice
  text("Práctica formativa: no cambia tus calificaciones.")
  if (!status.configured) {
   text("La generación con IA todavía no está habilitada. Podrás usar cuestionarios revisados cuando estén disponibles.")
  }
  if (practice != null) {
   when (practice.status) {
    "GENERANDO" -> {
     text("Preparando preguntas. Consulta tu práctica en unos segundos.")
     return@rebuildBody
    }
    "FALLIDO" -> {
     text("No pudimos preparar el cuestionario. Puedes seguir estudiando tu lección.")
    }
    "RETIRADO" -> {
     text("Cuestionario retirado para revisión docente.")
    }
    else -> {
     text(
      if (practice.source == "REUTILIZADO") {
       "Cuestionario existente revisado por docente."
      } else {
       "Cuestionario asistido por IA · Puede contener errores."
      }
     )
     text(
      if (practice.reviewState == "REVISADO_DOCENTE") {
       "Revisión docente realizada."
      } else {
       "Validación automática; no sustituye la revisión docente."
      }
     )
     practice.questions.forEach { q ->
      card {
       text(q.text, 20)
       val group = RadioGroup(context)
       listen("la pregunta") { RupiVoice.question(q.text, q.options.map { it.text }) }
       val ids = mutableMapOf<Int, String>()
       val answered = q.selectedOptionId != null
       q.options.forEachIndexed { j, option ->
        val radio = RadioButton(context).apply {
         id = j + 1
         text = option.text
         minHeight = dp(48)
         minWidth = dp(48)
         setSingleLine(false)
         setHorizontallyScrolling(false)
         setPadding(dp(12), dp(12), dp(12), dp(12))
         isEnabled = !answered
         setTextColor(RupiUi.INK)
        }
        styleOption(radio)
        ids[j + 1] = option.id
        group.addView(radio)
        if (answered && option.id == q.selectedOptionId) group.check(j + 1)
       }
       addView(group)
       if (answered) {
        feedback(
         (if (q.isCorrect) "¡Buen trabajo! " else "Sigamos aprendiendo. ") + q.explanation,
         if (q.isCorrect) NoticeTone.OK else NoticeTone.RETRY
        )
        listen("la explicación") { q.explanation }
        if (!q.isCorrect) {
         button("¿Por qué me equivoqué?", kind = RupiUi.Kind.SKY) {
          onRequestHint(practice.practiceId, q.id)
         }
        }
       } else {
        val submit = button("Comprobar mi respuesta", enabled = false) {
         val selected = ids[group.checkedRadioButtonId] ?: return@button
         onSubmitAnswer(topic, practice.practiceId, q.id, selected)
        }
        group.setOnCheckedChangeListener { _, checked -> submit.isEnabled = ids.containsKey(checked) }
       }
       button("Reportar esta pregunta", kind = RupiUi.Kind.DANGER) {
        showReportDialog(context, title = "Revisar pregunta") { reason ->
         onReportQuestion(topic, practice.practiceId, q.id, reason)
        }
       }
      }
     }
     if (practice.status == "COMPLETADO") {
      feedback(
       "¡Terminaste! ${practice.correctCount} de ${practice.questions.size} aciertos. Revisa las explicaciones.",
       NoticeTone.OK
      )
     }
    }
   }
  }
  if (practice == null || practice.status !in setOf("LISTO", "GENERANDO")) {
   button("Practicar con Rupi", enabled = status.configured || status.reviewedAvailable) {
    onStartPractice(topic)
   }
  }
 }
}

fun showHintDialog(
 context: Context,
 hint: QuestionHint,
 voice: RupiVoice?,
 onTtsUnavailable: () -> Unit
) {
 val level = when (hint.level) {
  "INICIAL" -> "1.° y 2.° grado"
  "INTERMEDIO" -> "3.° y 4.° grado"
  else -> "5.° y 6.° grado"
 }
 val body = StringBuilder(hint.hint).append("\n")
 hint.steps.forEachIndexed { i, step -> body.append("\n").append(i + 1).append(". ").append(step) }
 hint.realLifeExample?.let { body.append("\n\nEjemplo de la vida real:\n").append(it) }
 body.append("\n\n").append(
  if (hint.source == "IA") "Pista asistida por IA · revisada automáticamente."
  else "Basada en la explicación revisada de la pregunta."
 )
 AlertDialog.Builder(context)
  .setTitle("Rupi te explica · $level" + if (hint.reinforced) " · paso a paso" else "")
  .setMessage(body.toString())
  .setPositiveButton("Entendido", null)
  .setNeutralButton("Escuchar") { _, _ ->
   if (voice?.speak(body.toString()) != true) onTtsUnavailable()
  }
  .show()
}

fun renderVisualSummaryBody(
 context: Context,
 scaffold: ScreenScaffold,
 state: VisualSummaryUiState,
 onBackToTopic: (StudyTopic) -> Unit,
 onRefresh: (StudyTopic) -> Unit,
 onGenerate: (StudyTopic) -> Unit,
 onSaveOffline: (StudyTopic, resourceId: String) -> Unit,
 onReport: (StudyTopic, resourceId: String, reason: String) -> Unit
) {
 val topic = state.topic ?: return
 scaffold.rebuildBody(preserveScroll = true) {
  button("Comprobar versión y revisión", kind = RupiUi.Kind.QUIET) { onRefresh(topic) }
  val lookup = state.lookup ?: return@rebuildBody
  val resource = lookup.resource
  if (resource != null) {
   if (lookup.invalidatedPreviousCopy) {
    text("La copia anterior cambió o fue retirada. Comprueba este recurso antes de guardarlo nuevamente.")
   }
   renderVisualSummaryResource(context, scaffold, topic, resource, lookup.offline, onSaveOffline, onReport)
  } else {
   text("No hay un resumen disponible para esta versión del tema.")
  }
  if (!lookup.offline && lookup.configured && (resource == null || resource.state == "FALLIDO")) {
   button("Preparar resumen visual") { onGenerate(topic) }
  }
  if (!lookup.configured && resource == null) {
   text("La IA todavía no está configurada. Puedes continuar tu lección.")
  }
 }
}

fun renderSavedSummariesBody(
 scaffold: ScreenScaffold,
 state: SavedSummariesUiState,
 onBack: () -> Unit,
 onOpenSaved: (SavedVisualSummary) -> Unit,
 guides: List<pe.rupi.mobile.data.local.OfflinePackage> = emptyList(),
 onOpenGuide: (pe.rupi.mobile.data.local.OfflinePackage) -> Unit = {},
 onDeleteGuide: (pe.rupi.mobile.data.local.OfflinePackage) -> Unit = {}
) {
 scaffold.rebuildBody(preserveScroll = false) {
  offlinePanel {
   offlinePanelHeader(
    R.drawable.ic_download,
    "ESTUDIA SIN INTERNET",
    "Mis descargas",
    "Guías de la Mochila y resúmenes guardados en este dispositivo. Pueden estar desactualizados; con conexión, vuelve a descargarlos para tener lo último."
   )
   val items = state.result.items
   if (guides.isNotEmpty()) {
    downloadsGroupTitle("Guías de la Mochila")
    guides.forEach { guide -> offlineGuideCard(guide, onOpenGuide, onDeleteGuide) }
   }
   if (items.isNotEmpty() && guides.isNotEmpty()) downloadsGroupTitle("Resúmenes visuales")
   items.forEach { saved -> savedSummaryCard(saved, onOpenSaved) }
   if (state.result.unreadableCount > 0) {
    val count = state.result.unreadableCount
    addView(OfflineLook.label(
     currentContainer().context,
     if (count == 1) "No pudimos leer una descarga." else "No pudimos leer $count descargas.",
     14f, OfflineLook.ERROR, RupiUi.fontExtraBold(currentContainer().context)
    ).apply { setPadding(dp(4), dp(14), 0, 0) })
   }
   if (items.isEmpty() && guides.isEmpty() && state.result.unreadableCount == 0) {
    rupiTip(
     "Todavía no tienes descargas",
     "En tu ruta, toca «Descargar para estudiar sin internet» y descarga una unidad, o guarda el resumen visual de una lección. Todo aparecerá aquí para estudiarlo sin internet."
    )
   }
  }
 }
}

private fun ScreenScaffold.downloadsGroupTitle(title: String) {
 val context = currentContainer().context
 addView(OfflineLook.label(context, title.uppercase(java.util.Locale.forLanguageTag("es-PE")), 13f, RupiUi.LEAF, RupiUi.fontExtraBold(context)).apply {
  letterSpacing = .06f
  setPadding(dp(4), dp(18), 0, 0)
  if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
 })
}

/** Guía de la Mochila guardada: se abre en el visor de Rupi y se puede borrar para liberar espacio. */
private fun ScreenScaffold.offlineGuideCard(
 guide: pe.rupi.mobile.data.local.OfflinePackage,
 onOpenGuide: (pe.rupi.mobile.data.local.OfflinePackage) -> Unit,
 onDeleteGuide: (pe.rupi.mobile.data.local.OfflinePackage) -> Unit
) {
 val context = currentContainer().context
 val row = LinearLayout(context).apply {
  orientation = LinearLayout.HORIZONTAL
  gravity = Gravity.CENTER_VERTICAL
  background = OfflineLook.pressable(context, Color.WHITE, RupiUi.FOREST, RupiUi.FOREST, 18, 4)
  setPadding(dp(14), dp(14), dp(8), dp(18))
  minimumHeight = dp(72)
  isClickable = true
  isFocusable = true
  contentDescription = "Abrir guía: ${guide.title}"
  setOnClickListener { if (!isBusy) onOpenGuide(guide) }
 }
 row.addView(OfflineLook.iconBox(context, R.drawable.ic_folder_down, RupiUi.LEAF, OfflineLook.ICON_BG, RupiUi.LEAF), LinearLayout.LayoutParams(dp(46), dp(46)))
 val copy = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
 copy.addView(OfflineLook.label(context, guide.title, 16f, RupiUi.FOREST, RupiUi.fontExtraBold(context)))
 if (guide.routeTitle.isNotBlank()) {
  copy.addView(OfflineLook.label(context, guide.routeTitle, 13f, RupiUi.LEAF, RupiUi.fontBold(context)))
 }
 val day = java.text.SimpleDateFormat("d 'de' MMMM", java.util.Locale.forLanguageTag("es-PE")).format(java.util.Date(guide.savedAtMillis))
 copy.addView(OfflineLook.label(
  context,
  "${guide.documents.joinToString(" · ") { it.label }}\nDescargada el $day · ${pe.rupi.mobile.data.local.OfflinePackages.sizeText(guide.sizeBytes)}",
  13f, RupiUi.MUTED, RupiUi.fontBody(context)
 ).apply { setPadding(0, dp(2), 0, 0) })
 row.addView(copy, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12); marginEnd = dp(6) })
 row.addView(android.widget.Button(context).apply {
  text = iconText(context, R.drawable.ic_trash, OfflineLook.ERROR, "", 20)
  contentDescription = "Borrar guía: ${guide.title}"
  stateListAnimator = null
  background = OfflineLook.pressable(context, Color.WHITE, OfflineLook.ERROR, OfflineLook.ERROR, 12, 3)
  setPadding(0, 0, 0, dp(3))
  minWidth = 0
  minimumWidth = 0
  setOnClickListener { if (!isBusy) onDeleteGuide(guide) }
 }, LinearLayout.LayoutParams(dp(48), dp(48)))
 addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
}

/** Resumen guardado como tarjeta táctil blanca (.unit-download-card): ícono, tema, ruta y grado. */
private fun ScreenScaffold.savedSummaryCard(saved: SavedVisualSummary, onOpenSaved: (SavedVisualSummary) -> Unit) {
 val context = currentContainer().context
 val row = LinearLayout(context).apply {
  orientation = LinearLayout.HORIZONTAL
  gravity = Gravity.CENTER_VERTICAL
  background = OfflineLook.pressable(context, Color.WHITE, RupiUi.FOREST, RupiUi.FOREST, 18, 4)
  setPadding(dp(14), dp(14), dp(12), dp(18))
  minimumHeight = dp(72)
  isClickable = true
  isFocusable = true
  contentDescription = "Abrir resumen: ${saved.topic.title}"
  setOnClickListener { if (!isBusy) onOpenSaved(saved) }
 }
 row.addView(OfflineLook.iconBox(context, R.drawable.ic_book, RupiUi.LEAF, OfflineLook.ICON_BG, RupiUi.LEAF), LinearLayout.LayoutParams(dp(46), dp(46)))
 val copy = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
 copy.addView(OfflineLook.label(context, saved.topic.title, 16f, RupiUi.FOREST, RupiUi.fontExtraBold(context)))
 // El grado solo se agrega si el nombre de la ruta no lo trae ya.
 val grade = "${saved.resource.grade}.º de primaria".takeIf { saved.resource.grade > 0 && !saved.topic.routeTitle.contains("${saved.resource.grade}.") }
 copy.addView(OfflineLook.label(
  context,
  listOfNotNull(saved.topic.routeTitle.takeIf { it.isNotBlank() }, grade).joinToString(" · "),
  13f, RupiUi.LEAF, RupiUi.fontBold(context)
 ))
 row.addView(copy, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12); marginEnd = dp(8) })
 row.addView(ImageView(context).apply {
  setImageResource(R.drawable.ic_chevron_right)
  setColorFilter(RupiUi.FOREST)
  importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
 }, LinearLayout.LayoutParams(dp(22), dp(22)))
 addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
}

fun renderSavedSummaryDetailBody(
 context: Context,
 scaffold: ScreenScaffold,
 saved: SavedVisualSummary,
 isAuthenticated: Boolean,
 onBackToSavedList: () -> Unit,
 onVerifyOnline: (StudyTopic) -> Unit
) {
 scaffold.rebuildBody(preserveScroll = false) {
  if (isAuthenticated) {
   button("Comprobar vigencia", kind = RupiUi.Kind.QUIET) { onVerifyOnline(saved.topic) }
  }
  renderVisualSummaryResource(
   context = context,
   scaffold = scaffold,
   topic = saved.topic,
   resource = saved.resource,
   offline = true,
   onSaveOffline = { _, _ -> },
   onReport = { _, _, _ -> }
  )
 }
}

private fun renderVisualSummaryResource(
 context: Context,
 scaffold: ScreenScaffold,
 topic: StudyTopic,
 resource: VisualSummaryResource,
 offline: Boolean,
 onSaveOffline: (StudyTopic, resourceId: String) -> Unit,
 onReport: (StudyTopic, resourceId: String, reason: String) -> Unit
) {
 if (offline) {
  scaffold.feedback("Copia descargada. No pudimos comprobar su vigencia. Puede haber una versión nueva o estar retirada.", NoticeTone.INFO)
 }
 val content = resource.content
 if (content == null) {
  scaffold.card {
   muted(
    when (resource.state) {
     "GENERANDO" -> "Preparando el resumen. Consulta nuevamente en unos segundos."
     "FALLIDO" -> "No pudimos preparar el resumen. Continúa tu lección."
     else -> "Resumen retirado o pendiente de revisión."
    }
   )
  }
  return
 }
 renderVisualSheet(scaffold, topic, resource, content)
 if (!offline) {
  scaffold.button("Guardar para consultar sin conexión", kind = RupiUi.Kind.LEAF) {
   onSaveOffline(topic, resource.id)
  }
  scaffold.button("Reportar contenido incorrecto", kind = RupiUi.Kind.DANGER) {
   showReportDialog(context, title = "Revisar resumen") { reason ->
    onReport(topic, resource.id, reason)
   }
  }
 }
}

/** Hoja del resumen visual como SummaryContent de la web (.visual-sheet de VisualSummary.css). */
private fun renderVisualSheet(
 scaffold: ScreenScaffold,
 topic: StudyTopic,
 resource: VisualSummaryResource,
 content: pe.rupi.mobile.data.model.VisualSummaryContent
) {
 val context = scaffold.currentContainer().context
 fun dp(n: Int) = scaffold.dp(n)
 fun bodyText(value: String) = OfflineLook.label(context, value, 15.5f, RupiUi.INK, RupiUi.fontBody(context)).apply { setLineSpacing(0f, 1.35f) }
 fun subheading(value: String) = OfflineLook.heading(OfflineLook.label(context, value, 18f, RupiUi.FOREST, RupiUi.fontTitle(context))).apply {
  setPadding(0, dp(18), 0, dp(8))
 }
 fun box(fill: Int, border: Int, radiusDp: Int) = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  background = RupiUi.rounded(fill, dp(radiusDp).toFloat(), dp(2), border)
  setPadding(dp(14), dp(14), dp(14), dp(14))
 }
 fun spaced(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }

 val sheet = box(OfflineLook.SHEET, OfflineLook.SHEET_LINE, 20).apply { setPadding(dp(14), dp(14), dp(14), dp(16)) }
 scaffold.addView(sheet, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10); bottomMargin = dp(8) })
 scaffold.into(sheet) {
  val header = box(OfflineLook.SHEET_HEAD, RupiUi.LEAF, 16).apply { setPadding(dp(16), dp(14), dp(16), dp(8)) }
  addView(header, LinearLayout.LayoutParams(-1, -2))
  into(header) {
   addView(OfflineLook.label(context, "Mi mapa de ideas · ${resource.grade}.º de primaria", 13.5f, RupiUi.SKY, RupiUi.fontTitle(context)))
   addView(OfflineLook.heading(OfflineLook.label(context, content.title, 22f, RupiUi.FOREST, RupiUi.fontTitle(context))).apply {
    setPadding(0, dp(4), 0, dp(2))
   })
   if (topic.routeTitle.isNotBlank()) addView(OfflineLook.label(context, topic.routeTitle, 14f, RupiUi.MUTED, RupiUi.fontBody(context)))
   listen("el resumen visual") {
    val parts = mutableListOf(content.title)
    content.concepts.forEach { parts.add("${it.title}: ${it.text}") }
    parts.add("Paso a paso.")
    content.steps.forEachIndexed { i, step -> parts.add("Paso ${i + 1}: $step") }
    parts.add("Ejemplo explicado: ${content.example}")
    parts.add("Para recordar: ${content.remember}")
    parts.joinToString(" ")
   }
  }

  // Estado de revisión con barra azul a la izquierda (.visual-review-state).
  val review = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
  review.addView(View(context).apply { background = RupiUi.rounded(RupiUi.SKY, dp(2).toFloat()) }, LinearLayout.LayoutParams(dp(4), -1))
  review.addView(OfflineLook.label(
   context,
   if (resource.state == "REVISADO_DOCENTE") "Revisado por docente"
   else "Contenido asistido por IA. Puede contener errores; consulta a tu docente si tienes dudas.",
   14f, OfflineLook.REVIEW_TEXT, RupiUi.fontBody(context)
  ).apply { setPadding(dp(12), dp(4), 0, dp(4)) }, LinearLayout.LayoutParams(0, -2, 1f))
  addView(review, spaced(14))

  if (content.concepts.isNotEmpty()) {
   addView(subheading("Ideas principales"))
   content.concepts.forEachIndexed { i, concept ->
    val card = LinearLayout(context).apply {
     orientation = LinearLayout.HORIZONTAL
     background = RupiUi.rounded(Color.WHITE, dp(16).toFloat(), dp(2), OfflineLook.SHEET_LINE)
     setPadding(dp(14), dp(14), dp(14), dp(14))
    }
    card.addView(
     OfflineLook.numberBadge(context, i + 1, RupiUi.SUN, RupiUi.FLASHCARD_GOLD, RupiUi.FOREST, 40),
     LinearLayout.LayoutParams(dp(40), dp(40))
    )
    val copy = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    copy.addView(OfflineLook.heading(OfflineLook.label(context, concept.title, 16.5f, RupiUi.FOREST, RupiUi.fontExtraBold(context))))
    copy.addView(bodyText(concept.text).apply { setPadding(0, dp(4), 0, 0) })
    card.addView(copy, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12) })
    addView(card, spaced(if (i == 0) 0 else 12))
   }
  }

  if (content.steps.isNotEmpty()) {
   addView(subheading("Paso a paso"))
   content.steps.forEachIndexed { i, step ->
    val item = LinearLayout(context).apply {
     orientation = LinearLayout.HORIZONTAL
     background = RupiUi.rounded(OfflineLook.STEP_BG, dp(14).toFloat(), dp(2), OfflineLook.STEP_LINE)
     setPadding(dp(14), dp(14), dp(14), dp(14))
     contentDescription = "Paso ${i + 1}: $step"
    }
    item.addView(
     OfflineLook.numberBadge(context, i + 1, RupiUi.LEAF, RupiUi.LEAF, Color.WHITE, 30),
     LinearLayout.LayoutParams(dp(30), dp(30))
    )
    item.addView(bodyText(step), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10) })
    addView(item, spaced(if (i == 0) 0 else 10))
   }
  }

  val example = box(Color.WHITE, OfflineLook.SHEET_LINE, 16)
  example.addView(OfflineLook.heading(OfflineLook.label(context, "Ejemplo explicado", 17f, RupiUi.FOREST, RupiUi.fontTitle(context))))
  example.addView(bodyText(content.example).apply { setPadding(0, dp(6), 0, 0) })
  addView(example, spaced(20))

  val remember = box(OfflineLook.REMEMBER_BG, RupiUi.FLASHCARD_GOLD, 16)
  remember.addView(OfflineLook.heading(OfflineLook.label(context, "Para recordar", 17f, RupiUi.FOREST, RupiUi.fontTitle(context))))
  remember.addView(bodyText(content.remember).apply { setPadding(0, dp(6), 0, 0) })
  addView(remember, spaced(14))

  addView(OfflineLook.label(context, "Tema: ${topic.title} · Fuente: ${resource.source}", 13f, RupiUi.MUTED, RupiUi.fontBody(context)).apply {
   setPadding(0, dp(14), 0, 0)
  })
 }
}

private fun showReportDialog(
 context: Context,
 title: String,
 onSubmit: (String) -> Unit
) {
 val reason = EditText(context).apply {
  hint = "¿Qué debemos revisar?"
  minHeight = RupiUi.dp(context, 48)
  filters = arrayOf(InputFilter.LengthFilter(500))
 }
 AlertDialog.Builder(context)
  .setTitle(title)
  .setView(reason)
  .setNegativeButton("Cancelar", null)
  .setPositiveButton("Enviar") { _, _ ->
   val text = reason.text.toString()
   if (text.isNotBlank()) onSubmit(text)
  }
  .show()
}
