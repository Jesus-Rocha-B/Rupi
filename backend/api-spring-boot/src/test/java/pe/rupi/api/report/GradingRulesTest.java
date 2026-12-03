package pe.rupi.api.report;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class GradingRulesTest {
    static GradeCalculator.Score score(String earned,String possible) {return new GradeCalculator.Score(new BigDecimal(earned),new BigDecimal(possible));}
    static GradingRules rules(String ad,String a,String b,String attempt,int percent,int minimum,String weight) {
        return GradingRules.validated(new BigDecimal(ad),new BigDecimal(a),new BigDecimal(b),attempt,percent,minimum,weight);
    }
    static GradesRepository.Attempt attempt(String id,String earned,String possible) {
        return new GradesRepository.Attempt(id,"s","act","Quiz","2026-12-03",new BigDecimal(earned),new BigDecimal(possible),1,1,0,0);
    }
    @Test void customScaleChangesTheLetterButNotTheValue() {
        var strict=rules("19.0","16.0","12.5","ULTIMO",70,2,"IGUAL");
        var avg=GradeCalculator.average(List.of(score("9","10")),strict);
        assertEquals(new BigDecimal("18.0"),avg.value());assertEquals("A",avg.letter());
        assertEquals("AD",GradeCalculator.average(List.of(score("9","10"))).letter());
        assertEquals("B",GradeCalculator.average(List.of(score("5","8")),strict).letter()); // 12.5 exacto
    }
    @Test void pointsWeightSumsPointsInsteadOfAveragingActivities() {
        var scores=List.of(score("1","2"),score("10","10"));
        assertEquals(new BigDecimal("15.0"),GradeCalculator.average(scores).value());
        assertEquals(new BigDecimal("18.3"),GradeCalculator.average(scores,rules("18","14","11","ULTIMO",70,2,"PUNTOS")).value());
    }
    @Test void attemptRulePicksLatestFirstOrBest() {
        var newestFirst=List.of(attempt("new","5","10"),attempt("best","9","10"),attempt("old","2","10"));
        assertEquals("new",GradesService.pick(newestFirst,GradingRules.DEFAULT).get("s").get("act").id());
        assertEquals("old",GradesService.pick(newestFirst,rules("18","14","11","PRIMERO",70,2,"IGUAL")).get("s").get("act").id());
        assertEquals("best",GradesService.pick(newestFirst,rules("18","14","11","MEJOR",70,2,"IGUAL")).get("s").get("act").id());
    }
    @Test void alertUsesTheClassroomPercentAndMinimum() {
        var loose=rules("18","14","11","ULTIMO",50,3,"IGUAL");
        assertTrue(GradingRules.DEFAULT.needsAttention(2,1));
        assertFalse(loose.needsAttention(2,0));
        assertTrue(loose.needsAttention(4,1));assertFalse(loose.needsAttention(4,2));
    }
    @Test void invalidRulesAreRejected() {
        assertThrows(ResponseStatusException.class,()->rules("14","14","11","ULTIMO",70,2,"IGUAL"));
        assertThrows(ResponseStatusException.class,()->rules("21","14","11","ULTIMO",70,2,"IGUAL"));
        assertThrows(ResponseStatusException.class,()->rules("18","14","11.25","ULTIMO",70,2,"IGUAL"));
        assertThrows(ResponseStatusException.class,()->rules("18","14","11","OTRO",70,2,"IGUAL"));
        assertThrows(ResponseStatusException.class,()->rules("18","14","11","ULTIMO",5,2,"IGUAL"));
        assertThrows(ResponseStatusException.class,()->rules("18","14","11","ULTIMO",70,2,"MAS"));
    }
}
