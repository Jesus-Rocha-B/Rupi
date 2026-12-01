package pe.rupi.api.gamification;

import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import pe.rupi.api.learningroute.LearningRouteDtos.BadgeDto;

@RestController
@RequestMapping("/api/v1/student/badges")
public class GamificationController {
    private final NamedParameterJdbcTemplate jdbc;

    public GamificationController(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    public List<BadgeDto> listStudentBadges(Principal principal) {
        UUID studentId = studentIdFrom(principal);
        String sql = """
                SELECT i.codigo, i.nombre, i.descripcion
                FROM gamificacion_insignia_usuario u
                JOIN gamificacion_insignia i ON i.id = u.insignia_id
                WHERE u.usuario_id = :userId
                ORDER BY u.obtenida_en DESC
                """;
        return jdbc.query(sql, new MapSqlParameterSource("userId", studentId.toString()),
                (rs, rowNum) -> new BadgeDto(
                        rs.getString("codigo"),
                        rs.getString("nombre"),
                        rs.getString("descripcion"),
                        "medal"
                )
        );
    }

    /** Insignia del catálogo con su estado para el estudiante; web y móvil leen la misma lista. */
    public record CatalogBadgeDto(String code, String name, String description, String icon, boolean earned) {}

    /**
     * Catálogo completo de insignias activas, con las ganadas primero. Es de solo lectura: las
     * insignias solo se otorgan al completar paradas y rutas.
     */
    @GetMapping("/catalog")
    public List<CatalogBadgeDto> catalog(Principal principal) {
        UUID studentId = studentIdFrom(principal);
        String sql = """
                SELECT i.codigo, i.nombre, i.descripcion, (u.insignia_id IS NOT NULL) AS ganada
                FROM gamificacion_insignia i
                LEFT JOIN gamificacion_insignia_usuario u
                  ON u.insignia_id = i.id AND u.usuario_id = :userId
                WHERE i.activa = TRUE
                ORDER BY ganada DESC, u.obtenida_en DESC, i.nombre
                """;
        return jdbc.query(sql, new MapSqlParameterSource("userId", studentId.toString()),
                (rs, rowNum) -> new CatalogBadgeDto(
                        rs.getString("codigo"),
                        rs.getString("nombre"),
                        rs.getString("descripcion"),
                        "medal",
                        rs.getBoolean("ganada")
                )
        );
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
