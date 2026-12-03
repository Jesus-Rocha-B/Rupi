package pe.rupi.mobile.ui.screens

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.TextView
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi

/**
 * Estado del evento de los incas en esta cuenta, para la tarjeta y la lista de completados. Viene del servidor
 * (la misma cuenta en la web ve lo mismo) a través de la copia local de [IncaSkin].
 */
data class IncaEventStatus(
    val played: Boolean,
    val completed: Boolean,
    val bestScore: Int,
    val equipped: Boolean,
    /** PROXIMO, ACTIVO o TERMINADO. */
    val state: String = "ACTIVO",
    /** Fin del evento en ISO-8601 (UTC), o null si no tiene fecha de cierre. */
    val endsAt: String? = null
) {
    val ended: Boolean get() = state == "TERMINADO"

    /** «Hasta el 31 de enero» o «Terminó el 31 de enero», en hora de Perú (como la web). */
    val datesText: String? get() = endsAt?.let { iso ->
        runCatching {
            val day = java.time.Instant.parse(iso).atZone(java.time.ZoneId.of("America/Lima")).toLocalDate()
            val month = java.time.format.DateTimeFormatter.ofPattern("d 'de' MMMM", java.util.Locale.forLanguageTag("es-PE")).format(day)
            if (ended) "Terminó el $month" else "Hasta el $month"
        }.getOrNull()
    }

    /** Quien ganó antes de que se guardara el puntaje no tiene uno: no se muestra un 0 inventado. */
    val scoreKnown: Boolean get() = bestScore > 0
    val scoreText: String get() = if (scoreKnown) "$bestScore de $QUESTIONS aciertos" else "Meta lograda ($GOAL o más aciertos)"

    companion object {
        const val GOAL = 8
        const val QUESTIONS = 10
        fun of(context: Context) = IncaEventStatus(
            played = IncaSkin.has(context, "played") || IncaSkin.has(context, "won"),
            completed = IncaSkin.has(context, "won"),
            bestScore = IncaSkin.bestScore(context),
            equipped = IncaSkin.has(context, "equipped"),
            state = IncaSkin.state(context),
            endsAt = IncaSkin.endsAt(context)
        )
    }
}

/** Pone la tarjeta del evento (Misiones) según su estado: pendiente, con un intento hecho o completado. */
object IncaEventCard {
    fun bind(context: Context, card: View) {
        val status = IncaEventStatus.of(context)
        val tag = card.findViewById<TextView>(R.id.inca_event_tag)
        val reward = card.findViewById<TextView>(R.id.inca_event_reward)
        val cta = card.findViewById<TextView>(R.id.inca_event_cta)
        val description = card.findViewById<TextView>(R.id.inca_event_description)
        fun dp(n: Int) = RupiUi.dp(context, n)
        // Misma letra y materialidad que el resto de Misiones: íconos en vez de emojis y botón con volumen.
        card.findViewById<TextView>(R.id.inca_event_title).typeface = RupiUi.fontTitle(context)
        description.typeface = RupiUi.fontBold(context)
        tag.typeface = RupiUi.fontExtraBold(context)
        reward.typeface = RupiUi.fontExtraBold(context)
        reward.textSize = 13f
        cta.typeface = RupiUi.fontExtraBold(context)
        cta.textSize = 16f
        cta.setPadding(dp(8), dp(4), dp(8), dp(8))
        val ctaInk: Int
        when {
            status.completed -> {
                tag.text = iconText(context, R.drawable.ic_check, RupiUi.LEAF_DARK, "Evento completado", 14)
                tag.setTextColor(RupiUi.LEAF_DARK)
                tag.background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.rgb(222, 243, 215))
                    setStroke(dp(1).coerceAtLeast(1), Color.rgb(140, 199, 128))
                }
                description.text = "¡Lo lograste! Ganaste a Rupi Inca."
                reward.text = iconText(context, R.drawable.ic_target, RupiUi.FOREST, "${status.scoreText}  ·  Rupi Inca ganada", 16)
                cta.text = "Ver el evento"
                cta.background = OfflineLook.pressable(context, RupiUi.LEAF, RupiUi.LEAF_DARK, RupiUi.LEAF_DARK, 16, 4)
                ctaInk = Color.WHITE
            }
            status.ended -> {
                tag.text = iconText(context, R.drawable.ic_clock, Color.rgb(119, 80, 14), "Evento terminado", 14)
                description.text = "Este evento ya terminó. ¡Pronto llegarán nuevos retos!"
                reward.text = iconText(context, R.drawable.ic_target, RupiUi.FOREST,
                    if (status.played) "Mejor intento: ${status.bestScore} de ${IncaEventStatus.QUESTIONS}" else "Meta: ${IncaEventStatus.GOAL} aciertos", 16)
                cta.text = "Ver el evento"
                cta.background = OfflineLook.pressable(context, RupiUi.LEAF, RupiUi.LEAF_DARK, RupiUi.LEAF_DARK, 16, 4)
                ctaInk = Color.WHITE
            }
            status.played -> {
                tag.text = iconText(context, R.drawable.ic_star, Color.rgb(119, 80, 14), status.datesText ?: "Evento especial", 14)
                description.text = "Casi lo logras. ¡Puedes volver a intentarlo!"
                reward.text = iconText(context, R.drawable.ic_target, RupiUi.FOREST,
                    "Mejor intento: ${status.bestScore} de ${IncaEventStatus.QUESTIONS}  ·  Meta: ${IncaEventStatus.GOAL}", 16)
                cta.text = "Intentar otra vez"
                cta.background = OfflineLook.pressable(context, RupiUi.ORANGE, RupiUi.FOREST, RupiUi.FOREST, 16, 4)
                ctaInk = Color.WHITE
            }
            else -> {
                tag.text = iconText(context, R.drawable.ic_star, Color.rgb(119, 80, 14), status.datesText ?: "Evento especial", 14)
                reward.text = iconText(context, R.drawable.ic_gem, RupiUi.FOREST,
                    "${IncaEventStatus.GOAL} aciertos  ·  Gana a Rupi Inca", 16)
                cta.text = "Entrar al evento"
                cta.background = OfflineLook.pressable(context, RupiUi.ORANGE, RupiUi.FOREST, RupiUi.FOREST, 16, 4)
                ctaInk = Color.WHITE
            }
        }
        cta.setTextColor(ctaInk)
        card.contentDescription = when {
            status.completed -> "El reto de los incas. Evento completado. ${status.scoreText}. Rupi Inca ganada. Ver el evento"
            status.ended -> "El reto de los incas. Evento terminado. Ver el evento"
            status.played -> "El reto de los incas. Mejor intento ${status.bestScore} de ${IncaEventStatus.QUESTIONS}. Intentar otra vez"
            else -> "El reto de los incas. Evento especial. Consigue ${IncaEventStatus.GOAL} aciertos y gana la skin Rupi Inca. Entrar al evento"
        }
    }
}
