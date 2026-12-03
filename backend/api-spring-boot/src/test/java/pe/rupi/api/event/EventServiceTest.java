package pe.rupi.api.event;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import pe.rupi.api.event.EventDtos.AttemptAnswer;
import pe.rupi.api.event.EventDtos.AttemptRequest;
import pe.rupi.api.event.EventDtos.EventState;
import pe.rupi.api.event.EventDtos.LocalProgressRequest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EventServiceTest {
    private static final UUID STUDENT = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final Instant START = Instant.parse("2026-12-01T05:00:00Z");
    private static final Instant END = Instant.parse("2027-02-01T04:59:59Z");
    private static final Instant NOW = Instant.parse("2026-12-10T15:00:00Z");

    private NamedParameterJdbcTemplate jdbc;
    private EventService service;

    @BeforeEach
    void setUp() {
        jdbc = Mockito.mock(NamedParameterJdbcTemplate.class);
        service = new EventService(jdbc, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void stateFollowsTheEventDates() {
        assertEquals(EventState.PROXIMO, EventService.stateAt(START.minusSeconds(1), START, END));
        assertEquals(EventState.ACTIVO, EventService.stateAt(START, START, END));
        assertEquals(EventState.ACTIVO, EventService.stateAt(NOW, START, null));
        assertEquals(EventState.TERMINADO, EventService.stateAt(END.plusSeconds(1), START, END));
    }

    @Test
    void gradingCountsOnlyCorrectOptions() {
        var options = Map.of("q1", Set.of("a", "b"), "q2", Set.of("c", "d"));
        var correct = Map.of("q1", "a", "q2", "d");
        var request = new AttemptRequest(List.of(new AttemptAnswer("q1", "a"), new AttemptAnswer("q2", "c")));
        assertEquals(1, EventService.grade(request, options, correct));
    }

    @Test
    void gradingRequiresEveryQuestionOnceWithItsOwnOptions() {
        var options = Map.of("q1", Set.of("a", "b"), "q2", Set.of("c", "d"));
        var correct = Map.of("q1", "a", "q2", "d");
        var missing = assertThrows(ResponseStatusException.class,
                () -> EventService.grade(new AttemptRequest(List.of(new AttemptAnswer("q1", "a"))), options, correct));
        assertEquals(HttpStatus.CONFLICT, missing.getStatusCode());
        var foreign = assertThrows(ResponseStatusException.class, () -> EventService.grade(
                new AttemptRequest(List.of(new AttemptAnswer("q1", "c"), new AttemptAnswer("q2", "d"))), options, correct));
        assertEquals(HttpStatus.BAD_REQUEST, foreign.getStatusCode());
        var twice = assertThrows(ResponseStatusException.class, () -> EventService.grade(
                new AttemptRequest(List.of(new AttemptAnswer("q1", "a"), new AttemptAnswer("q1", "b"))), options, correct));
        assertEquals(HttpStatus.BAD_REQUEST, twice.getStatusCode());
    }

    @Test
    void attemptNeedsTheVideoFirst() {
        stubEvent(row(false, false, null, 0, null, false, START, END));
        var error = assertThrows(ResponseStatusException.class, () -> service.submitAttempt(STUDENT, "reto-de-los-incas",
                new AttemptRequest(List.of())));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(jdbc, never()).update(contains("gamificacion_evento_participacion"), any(MapSqlParameterSource.class));
    }

    @Test
    void endedEventKeepsWhatWasWonButCannotBePlayed() {
        stubEvent(row(true, true, 9, 2, END.minusSeconds(60), true, START, NOW.minusSeconds(1)));
        var error = assertThrows(ResponseStatusException.class, () -> service.markVideoWatched(STUDENT, "reto-de-los-incas"));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        var summary = service.listEvents(STUDENT).getFirst();
        assertEquals(EventState.TERMINADO, summary.estado());
        assertTrue(summary.progreso().completado());
        assertTrue(summary.premio().ganado());
    }

    @Test
    void winningAttemptSavesProgressAndGrantsThePrizeOnce() {
        stubEvent(row(true, true, 5, 1, null, false, START, END));
        when(jdbc.queryForList(contains("o.es_correcta"), any(MapSqlParameterSource.class))).thenReturn(List.of(
                Map.of("pregunta_id", "q1", "opcion_id", "a", "es_correcta", true),
                Map.of("pregunta_id", "q1", "opcion_id", "b", "es_correcta", false)));
        when(jdbc.update(contains("INSERT IGNORE INTO gamificacion_inventario_usuario"), any(MapSqlParameterSource.class))).thenReturn(1);

        var result = service.submitAttempt(STUDENT, "reto-de-los-incas", new AttemptRequest(List.of(new AttemptAnswer("q1", "a"))));

        assertEquals(1, result.aciertos());
        assertTrue(result.metaAlcanzada());
        assertTrue(result.premioRecienGanado());
        verify(jdbc).update(contains("GREATEST(COALESCE(mejor_puntaje, 0), :score)"), any(MapSqlParameterSource.class));
    }

    @Test
    void localProgressIsIgnoredWhenTheServerAlreadyHasProgress() {
        stubEvent(row(true, true, 4, 1, null, false, START, END));
        service.importLocalProgress(STUDENT, "reto-de-los-incas", new LocalProgressRequest(10, true, true, true));
        verify(jdbc, never()).update(anyString(), any(MapSqlParameterSource.class));
    }

    @Test
    void localWinIsImportedOnceAndGrantsThePrize() {
        stubEvent(row(false, false, null, 0, null, false, START, END));
        service.importLocalProgress(STUDENT, "reto-de-los-incas", new LocalProgressRequest(8, true, true, false));
        verify(jdbc).update(contains("INSERT IGNORE INTO gamificacion_evento_participacion"), any(MapSqlParameterSource.class));
        verify(jdbc).update(contains("INSERT IGNORE INTO gamificacion_inventario_usuario"), any(MapSqlParameterSource.class));
    }

    @SuppressWarnings("unchecked")
    private void stubEvent(EventService.EventRow row) {
        when(jdbc.query(contains("FROM gamificacion_evento e"), any(MapSqlParameterSource.class), any(RowMapper.class)))
                .thenReturn(List.of(row));
    }

    /** Meta de 1 acierto sobre 1 pregunta, para que las pruebas sean cortas. */
    private static EventService.EventRow row(boolean participates, boolean watched, Integer best, int attempts,
                                             Instant completedAt, boolean prizeOwned, Instant start, Instant end) {
        return new EventService.EventRow("e1", "reto-de-los-incas", "El reto de los incas", "desc", "XqSdoecnqQw",
                1, 1, start, end, "acc", "RUPI_INCA", "Rupi Inca", prizeOwned, false,
                participates, watched, best, attempts, completedAt);
    }
}
