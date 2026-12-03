package pe.rupi.api.report;

import java.math.*;
import java.util.*;

/** Puntajes de Rupi, no valoración oficial de competencias. */
public final class GradeCalculator {
    private GradeCalculator() {}
    public record Score(BigDecimal earned, BigDecimal possible) {}
    public record Average(BigDecimal value, double sortValue, String letter) {}
    private record Fraction(BigInteger numerator, BigInteger denominator) {
        Fraction add(Fraction other) {
            var n=numerator.multiply(other.denominator).add(other.numerator.multiply(denominator));
            var d=denominator.multiply(other.denominator);var gcd=n.gcd(d);
            return new Fraction(n.divide(gcd),d.divide(gcd));
        }
    }
    public static boolean valid(Score score) {
        return score!=null && score.earned()!=null && score.possible()!=null && score.possible().signum()>0
            && score.earned().signum()>=0 && score.earned().compareTo(score.possible())<=0;
    }
    public static Average average(List<Score> scores) {return average(scores,GradingRules.DEFAULT);}
    /** IGUAL: cada actividad pesa lo mismo. PUNTOS: se suman los puntos de todas y se lleva a 20. */
    public static Average average(List<Score> scores,GradingRules rules) {
        if(scores.isEmpty()) return null;
        for(var score:scores) if(!valid(score)) throw new IllegalArgumentException("Puntaje fuera de rango");
        BigInteger numerator,denominator;
        if("PUNTOS".equals(rules.weight())) {
            int scale=scores.stream().mapToInt(s->Math.max(s.earned().scale(),s.possible().scale())).max().orElse(0);
            numerator=scores.stream().map(s->s.earned().setScale(scale).unscaledValue()).reduce(BigInteger.ZERO,BigInteger::add).multiply(BigInteger.valueOf(20));
            denominator=scores.stream().map(s->s.possible().setScale(scale).unscaledValue()).reduce(BigInteger.ZERO,BigInteger::add);
        } else {
            var sum=new Fraction(BigInteger.ZERO,BigInteger.ONE);
            for(var score:scores) {
                int scale=Math.max(score.earned().scale(),score.possible().scale());
                sum=sum.add(new Fraction(score.earned().setScale(scale).unscaledValue().multiply(BigInteger.valueOf(20)),
                    score.possible().setScale(scale).unscaledValue()));
            }
            numerator=sum.numerator();denominator=sum.denominator().multiply(BigInteger.valueOf(scores.size()));
        }
        // La letra usa el valor exacto: n/d >= umbral  <=>  n*10 >= d*(umbral*10), umbrales con un decimal.
        String letter="C";
        for(var entry:List.of(Map.entry("AD",rules.ad()),Map.entry("A",rules.a()),Map.entry("B",rules.b()))) {
            if(numerator.multiply(BigInteger.TEN).compareTo(denominator.multiply(entry.getValue().setScale(1).unscaledValue()))>=0) {
                letter=entry.getKey();break;
            }
        }
        var n=new BigDecimal(numerator);var d=new BigDecimal(denominator);
        return new Average(n.divide(d,1,RoundingMode.HALF_UP),n.divide(d,MathContext.DECIMAL128).doubleValue(),letter);
    }
}
