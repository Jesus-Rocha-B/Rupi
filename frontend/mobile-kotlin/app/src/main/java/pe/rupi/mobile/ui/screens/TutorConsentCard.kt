package pe.rupi.mobile.ui.screens

import android.graphics.Color
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.TutorConsent
import pe.rupi.mobile.ui.components.ScreenScaffold

/**
 * Estado compartido del permiso del apoderado: lo leen el chat del Tutor y la tarjeta de Mi Perfil,
 * así al otorgarlo en el perfil el chat se desbloquea sin volver a entrar. Vive solo en memoria y se
 * limpia al cerrar sesión (una tableta escolar puede compartirse).
 */
internal object TutorConsentStore {
 var current: TutorConsent? = null
  private set
 /** Un oyente por pantalla ("tutor", "perfil"): al redibujarse reemplaza al anterior en vez de acumularse. */
 private val listeners = linkedMapOf<String, (TutorConsent?) -> Unit>()

 /** Igual que la web: solo se bloquea cuando el servidor confirmó que falta el permiso. */
 val blocked: Boolean get() = current?.granted == false

 fun update(value: TutorConsent?) {
  current = value
  listeners.values.toList().forEach { it(value) }
 }

 fun listen(key: String, listener: (TutorConsent?) -> Unit) {
  listeners[key] = listener
 }

 fun clear() {
  current = null
  listeners.clear()
 }
}

/** Callbacks hacia el ViewModel: leer y guardar el permiso (`/api/v1/student/tutor/consent`). */
class TutorConsentActions(
 val load: (onResult: (TutorConsent) -> Unit, onError: (String) -> Unit) -> Unit,
 val save: (granted: Boolean, tutorName: String, relation: String, onResult: (TutorConsent) -> Unit, onError: (String) -> Unit) -> Unit
)

/**
 * Tarjeta "Permiso de Tutoría IA (Apoderado)" de Mi Perfil, con los mismos campos que la web
 * (TutorConsentCard.tsx): estado actual, nombre del apoderado, parentesco y botón Otorgar / Revocar.
 */
fun renderTutorConsentCard(scaffold: ScreenScaffold, host: LinearLayout, actions: TutorConsentActions) {
 host.removeAllViews()
 val context = host.context
 val dp = { n: Int -> scaffold.dp(n) }
 var busy = false

 val card = LinearLayout(context).apply {
  orientation = LinearLayout.VERTICAL
  background = RupiUi.rounded(RupiUi.CARD_SURFACE, dp(14).toFloat(), dp(1), RupiUi.LINE)
  setPadding(dp(16), dp(16), dp(16), dp(16))
 }
 val title = label(context, "Permiso de Tutoría IA (Apoderado)", 16f, RupiUi.FOREST, title = true)
 if (android.os.Build.VERSION.SDK_INT >= 28) title.isAccessibilityHeading = true
 card.addView(title)
 val stateText = label(context, "Estado actual: Cargando...", 13.5f, RupiUi.MUTED)
 card.addView(stateText, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
 val message = label(context, "", 13.5f, RupiUi.LEAF).apply {
  typeface = RupiUi.fontBold(context)
  visibility = View.GONE
 }
 card.addView(message, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

 val nameInput = EditText(context).apply {
  hint = "Nombre completo del padre o apoderado"
  contentDescription = "Nombre del apoderado"
  inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS or InputType.TYPE_TEXT_VARIATION_PERSON_NAME
  isSingleLine = true
  textSize = 14f
  setTextColor(RupiUi.FOREST)
  setHintTextColor(RupiUi.MUTED)
  typeface = RupiUi.fontBody(context)
  background = RupiUi.rounded(Color.WHITE, dp(8).toFloat(), dp(1), RupiUi.LINE)
  setPadding(dp(12), dp(10), dp(12), dp(10))
  minHeight = dp(48)
 }
 card.addView(nameInput, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

 val relationPicker = Spinner(context).apply {
  contentDescription = "Parentesco del apoderado"
  adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, TutorConsent.RELATIONS)
  background = RupiUi.rounded(Color.WHITE, dp(8).toFloat(), dp(1), RupiUi.LINE)
  minimumHeight = dp(48)
 }
 card.addView(relationPicker, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

 val toggle = Button(context).apply {
  isAllCaps = false
  minHeight = dp(48)
  stateListAnimator = null
  typeface = RupiUi.fontExtraBold(context)
  textSize = 14.5f
  setTextColor(Color.WHITE)
 }
 card.addView(toggle, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

 fun showMessage(text: String, error: Boolean) {
  message.text = text
  message.setTextColor(if (error) RupiUi.DANGER else RupiUi.LEAF)
  message.visibility = if (text.isBlank()) View.GONE else View.VISIBLE
  if (error) message.announceForAccessibility(text)
 }

 fun render(consent: TutorConsent?) {
  stateText.text = when (consent) {
   null -> "Estado actual: Cargando..."
   else -> "Estado actual: ${consent.state}" + (consent.tutorName?.let { " · Registrado por: $it" } ?: "")
  }
  if (consent?.tutorName != null && nameInput.text.isNullOrBlank()) nameInput.setText(consent.tutorName)
  consent?.relation?.let { relation ->
   val index = TutorConsent.RELATIONS.indexOf(relation)
   if (index >= 0) relationPicker.setSelection(index)
  }
  val granted = consent?.granted == true
  toggle.text = if (granted) "Revocar permiso" else "Otorgar permiso"
  toggle.background = RupiUi.rounded(if (granted) Color.rgb(190, 18, 60) else Color.rgb(15, 118, 110), dp(8).toFloat())
  toggle.isEnabled = consent != null && !busy
 }

 toggle.setOnClickListener {
  val consent = TutorConsentStore.current ?: return@setOnClickListener
  if (busy) return@setOnClickListener
  val grant = !consent.granted
  busy = true
  showMessage("", error = false)
  render(consent)
  actions.save(
   grant,
   nameInput.text.toString(),
   relationPicker.selectedItem?.toString() ?: TutorConsent.RELATIONS.first(),
   { updated ->
    busy = false
    TutorConsentStore.update(updated)
    showMessage(
     if (grant) "Permiso de Tutoría IA activado por el apoderado."
     else "Permiso de Tutoría IA revocado. El chat con IA quedó desactivado.",
     error = false
    )
   },
   { error ->
    busy = false
    render(TutorConsentStore.current)
    showMessage(error.ifBlank { "No se pudo actualizar el permiso." }, error = true)
   }
  )
 }

 TutorConsentStore.listen("perfil") { render(it) }
 render(TutorConsentStore.current)
 host.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8); bottomMargin = dp(8) })
 actions.load({ TutorConsentStore.update(it) }, { error ->
  if (TutorConsentStore.current == null) stateText.text = "Estado actual: no se pudo consultar"
  showMessage(error.ifBlank { "No se pudo consultar el permiso del apoderado." }, error = true)
 })
}
