package pe.rupi.api.event;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import pe.rupi.api.event.EventDtos.AttemptAnswer;
import pe.rupi.api.event.EventDtos.AttemptRequest;
import pe.rupi.api.event.EventDtos.AttemptResult;
import pe.rupi.api.event.EventDtos.CheckAnswerRequest;
import pe.rupi.api.event.EventDtos.CheckAnswerResponse;
import pe.rupi.api.event.EventDtos.EventDetail;
import pe.rupi.api.event.EventDtos.EventOption;
import pe.rupi.api.event.EventDtos.EventProgress;
import pe.rupi.api.event.EventDtos.EventQuestion;
import pe.rupi.api.event.EventDtos.EventReward;
import pe.rupi.api.event.EventDtos.EventState;
import pe.rupi.api.event.EventDtos.EventSummary;
import pe.rupi.api.event.EventDtos.LocalProgressRequest;

/**
 * Eventos de Rupi (como «El reto de los incas»): el avance de cada cuenta vive aquí, no en el celular ni
 * en el navegador, para que la web y Android muestren lo mismo. El servidor califica las respuestas y,
 * al llegar a la meta, entrega el accesorio del premio en el vestuario normal (gamificacion_inventario_usuario).
 */
@Service
public class EventService {

    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;

    @Autowired
    public EventService(NamedParameterJdbcTemplate jdbc) {
        this(jdbc, Clock.systemUTC());
    }

    EventService(NamedParameterJdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** Fila del evento con el avance de la cuenta y el estado del premio. */
    record EventRow(
            String id,
            String codigo,
            String titulo,
            String descripcion,
            String videoYoutubeId,
            int metaAciertos,
            int totalPreguntas,
            Instant iniciaEn,
            Instant terminaEn,
            String premioId,
            String premioCodigo,
            String premioNombre,
            boolean premioGanado,
            boolean premioEquipado,
            boolean participa,
            boolean videoVisto,
            Integer mejorPuntaje,
            int intentos,
            Instant completadoEn
    ) {}

    private static final String EVENT_SELECT = """
            SELECT e.id, e.codigo, e.titulo, e.descripcion, e.video_youtube_id, e.meta_aciertos,
                   e.inicia_en, e.termina_en,
                   (SELECT COUNT(*) FROM gamificacion_evento_pregunta q WHERE q.evento_id = e.id) AS total_preguntas,
                   a.id AS premio_id, a.codigo AS premio_codigo, a.nombre AS premio_nombre,
                   inv.usuario_id AS premio_dueno, COALESCE(inv.equipado, 0) AS premio_equipado,
                   p.usuario_id AS participante, p.video_visto_en, p.mejor_puntaje, COALESCE(p.intentos, 0) AS intentos,
                   p.completado_en
            FROM gamificacion_evento e
            LEFT JOIN gamificacion_accesorio a ON a.id = e.accesorio_premio_id
            LEFT JOIN gamificacion_inventario_usuario inv ON inv.accesorio_id = a.id AND inv.usuario_id = :studentId
            LEFT JOIN gamificacion_evento_participacion p ON p.evento_id = e.id AND p.usuario_id = :studentId
            WHERE e.activo = TRUE
            """;

    public List<EventSummary> listEvents(UUID studentId) {
        List<EventRow> rows = jdbc.query(EVENT_SELECT + " ORDER BY e.inicia_en DESC, e.codigo",
                new MapSqlParameterSource("studentId", studentId.toString()), (rs, n) -> mapRow(rs));
        Instant now = clock.instant();
        return rows.stream().map(row -> summary(row, now)).toList();
    }

    public EventDetail getEvent(UUID studentId, String codigo) {
        EventRow row = requireEvent(studentId, codigo);
        Map<String, List<EventOption>> options = new LinkedHashMap<>();
        List<Map<String, Object>> optionRows = jdbc.queryForList("""
                SELECT o.id, o.pregunta_id, o.texto, o.imagen
                FROM gamificacion_evento_opcion o
                JOIN gamificacion_evento_pregunta q ON q.id = o.pregunta_id
                WHERE q.evento_id = :eventId
                ORDER BY q.orden, o.orden
                """, new MapSqlParameterSource("eventId", row.id()));
        for (Map<String, Object> o : optionRows) {
            options.computeIfAbsent((String) o.get("pregunta_id"), k -> new ArrayList<>())
                    .add(new EventOption((String) o.get("id"), (String) o.get("texto"), (String) o.get("imagen")));
        }
        List<EventQuestion> questions = jdbc.query("""
                SELECT id, orden, enunciado FROM gamificacion_evento_pregunta
                WHERE evento_id = :eventId ORDER BY orden
                """, new MapSqlParameterSource("eventId", row.id()), (rs, n) -> new EventQuestion(
                rs.getString("id"), rs.getInt("orden"), rs.getString("enunciado"),
                options.getOrDefault(rs.getString("id"), List.of())));
        return new EventDetail(summary(row, clock.instant()), row.videoYoutubeId(), questions);
    }

    @Transactional
    public EventSummary markVideoWatched(UUID studentId, String codigo) {
        EventRow row = requireEvent(studentId, codigo);
        requireActive(row);
        jdbc.update("""
                INSERT INTO gamificacion_evento_participacion (usuario_id, evento_id, video_visto_en)
                VALUES (:studentId, :eventId, UTC_TIMESTAMP(6))
                ON DUPLICATE KEY UPDATE video_visto_en = COALESCE(video_visto_en, UTC_TIMESTAMP(6))
                """, ids(studentId, row));
        return summary(requireEvent(studentId, codigo), clock.instant());
    }

    /** Revisa una sola respuesta para dar la retroalimentación al momento (no guarda nada). */
    public CheckAnswerResponse checkAnswer(UUID studentId, String codigo, CheckAnswerRequest request) {
        EventRow row = requireEvent(studentId, codigo);
        requireActive(row);
        if (request == null || request.preguntaId() == null || request.opcionId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Elige una respuesta.");
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT o.id, o.es_correcta, q.explicacion
                FROM gamificacion_evento_pregunta q
                JOIN gamificacion_evento_opcion o ON o.pregunta_id = q.id
                WHERE q.evento_id = :eventId AND q.id = :questionId
                """, new MapSqlParameterSource("eventId", row.id()).addValue("questionId", request.preguntaId()));
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Esa pregunta no es de este evento.");
        }
        String correctId = null;
        boolean chosenExists = false;
        for (Map<String, Object> o : rows) {
            if (isTrue(o.get("es_correcta"))) correctId = (String) o.get("id");
            if (request.opcionId().equals(o.get("id"))) chosenExists = true;
        }
        if (!chosenExists) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Esa respuesta no es de la pregunta.");
        }
        return new CheckAnswerResponse(request.opcionId().equals(correctId), correctId,
                (String) rows.getFirst().get("explicacion"));
    }

    /** Califica el intento completo en el servidor y guarda solo lo que mejora el avance. */
    @Transactional
    public AttemptResult submitAttempt(UUID studentId, String codigo, AttemptRequest request) {
        EventRow row = requireEvent(studentId, codigo);
        requireActive(row);
        if (!row.videoVisto()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Primero mira el video del evento.");
        }
        Map<String, String> correctByQuestion = new HashMap<>();
        Map<String, Set<String>> optionsByQuestion = new HashMap<>();
        for (Map<String, Object> o : jdbc.queryForList("""
                SELECT q.id AS pregunta_id, o.id AS opcion_id, o.es_correcta
                FROM gamificacion_evento_pregunta q
                JOIN gamificacion_evento_opcion o ON o.pregunta_id = q.id
                WHERE q.evento_id = :eventId
                """, new MapSqlParameterSource("eventId", row.id()))) {
            String questionId = (String) o.get("pregunta_id");
            optionsByQuestion.computeIfAbsent(questionId, k -> new HashSet<>()).add((String) o.get("opcion_id"));
            if (isTrue(o.get("es_correcta"))) correctByQuestion.put(questionId, (String) o.get("opcion_id"));
        }
        int score = grade(request, optionsByQuestion, correctByQuestion);
        int total = optionsByQuestion.size();
        boolean reachedGoal = score >= row.metaAciertos();
        boolean newBest = row.mejorPuntaje() == null || score > row.mejorPuntaje();

        jdbc.update("""
                INSERT INTO gamificacion_evento_participacion
                    (usuario_id, evento_id, mejor_puntaje, intentos, completado_en)
                VALUES (:studentId, :eventId, :score, 1, IF(:won, UTC_TIMESTAMP(6), NULL))
                ON DUPLICATE KEY UPDATE
                    mejor_puntaje = GREATEST(COALESCE(mejor_puntaje, 0), :score),
                    intentos = intentos + 1,
                    completado_en = COALESCE(completado_en, IF(:won, UTC_TIMESTAMP(6), NULL))
                """, ids(studentId, row).addValue("score", score).addValue("won", reachedGoal));

        boolean prizeJustWon = false;
        if (reachedGoal && row.premioId() != null && !row.premioGanado()) {
            prizeJustWon = grantPrize(studentId, row.premioId());
        }
        return new AttemptResult(score, total, reachedGoal, newBest, prizeJustWon,
                summary(requireEvent(studentId, codigo), clock.instant()));
    }

    /**
     * Pasa al servidor lo que un celular guardó antes de que existiera esta tabla. Solo se acepta si la cuenta
     * todavía no tiene avance en el evento, así un celular viejo nunca pisa lo que ya está en el servidor.
     */
    @Transactional
    public EventSummary importLocalProgress(UUID studentId, String codigo, LocalProgressRequest request) {
        EventRow row = requireEvent(studentId, codigo);
        if (request == null || row.participa() || row.premioGanado()) {
            return summary(row, clock.instant());
        }
        Integer best = request.mejorPuntaje();
        if (best != null) best = Math.max(0, Math.min(best, row.totalPreguntas()));
        boolean won = request.ganado() && (best == null || best >= row.metaAciertos());
        if (won && best == null) best = row.metaAciertos();
        if (best == null && !request.videoVisto() && !won) {
            return summary(row, clock.instant());
        }
        jdbc.update("""
                INSERT IGNORE INTO gamificacion_evento_participacion
                    (usuario_id, evento_id, video_visto_en, mejor_puntaje, intentos, completado_en)
                VALUES (:studentId, :eventId, IF(:watched, UTC_TIMESTAMP(6), NULL), :best, :attempts,
                        IF(:won, UTC_TIMESTAMP(6), NULL))
                """, ids(studentId, row)
                .addValue("watched", request.videoVisto() || best != null)
                .addValue("best", best)
                .addValue("attempts", best == null ? 0 : 1)
                .addValue("won", won));
        if (won && row.premioId() != null) {
            grantPrize(studentId, row.premioId());
            if (request.equipado()) equipPrize(studentId, row.premioId());
        }
        return summary(requireEvent(studentId, codigo), clock.instant());
    }

    static int grade(AttemptRequest request, Map<String, Set<String>> optionsByQuestion, Map<String, String> correctByQuestion) {
        List<AttemptAnswer> answers = request == null || request.respuestas() == null ? List.of() : request.respuestas();
        Map<String, String> chosen = new HashMap<>();
        for (AttemptAnswer answer : answers) {
            if (answer == null || answer.preguntaId() == null || answer.opcionId() == null) continue;
            Set<String> valid = optionsByQuestion.get(answer.preguntaId());
            if (valid == null || !valid.contains(answer.opcionId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hay una respuesta que no es de este evento.");
            }
            if (chosen.putIfAbsent(answer.preguntaId(), answer.opcionId()) != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cada pregunta se responde una sola vez.");
            }
        }
        if (chosen.size() != optionsByQuestion.size()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Responde todas las preguntas del evento (" + chosen.size() + " de " + optionsByQuestion.size() + ").");
        }
        int score = 0;
        for (Map.Entry<String, String> entry : chosen.entrySet()) {
            if (entry.getValue().equals(correctByQuestion.get(entry.getKey()))) score++;
        }
        return score;
    }

    static EventState stateAt(Instant now, Instant startsAt, Instant endsAt) {
        if (now.isBefore(startsAt)) return EventState.PROXIMO;
        if (endsAt != null && now.isAfter(endsAt)) return EventState.TERMINADO;
        return EventState.ACTIVO;
    }

    private boolean grantPrize(UUID studentId, String accessoryId) {
        return jdbc.update("""
                INSERT IGNORE INTO gamificacion_inventario_usuario (usuario_id, accesorio_id, equipado)
                VALUES (:studentId, :accId, 0)
                """, new MapSqlParameterSource("studentId", studentId.toString()).addValue("accId", accessoryId)) > 0;
    }

    /** Equipa el premio quitando otro accesorio del mismo tipo, como el vestuario. */
    private void equipPrize(UUID studentId, String accessoryId) {
        var params = new MapSqlParameterSource("studentId", studentId.toString()).addValue("accId", accessoryId);
        jdbc.update("""
                UPDATE gamificacion_inventario_usuario inv
                JOIN gamificacion_accesorio a ON a.id = inv.accesorio_id
                SET inv.equipado = (inv.accesorio_id = :accId)
                WHERE inv.usuario_id = :studentId
                  AND a.tipo = (SELECT tipo FROM (SELECT tipo FROM gamificacion_accesorio WHERE id = :accId) t)
                """, params);
    }

    private EventRow requireEvent(UUID studentId, String codigo) {
        List<EventRow> rows = jdbc.query(EVENT_SELECT + " AND e.codigo = :codigo",
                new MapSqlParameterSource("studentId", studentId.toString()).addValue("codigo", codigo),
                (rs, n) -> mapRow(rs));
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ese evento no existe.");
        }
        return rows.getFirst();
    }

    private void requireActive(EventRow row) {
        EventState state = stateAt(clock.instant(), row.iniciaEn(), row.terminaEn());
        if (state == EventState.PROXIMO) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El evento todavía no empieza.");
        }
        if (state == EventState.TERMINADO) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El evento ya terminó. Lo que ganaste sigue siendo tuyo.");
        }
    }

    private static MapSqlParameterSource ids(UUID studentId, EventRow row) {
        return new MapSqlParameterSource("studentId", studentId.toString()).addValue("eventId", row.id());
    }

    private static EventSummary summary(EventRow row, Instant now) {
        EventReward reward = row.premioCodigo() == null ? null
                : new EventReward(row.premioCodigo(), row.premioNombre(), row.premioGanado(), row.premioGanado() && row.premioEquipado());
        // Quien tiene el premio completó el evento aunque su intento ganador se haya guardado antes.
        boolean completed = row.completadoEn() != null || row.premioGanado();
        EventProgress progress = new EventProgress(row.videoVisto(), row.mejorPuntaje(), row.intentos(), completed, row.completadoEn());
        return new EventSummary(row.codigo(), row.titulo(), row.descripcion(), row.metaAciertos(), row.totalPreguntas(),
                row.iniciaEn(), row.terminaEn(), stateAt(now, row.iniciaEn(), row.terminaEn()), progress, reward);
    }

    private static EventRow mapRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        int best = rs.getInt("mejor_puntaje");
        Integer bestScore = rs.wasNull() ? null : best;
        return new EventRow(
                rs.getString("id"),
                rs.getString("codigo"),
                rs.getString("titulo"),
                rs.getString("descripcion"),
                rs.getString("video_youtube_id"),
                rs.getInt("meta_aciertos"),
                rs.getInt("total_preguntas"),
                instant(rs.getTimestamp("inicia_en")),
                instant(rs.getTimestamp("termina_en")),
                rs.getString("premio_id"),
                rs.getString("premio_codigo"),
                rs.getString("premio_nombre"),
                rs.getString("premio_dueno") != null,
                rs.getInt("premio_equipado") == 1,
                rs.getString("participante") != null,
                rs.getTimestamp("video_visto_en") != null,
                bestScore,
                rs.getInt("intentos"),
                instant(rs.getTimestamp("completado_en"))
        );
    }

    private static Instant instant(Timestamp value) {
        // Las fechas se guardan en UTC (DATETIME(6)) y la conexión usa serverTimezone=UTC: el Timestamp ya es el instante.
        return value == null ? null : value.toInstant();
    }

    private static boolean isTrue(Object value) {
        if (value instanceof Boolean b) return b;
        if (value instanceof Number n) return n.intValue() != 0;
        return false;
    }
}
