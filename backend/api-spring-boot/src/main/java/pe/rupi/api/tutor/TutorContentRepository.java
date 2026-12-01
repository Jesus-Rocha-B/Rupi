package pe.rupi.api.tutor;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Lectura (solo lectura) del texto de las paradas para que el tutor responda con el material de la ruta. */
@Repository
public class TutorContentRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public TutorContentRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Texto de las paradas indicadas, por id de nodo, en el orden de la ruta. Solo entrega paradas de una
     * actividad publicada que ya están dentro de su ventana de acceso (las mismas reglas de fecha que al
     * abrirlas), para que el tutor no revele lo que el docente programó para más adelante.
     */
    public Map<UUID, String> accessibleText(UUID routeId, Collection<UUID> nodeIds) {
        Map<UUID, String> texts = new LinkedHashMap<>();
        if (nodeIds == null || nodeIds.isEmpty()) return texts;
        var params = new MapSqlParameterSource("route", routeId.toString())
                .addValue("nodes", nodeIds.stream().map(UUID::toString).toList());
        jdbc.query("""
                SELECT n.id AS nodo, b.texto_cuerpo AS texto
                FROM aprendizaje_nodo_ruta n
                JOIN aprendizaje_version_actividad va ON va.id = n.version_actividad_id AND va.estado = 'PUBLICADO'
                JOIN aprendizaje_bloque_contenido b ON b.version_actividad_id = va.id
                WHERE n.version_ruta_id = :route
                  AND n.id IN (:nodes)
                  AND COALESCE(b.texto_cuerpo, '') <> ''
                  AND (n.disponible_desde IS NULL OR n.disponible_desde <= UTC_TIMESTAMP(6))
                  AND (n.bloqueado_desde IS NULL OR n.bloqueado_desde >= UTC_TIMESTAMP(6))
                ORDER BY n.numero_secuencia, b.numero_secuencia
                """, params, rs -> {
            UUID node = UUID.fromString(rs.getString("nodo"));
            texts.merge(node, rs.getString("texto").trim(), (a, b) -> a + " " + b);
        });
        return texts;
    }
}
