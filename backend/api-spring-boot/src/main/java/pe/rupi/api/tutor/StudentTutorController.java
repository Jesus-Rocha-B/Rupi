package pe.rupi.api.tutor;

import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Chat y consentimiento del apoderado para el tutor Rupi. */
@RestController
@RequestMapping("/api/v1/student/tutor")
public class StudentTutorController {
    private final StudentTutorService service;
    private final TutorConsentService consent;

    public StudentTutorController(StudentTutorService service, TutorConsentService consent) {
        this.service = service;
        this.consent = consent;
    }

    /** routeId es opcional: sin él, el tutor da ayuda general en modo de pistas guiadas. */
    public record ChatBody(UUID routeId, String message, List<StudentTutorService.Turn> history) {}
    public record ConsentBody(Boolean granted, String tutorName, String relation) {}

    @GetMapping("/consent")
    public TutorConsentService.ConsentView consentStatus(Principal principal) {
        return consent.status(studentId(principal));
    }

    @PutMapping("/consent")
    public TutorConsentService.ConsentView updateConsent(@RequestBody ConsentBody body, Principal principal) {
        if (body == null || body.granted() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica si otorgas o revocas el permiso.");
        }
        return consent.update(studentId(principal), body.granted(), body.tutorName(), body.relation());
    }

    @PostMapping("/chat")
    public StudentTutorService.Reply chat(@RequestBody ChatBody body, Principal principal) {
        UUID student = studentId(principal);
        if (body == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escribe tu pregunta para Rupi.");
        return service.chat(student, body.routeId(), body.message(), body.history());
    }

    private UUID studentId(Principal principal) {
        if (principal == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        try {
            return UUID.fromString(principal.getName());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
    }
}
