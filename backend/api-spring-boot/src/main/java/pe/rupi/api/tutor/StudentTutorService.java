package pe.rupi.api.tutor;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.rupi.api.learningroute.LearningRouteDtos.RouteDetailResponse;
import pe.rupi.api.learningroute.LearningRouteDtos.RouteNode;
import pe.rupi.api.learningroute.LearningRouteService;

/**
 * Tutor Rupi para el móvil. El servicio de IA no exige sesión y su cuota es de todos, así que el
 * celular nunca le habla directamente: llega aquí con la sesión del estudiante y este servicio
 * arma el contexto de la ruta desde la base de datos (no confía en lo que mande el celular), aplica
 * el modo de ayuda que eligió el docente (HU-15), limita el uso por estudiante y recién entonces
 * consulta a la IA.
 */
@Service
public class StudentTutorService {
    private static final Logger log = LoggerFactory.getLogger(StudentTutorService.class);
    private static final tools.jackson.databind.json.JsonMapper JSON = tools.jackson.databind.json.JsonMapper.builder().build();

    public static final int MAX_MESSAGE = 2000;
    public static final int MAX_HISTORY = 10;
    static final int MAX_TURN = 4000;
    /** Preguntas permitidas por estudiante en la ventana; protege la cuota de la IA. */
    static final int LIMIT = 12;
    static final Duration WINDOW = Duration.ofMinutes(1);

    public record Turn(String role, String content) {}
    public record Reply(String reply) {}

    /** Texto máximo de una parada y de todo el resumen que se manda a la IA. */
    static final int MAX_STOP_TEXT = 700;
    static final int MAX_SUMMARY = 8000;

    private final LearningRouteService routes;
    private final TutorSupportService support;
    private final TutorContentRepository content;
    private final TutorConsentService consent;
    private final String iaUrl;
    private final Clock clock;
    private final Map<String, Deque<Instant>> recent = new ConcurrentHashMap<>();
    private volatile HttpClient client;

    @Autowired
    public StudentTutorService(LearningRouteService routes, TutorSupportService support, TutorContentRepository content,
            TutorConsentService consent,
            @Value("${rupi.tutor.ia-url:http://127.0.0.1:8000/api/v1/ia/tutor/chat}") String iaUrl) {
        this(routes, support, content, consent, iaUrl, Clock.systemUTC());
    }

    StudentTutorService(LearningRouteService routes, TutorSupportService support, TutorContentRepository content,
            String iaUrl, Clock clock) {
        this(routes, support, content, null, iaUrl, clock);
    }

    StudentTutorService(LearningRouteService routes, TutorSupportService support, TutorContentRepository content,
            TutorConsentService consent, String iaUrl, Clock clock) {
        this.routes = routes;
        this.support = support;
        this.content = content;
        this.consent = consent;
        this.iaUrl = iaUrl;
        this.clock = clock;
    }

    private HttpClient client() {
        if (client == null) {
            synchronized (this) {
                if (client == null) {
                    client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
                            .followRedirects(HttpClient.Redirect.NEVER).build();
                }
            }
        }
        return client;
    }

    public Reply chat(UUID studentId, UUID routeId, String rawMessage, List<Turn> history) {
        String message = rawMessage == null ? "" : rawMessage.trim();
        if (message.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escribe tu pregunta para Rupi.");
        }
        if (message.length() > MAX_MESSAGE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Tu pregunta es muy larga. Cuéntamela en menos de " + MAX_MESSAGE + " letras.");
        }
        if (consent != null) {
            consent.requireConsent(studentId);
        }
        allow(studentId.toString());

        Map<String, Object> context = new LinkedHashMap<>();
        String mode = TutorSupportService.GUIDED;
        if (routeId != null) {
            // Sin inscripción válida, getForStudent responde 404: nadie consulta rutas ajenas.
            RouteDetailResponse route = routes.getForStudent(studentId, routeId);
            context.put("roadmapTitle", route.title());
            context.put("currentGrade", route.grade() == null ? "" : route.grade().name());
            context.put("currentSubject", route.area() == null ? "" : route.area().name());
            if (route.culturalContext() != null && route.culturalContext().description() != null) {
                context.put("roadmapDescription", route.culturalContext().description());
            }
            RouteNode current = currentStop(route);
            // Solo el texto de las paradas que el alumno ya puede abrir: lo bloqueado no se adelanta.
            var openIds = route.nodes() == null ? List.<UUID>of() : route.nodes().stream()
                    .filter(n -> !"BLOQUEADO".equals(n.state())).map(RouteNode::id).toList();
            Map<UUID, String> texts = content.accessibleText(routeId, openIds);
            context.put("stopsSummary", stopsSummary(route.nodes(), texts));
            if (current != null) {
                context.put("stopTitle", current.title());
                String currentText = texts.get(current.id());
                if (currentText != null) context.put("lessonContent", clip(currentText, MAX_STOP_TEXT));
            }
            mode = support.student(studentId.toString(), routeId.toString()).mode();
        }
        context.put("assistanceMode", mode);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", message);
        body.put("context", context);
        body.put("history", cleanHistory(history));
        return new Reply(askIa(body));
    }

    private static String clip(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max).trim() + "…";
    }

    static String stopsSummary(List<RouteNode> nodes, Map<UUID, String> texts) {
        if (nodes == null || nodes.isEmpty()) return "";
        StringBuilder text = new StringBuilder();
        nodes.stream().sorted(Comparator.comparingInt(RouteNode::sequence)).forEach(node -> {
            text.append(node.sequence()).append(". ").append(node.title());
            if ("COMPLETADO".equals(node.state())) text.append(" (ya completada)");
            else if ("EN_CURSO".equals(node.state())) text.append(" (en curso)");
            String body = texts.get(node.id());
            if (body != null && !body.isBlank()) text.append(": ").append(clip(body, MAX_STOP_TEXT));
            text.append('\n');
        });
        String summary = text.toString().trim();
        return summary.length() <= MAX_SUMMARY ? summary : summary.substring(0, MAX_SUMMARY);
    }

    private static RouteNode currentStop(RouteDetailResponse route) {
        List<RouteNode> nodes = route.nodes() == null ? List.of() : route.nodes();
        var remembered = route.enrollment() == null ? null : route.enrollment().lastVisitedNodeId();
        return nodes.stream().filter(n -> n.id().equals(remembered) && !"BLOQUEADO".equals(n.state())).findFirst()
                .orElseGet(() -> nodes.stream().filter(n -> "EN_CURSO".equals(n.state())).findFirst()
                .orElseGet(() -> nodes.stream().filter(n -> "DISPONIBLE".equals(n.state())).findFirst().orElse(null)));
    }

    static List<Map<String, String>> cleanHistory(List<Turn> history) {
        List<Map<String, String>> clean = new ArrayList<>();
        if (history == null) return clean;
        for (Turn turn : history) {
            if (turn == null || turn.content() == null || turn.content().isBlank()) continue;
            String role = turn.role() == null ? "" : turn.role().trim().toLowerCase();
            if (!role.equals("user") && !role.equals("assistant")) continue;
            String content = turn.content().trim();
            clean.add(Map.of("role", role, "content", content.length() > MAX_TURN ? content.substring(0, MAX_TURN) : content));
        }
        return clean.size() > MAX_HISTORY ? new ArrayList<>(clean.subList(clean.size() - MAX_HISTORY, clean.size())) : clean;
    }

    private void allow(String student) {
        Instant now = clock.instant();
        Deque<Instant> queue = recent.computeIfAbsent(student, key -> new java.util.ArrayDeque<>());
        synchronized (queue) {
            while (!queue.isEmpty() && queue.peekFirst().isBefore(now.minus(WINDOW))) queue.pollFirst();
            if (queue.size() >= LIMIT) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "Vamos con calma: espera un momentito antes de preguntarle otra vez a Rupi.");
            }
            queue.addLast(now);
        }
    }

    /** Mensaje de rechazo de la IA (texto fijo en español); se descarta si no es un texto corto y simple. */
    static String rejectionDetail(String body) {
        try {
            if (body == null || body.length() > 2000) return null;
            String detail = JSON.readTree(body).path("detail").asText("").trim();
            return detail.isEmpty() || detail.length() > 200 ? null : detail;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private String askIa(Map<String, Object> body) {
        final String unavailable = "Rupi no puede responder ahora. Inténtalo de nuevo en un momento.";
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(iaUrl)).timeout(Duration.ofSeconds(40))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body))).build();
            HttpResponse<String> response = client().send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 400) {
                // La validación de seguridad de la IA rechazó la pregunta: se le dice al niño que la reformule.
                String detail = rejectionDetail(response.body());
                if (detail != null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, detail);
            }
            if (response.statusCode() != 200 || response.body() == null || response.body().length() > 100_000) {
                // El detalle de la IA (clave, cuota) queda en el log del servidor y no llega al niño.
                log.warn("El servicio de IA del tutor respondió {}", response.statusCode());
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, unavailable);
            }
            String reply = JSON.readTree(response.body()).path("reply").asText("").trim();
            if (reply.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, unavailable);
            }
            return reply;
        } catch (ResponseStatusException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, unavailable);
        } catch (IOException | RuntimeException e) {
            log.warn("No se pudo consultar el servicio de IA del tutor: {}", e.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, unavailable);
        }
    }
}
