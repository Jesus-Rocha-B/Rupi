package pe.rupi.api.event;

import java.time.Instant;
import java.util.List;

/** Contratos JSON de los eventos de Rupi (web y Android leen lo mismo). */
public final class EventDtos {
    private EventDtos() {}

    /** PROXIMO: aún no empieza; ACTIVO: se puede jugar; TERMINADO: solo se consulta lo logrado. */
    public enum EventState { PROXIMO, ACTIVO, TERMINADO }

    public record EventReward(String codigo, String nombre, boolean ganado, boolean equipado) {}

    /** Avance de la cuenta en el evento: es lo que se sincroniza entre la web y el celular. */
    public record EventProgress(boolean videoVisto, Integer mejorPuntaje, int intentos, boolean completado, Instant completadoEn) {}

    public record EventSummary(
            String codigo,
            String titulo,
            String descripcion,
            int metaAciertos,
            int totalPreguntas,
            Instant iniciaEn,
            Instant terminaEn,
            EventState estado,
            EventProgress progreso,
            EventReward premio
    ) {}

    public record EventOption(String id, String texto, String imagen) {}

    public record EventQuestion(String id, int orden, String enunciado, List<EventOption> opciones) {}

    /** Detalle para jugar: las preguntas llegan sin la respuesta correcta. */
    public record EventDetail(EventSummary evento, String videoYoutubeId, List<EventQuestion> preguntas) {}

    public record CheckAnswerRequest(String preguntaId, String opcionId) {}

    public record CheckAnswerResponse(boolean correcta, String opcionCorrectaId, String explicacion) {}

    public record AttemptAnswer(String preguntaId, String opcionId) {}

    public record AttemptRequest(List<AttemptAnswer> respuestas) {}

    public record AttemptResult(
            int aciertos,
            int total,
            boolean metaAlcanzada,
            boolean nuevoMejor,
            boolean premioRecienGanado,
            EventSummary evento
    ) {}

    /** Lo que un celular guardó antes de que el evento viviera en el servidor (se importa una sola vez). */
    public record LocalProgressRequest(Integer mejorPuntaje, boolean videoVisto, boolean ganado, boolean equipado) {}
}
