package pe.rupi.api.tutor;

import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Chat con el tutor Rupi para estudiantes con sesión (lo usa la app móvil). */
@RestController
@RequestMapping("/api/v1/student/tutor")
public class StudentTutorController {
    private final StudentTutorService service;

    public StudentTutorController(StudentTutorService service) {
        this.service = service;
    }

    /** routeId es opcional: sin él, el tutor da ayuda general en modo de pistas guiadas. */
    public record ChatBody(UUID routeId, String message, List<StudentTutorService.Turn> history) {}

    @PostMapping("/chat")
    public StudentTutorService.Reply chat(@RequestBody ChatBody body, Principal principal) {
        if (principal == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        UUID student;
        try {
            student = UUID.fromString(principal.getName());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        if (body == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escribe tu pregunta para Rupi.");
        return service.chat(student, body.routeId(), body.message(), body.history());
    }
}
