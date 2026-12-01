package pe.rupi.api.tutor;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Consentimiento del apoderado para habilitar la Tutoría con IA (escuela_consentimiento_tutor). */
@Service
public class TutorConsentService {
    public static final String PURPOSE = "TUTORIA_IA";
    public static final String NOTICE_VERSION = "v1-2026";

    public record ConsentView(
            boolean granted,
            String state,
            String tutorName,
            String relation,
            String versionNotice,
            String updatedAt
    ) {}

    private final NamedParameterJdbcTemplate db;

    public TutorConsentService(NamedParameterJdbcTemplate db) {
        this.db = db;
    }

    public ConsentView status(UUID studentId) {
        List<Map<String, Object>> rows = db.queryForList("""
                SELECT estado, relacion, evidencia_referencia, version_aviso,
                       COALESCE(revocado_en, registrado_en) AS fecha
                FROM escuela_consentimiento_tutor
                WHERE estudiante_id = :student AND proposito = :purpose
                ORDER BY COALESCE(revocado_en, registrado_en) DESC
                LIMIT 1
                """, Map.of("student", studentId.toString(), "purpose", PURPOSE));

        if (rows.isEmpty()) {
            return new ConsentView(false, "PENDIENTE", null, null, NOTICE_VERSION, null);
        }
        Map<String, Object> row = rows.getFirst();
        String state = String.valueOf(row.get("estado"));
        String tutorName = row.get("evidencia_referencia") == null ? null : String.valueOf(row.get("evidencia_referencia"));
        String relation = row.get("relacion") == null ? null : String.valueOf(row.get("relacion"));
        String version = row.get("version_aviso") == null ? NOTICE_VERSION : String.valueOf(row.get("version_aviso"));
        String updatedAt = row.get("fecha") == null ? null : String.valueOf(row.get("fecha"));
        return new ConsentView("OTORGADO".equals(state), state, tutorName, relation, version, updatedAt);
    }

    public ConsentView update(UUID studentId, boolean granted, String rawTutorName, String rawRelation) {
        String state = granted ? "OTORGADO" : "REVOCADO";
        String tutorName = rawTutorName == null ? "" : rawTutorName.trim();
        String relation = rawRelation == null ? "" : rawRelation.trim();
        if (granted && tutorName.length() < 3) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Ingresa el nombre completo del apoderado para registrar el consentimiento.");
        }
        if (tutorName.length() > 255) tutorName = tutorName.substring(0, 255);
        if (relation.length() > 40) relation = relation.substring(0, 40);
        if (relation.isBlank()) relation = "Apoderado";

        List<String> existing = db.queryForList("""
                SELECT id FROM escuela_consentimiento_tutor
                WHERE estudiante_id = :student AND proposito = :purpose
                ORDER BY registrado_en DESC
                LIMIT 1
                """, Map.of("student", studentId.toString(), "purpose", PURPOSE), String.class);

        if (existing.isEmpty()) {
            db.update("""
                    INSERT INTO escuela_consentimiento_tutor
                    (id, estudiante_id, relacion, proposito, version_aviso, metodo_verificacion, evidencia_referencia, estado, revocado_en)
                    VALUES (:id, :student, :relation, :purpose, :version, 'REGISTRO_ESCOLAR', :evidence, :state,
                            CASE WHEN :state = 'REVOCADO' THEN NOW(6) ELSE NULL END)
                    """, Map.of(
                    "id", UUID.randomUUID().toString(),
                    "student", studentId.toString(),
                    "relation", relation,
                    "purpose", PURPOSE,
                    "version", NOTICE_VERSION,
                    "evidence", tutorName.isBlank() ? "Registro web escolar" : tutorName,
                    "state", state
            ));
        } else {
            db.update("""
                    UPDATE escuela_consentimiento_tutor
                    SET estado = :state,
                        relacion = COALESCE(NULLIF(:relation, ''), relacion),
                        evidencia_referencia = COALESCE(NULLIF(:evidence, ''), evidencia_referencia),
                        revocado_en = CASE WHEN :state = 'REVOCADO' THEN NOW(6) ELSE NULL END
                    WHERE id = :id
                    """, Map.of(
                    "id", existing.getFirst(),
                    "state", state,
                    "relation", relation,
                    "evidence", tutorName
            ));
        }
        return status(studentId);
    }

    public void requireConsent(UUID studentId) {
        if (!status(studentId).granted()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Tu apoderado aún no ha activado el permiso de Tutoría IA. Pídele que lo active en Mi Perfil.");
        }
    }
}
