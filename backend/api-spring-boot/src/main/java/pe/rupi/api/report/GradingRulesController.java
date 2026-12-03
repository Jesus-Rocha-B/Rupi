package pe.rupi.api.report;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** El docente ajusta cómo se califica en su aula: escala de letras, intento que cuenta, alerta y pesos. */
@RestController
@RequestMapping("/api/v1/teacher/results-reports/classrooms/{room}/grading-rules")
public class GradingRulesController {
    public record Body(BigDecimal ad,BigDecimal a,BigDecimal b,String attempt,Integer alertPercent,Integer alertMinimum,String weight) {}
    private final Rules rules;
    public GradingRulesController(Rules rules) {this.rules=rules;}
    private static String teacher(Principal principal) {
        if(principal==null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        try {return UUID.fromString(principal.getName()).toString();}
        catch(IllegalArgumentException ex) {throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);}
    }
    @GetMapping
    public GradingRules get(@PathVariable UUID room,Principal principal) {return rules.get(teacher(principal),room.toString());}
    @PutMapping
    public GradingRules save(@PathVariable UUID room,@RequestBody Body body,Principal principal) {
        if(body==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Faltan las reglas.");
        return rules.save(teacher(principal),room.toString(),GradingRules.validated(body.ad(),body.a(),body.b(),body.attempt(),
            body.alertPercent(),body.alertMinimum(),body.weight()));
    }
    @DeleteMapping
    public GradingRules reset(@PathVariable UUID room,Principal principal) {return rules.reset(teacher(principal),room.toString());}

    @Service
    public static class Rules {
        private final ResultsReportService access;
        private final ResultsReportRepository repo;
        public Rules(ResultsReportService access,ResultsReportRepository repo) {this.access=access;this.repo=repo;}
        private void authorize(String teacher,String room) {
            if(access.classrooms(teacher).stream().noneMatch(c->c.id().equals(room))) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        public GradingRules get(String teacher,String room) {authorize(teacher,room);return repo.gradingRules(room);}
        @Transactional
        public GradingRules save(String teacher,String room,GradingRules rules) {
            authorize(teacher,room);
            try {repo.saveGradingRules(room,teacher,rules);}
            catch(DataAccessException ex) {throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Las reglas aún no se pueden guardar: falta aplicar la migración V57.");}
            return repo.gradingRules(room);
        }
        @Transactional
        public GradingRules reset(String teacher,String room) {
            authorize(teacher,room);
            try {repo.resetGradingRules(room);} catch(DataAccessException ignored) {/* sin tabla ya rigen los valores de Rupi */}
            return GradingRules.DEFAULT;
        }
    }
}
