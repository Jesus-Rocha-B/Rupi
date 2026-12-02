package pe.rupi.mobile.ui.screens

import android.graphics.Color
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.LearningRouteSummary
import pe.rupi.mobile.data.model.StudentBadge
import pe.rupi.mobile.ui.components.ScreenScaffold

/**
 * "Mis completados": todo lo que el estudiante ya terminó, en un solo lugar. Las rutas y las insignias
 * vienen del servidor (las mismas de la web); el evento de los incas es de este teléfono.
 * `routes` y `badges` son null mientras cargan.
 */
fun renderCompletedBody(
 scaffold: ScreenScaffold,
 event: IncaEventStatus,
 routes: List<LearningRouteSummary>?,
 badges: List<StudentBadge>?,
 onBack: () -> Unit,
 onOpenEvent: () -> Unit,
 onOpenRoute: (LearningRouteSummary) -> Unit,
 onOpenBadges: () -> Unit
) {
 scaffold.rebuildBody(preserveScroll = true) {
  backButton("Volver al perfil") { onBack() }

  val doneRoutes = routes?.filter { it.isCompleted }.orEmpty()
  val earned = badges?.filter { it.earned }.orEmpty()
  val total = (if (event.completed) 1 else 0) + doneRoutes.size + earned.size

  heroCard {
   chip("MIS COMPLETADOS", RupiUi.LEAF_SOFT, RupiUi.SOFT_LINE, RupiUi.FOREST, iconRes = R.drawable.ic_check)
   text(if (routes == null && badges == null) "Buscando tus logros…" else "$total ${if (total == 1) "cosa terminada" else "cosas terminadas"}", 22)
   muted("Eventos, rutas e insignias que ya lograste. ¡Mira todo lo que has avanzado!")
  }

  section("Eventos", "Retos especiales con premio")
  card {
   if (event.completed) {
    chip("✓  Completado", Color.rgb(222, 243, 215), Color.rgb(140, 199, 128), Color.rgb(27, 83, 41))
    text("El reto de los incas", 19)
    muted("${event.scoreText} · Ganaste a Rupi Inca" + if (event.equipped) " (la llevas puesta)." else ".")
    button("Ver el evento", kind = RupiUi.Kind.QUIET) { onOpenEvent() }
   } else {
    chip(if (event.played) "Intento hecho" else "Pendiente", Color.rgb(255, 237, 232), Color.rgb(252, 203, 192), RupiUi.ORANGE_DARK)
    text("El reto de los incas", 19)
    muted(
     if (event.played) "Mejor intento: ${event.bestScore} de ${IncaEventStatus.QUESTIONS}. Con ${IncaEventStatus.GOAL} aciertos ganas a Rupi Inca."
     else "Consigue ${IncaEventStatus.GOAL} aciertos y gana a Rupi Inca."
    )
    button(if (event.played) "Intentar otra vez" else "Entrar al evento", kind = RupiUi.Kind.TANGERINE, iconRes = R.drawable.ic_play) { onOpenEvent() }
   }
  }

  section("Rutas completadas", if (routes == null) null else "${doneRoutes.size} de ${routes.size} rutas")
  when {
   routes == null -> card { muted("Un momento, estamos revisando tus rutas…") }
   doneRoutes.isEmpty() -> card { muted("Todavía no terminaste ninguna ruta. ¡Sigue avanzando, ya falta menos!") }
   else -> doneRoutes.forEach { route ->
    card {
     chip("✓  ${route.areaName.ifBlank { "Ruta" }}", Color.rgb(222, 243, 215), Color.rgb(140, 199, 128), Color.rgb(27, 83, 41))
     text(route.title, 18)
     muted("${route.gradeName} · ${route.totalNodes} paradas completas")
     button("Repasar la ruta", kind = RupiUi.Kind.QUIET) { onOpenRoute(route) }
    }
   }
  }

  section("Insignias ganadas", if (badges == null) null else "${earned.size} de ${badges.size}")
  when {
   badges == null -> card { muted("Un momento, estamos revisando tus insignias…") }
   earned.isEmpty() -> card { muted("Todavía no ganas insignias. Completa tu primera parada para conseguir una.") }
   else -> card {
    earned.forEach { badge ->
     text(badge.name, 17)
     if (!badge.description.isNullOrBlank()) muted(badge.description)
    }
    button("Ver todas mis insignias", kind = RupiUi.Kind.QUIET) { onOpenBadges() }
   }
  }
 }
}
