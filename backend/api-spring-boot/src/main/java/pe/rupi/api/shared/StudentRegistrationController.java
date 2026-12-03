package pe.rupi.api.shared;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class StudentRegistrationController {
    private final URI endpoint;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public StudentRegistrationController(@Value("${RUPI_ADMIN_URL:http://127.0.0.1:8082}") String identityUrl) {
        endpoint = URI.create(identityUrl).resolve("/api/admin/v1/registro-estudiante");
    }

    @PostMapping(value = "/api/v1/auth/register", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> register(@RequestBody byte[] body, HttpServletRequest request) {
        SessionController.checkOrigin(request);
        if (body.length > 32768) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE);
        var signup = HttpRequest.newBuilder(endpoint)
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .header("Origin", endpoint.getScheme() + "://" + endpoint.getAuthority())
                .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
        try {
            var result = client.send(signup, HttpResponse.BodyHandlers.ofString());
            if (result.statusCode() == 201 || result.statusCode() == 400 || result.statusCode() == 409) {
                return ResponseEntity.status(result.statusCode()).contentType(MediaType.APPLICATION_JSON).body(result.body());
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (java.io.IOException ex) {
            throw unavailable();
        }
        throw unavailable();
    }

    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No pudimos conectar con el registro de Rupi.");
    }
}
