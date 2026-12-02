package pe.rupi.mobile.ui.screens

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.TextView
import pe.rupi.mobile.R

/** Estado del evento de los incas en esta cuenta y este teléfono, para la tarjeta y la lista de completados. */
data class IncaEventStatus(val played: Boolean, val completed: Boolean, val bestScore: Int, val equipped: Boolean) {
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
            equipped = IncaSkin.has(context, "equipped")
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
        when {
            status.completed -> {
                tag.text = "✓  Evento completado"
                tag.setTextColor(Color.rgb(27, 83, 41))
                tag.background = GradientDrawable().apply {
                    cornerRadius = card.resources.displayMetrics.density * 10
                    setColor(Color.rgb(222, 243, 215))
                    setStroke((card.resources.displayMetrics.density * 1).toInt().coerceAtLeast(1), Color.rgb(140, 199, 128))
                }
                description.text = "¡Lo lograste! Ganaste a Rupi Inca."
                reward.text = "🎯 ${status.scoreText}   ·   🎁 Rupi Inca ganada"
                cta.text = "✓ VER EL EVENTO"
                cta.background = GradientDrawable().apply {
                    cornerRadius = card.resources.displayMetrics.density * 16
                    setColor(Color.rgb(49, 114, 75))
                }
            }
            status.played -> {
                description.text = "Casi lo logras. ¡Puedes volver a intentarlo!"
                reward.text = "🎯 Mejor intento: ${status.bestScore} de ${IncaEventStatus.QUESTIONS}   ·   Meta: ${IncaEventStatus.GOAL}"
                cta.text = "⭐ INTENTAR OTRA VEZ"
            }
            else -> Unit
        }
        card.contentDescription = when {
            status.completed -> "El reto de los incas. Evento completado. ${status.scoreText}. Rupi Inca ganada. Ver el evento"
            status.played -> "El reto de los incas. Mejor intento ${status.bestScore} de ${IncaEventStatus.QUESTIONS}. Intentar otra vez"
            else -> "El reto de los incas. Evento especial. Consigue 8 aciertos y gana la skin Rupi Inca. Entrar al evento"
        }
    }
}
