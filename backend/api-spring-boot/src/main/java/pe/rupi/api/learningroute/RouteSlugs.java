package pe.rupi.api.learningroute;

import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Slugs legibles para la URL de cada ruta: rupi-matematica-2 (oficiales) y alias-k7x2q (comunidad/docentes).
 * El id interno (UUID) no cambia; el slug solo se usa en las URLs.
 */
public final class RouteSlugs {

    static final int SUFFIX_LENGTH = 5;
    static final int MAX_ALIAS_LENGTH = 30;
    private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";
    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");
    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final SecureRandom RANDOM = new SecureRandom();

    private RouteSlugs() {
    }

    /** "Ana Gómez_2" -> "ana-gomez-2". Quita tildes, pasa a minúsculas y cambia todo lo demás por guiones. */
    public static String normalizeAlias(String raw) {
        if (raw == null) {
            return "";
        }
        String text = DIACRITICS.matcher(Normalizer.normalize(raw, Normalizer.Form.NFD)).replaceAll("");
        String slug = NON_ALNUM.matcher(text.toLowerCase(Locale.ROOT)).replaceAll("-");
        slug = slug.replaceAll("^-+|-+$", "");
        if (slug.length() > MAX_ALIAS_LENGTH) {
            slug = slug.substring(0, MAX_ALIAS_LENGTH).replaceAll("-+$", "");
        }
        return slug;
    }

    /** Ruta oficial de un curso y un grado: rupi-matematica-2. */
    public static String officialSlug(String courseWord, int gradeNumber) {
        return "rupi-" + normalizeAlias(courseWord) + "-" + gradeNumber;
    }

    /** Ruta de comunidad o docente: alias-k7x2q. Si el alias queda vacío usa "docente". */
    public static String communitySlug(String alias) {
        String base = normalizeAlias(alias);
        if (base.isEmpty()) {
            base = "docente";
        }
        return base + "-" + randomSuffix();
    }

    static String randomSuffix() {
        StringBuilder suffix = new StringBuilder(SUFFIX_LENGTH);
        for (int i = 0; i < SUFFIX_LENGTH; i++) {
            suffix.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return suffix.toString();
    }
}
