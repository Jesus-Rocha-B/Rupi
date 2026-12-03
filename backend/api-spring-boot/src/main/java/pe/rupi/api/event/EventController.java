package pe.rupi.api.event;

import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import pe.rupi.api.event.EventDtos.AttemptRequest;
import pe.rupi.api.event.EventDtos.AttemptResult;
import pe.rupi.api.event.EventDtos.CheckAnswerRequest;
import pe.rupi.api.event.EventDtos.CheckAnswerResponse;
import pe.rupi.api.event.EventDtos.EventDetail;
import pe.rupi.api.event.EventDtos.EventSummary;
import pe.rupi.api.event.EventDtos.LocalProgressRequest;

/** Eventos del estudiante: los mismos datos para la web y para Android. */
@RestController
@RequestMapping("/api/v1/student/events")
public class EventController {
    private final EventService service;

    public EventController(EventService service) {
        this.service = service;
    }

    @GetMapping
    public List<EventSummary> listEvents(Principal principal) {
        return service.listEvents(studentIdFrom(principal));
    }

    @GetMapping("/{codigo}")
    public EventDetail getEvent(@PathVariable String codigo, Principal principal) {
        return service.getEvent(studentIdFrom(principal), codigo);
    }

    @PostMapping("/{codigo}/video-visto")
    public EventSummary markVideoWatched(@PathVariable String codigo, Principal principal) {
        return service.markVideoWatched(studentIdFrom(principal), codigo);
    }

    @PostMapping("/{codigo}/comprobar")
    public CheckAnswerResponse checkAnswer(@PathVariable String codigo, @RequestBody CheckAnswerRequest request, Principal principal) {
        return service.checkAnswer(studentIdFrom(principal), codigo, request);
    }

    @PostMapping("/{codigo}/intentos")
    public AttemptResult submitAttempt(@PathVariable String codigo, @RequestBody AttemptRequest request, Principal principal) {
        return service.submitAttempt(studentIdFrom(principal), codigo, request);
    }

    @PostMapping("/{codigo}/progreso-local")
    public EventSummary importLocalProgress(@PathVariable String codigo, @RequestBody LocalProgressRequest request, Principal principal) {
        return service.importLocalProgress(studentIdFrom(principal), codigo, request);
    }

    private static UUID studentIdFrom(Principal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        try {
            return UUID.fromString(principal.getName());
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
    }
}
