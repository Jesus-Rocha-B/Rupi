package pe.rupi.api.report;

import java.math.BigDecimal;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Reglas de calificación de un aula. Sin configuración propia se usan los valores de Rupi. */
public record GradingRules(BigDecimal ad,BigDecimal a,BigDecimal b,String attempt,int alertPercent,int alertMinimum,
                           String weight,boolean custom,String updatedAt) {
    public static final GradingRules DEFAULT=new GradingRules(new BigDecimal("18.0"),new BigDecimal("14.0"),new BigDecimal("11.0"),
        "ULTIMO",70,2,"IGUAL",false,null);
    public static GradingRules or(GradingRules rules) {return rules==null?DEFAULT:rules;}
    /** Atención: evidencia suficiente y aciertos por debajo del porcentaje del aula. */
    public boolean needsAttention(long answered,long correct) {
        return answered>=alertMinimum && correct*100<answered*alertPercent;
    }
    public String letter(BigDecimal grade) {
        return grade.compareTo(ad)>=0?"AD":grade.compareTo(a)>=0?"A":grade.compareTo(b)>=0?"B":"C";
    }
    private static BigDecimal threshold(BigDecimal value,String name) {
        if(value==null) throw invalid("Indica el mínimo de "+name+".");
        try {return value.setScale(1);}
        catch(ArithmeticException ex) {throw invalid("Usa como máximo un decimal en "+name+".");}
    }
    private static ResponseStatusException invalid(String text) {return new ResponseStatusException(HttpStatus.BAD_REQUEST,text);}
    /** Comprueba lo que envía el docente antes de guardarlo. */
    public static GradingRules validated(BigDecimal ad,BigDecimal a,BigDecimal b,String attempt,Integer alertPercent,Integer alertMinimum,String weight) {
        var x=threshold(ad,"AD");var y=threshold(a,"A");var z=threshold(b,"B");
        if(x.compareTo(new BigDecimal("20"))>0 || z.signum()<=0 || z.compareTo(y)>=0 || y.compareTo(x)>=0)
            throw invalid("La escala debe ir de menor a mayor: 0 < B < A < AD ≤ 20.");
        if(!Set.of("ULTIMO","MEJOR","PRIMERO").contains(attempt)) throw invalid("Elige qué intento cuenta.");
        if(alertPercent==null || alertPercent<10 || alertPercent>100) throw invalid("El porcentaje de alerta va de 10 a 100.");
        if(alertMinimum==null || alertMinimum<1 || alertMinimum>20) throw invalid("El mínimo de respuestas va de 1 a 20.");
        if(!Set.of("IGUAL","PUNTOS").contains(weight)) throw invalid("Elige cómo pesan las actividades.");
        return new GradingRules(x,y,z,attempt,alertPercent,alertMinimum,weight,true,null);
    }
}
