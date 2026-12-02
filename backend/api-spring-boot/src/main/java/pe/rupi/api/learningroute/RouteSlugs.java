package pe.rupi.api.learningroute;

import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Slugs legibles para la URL de cada ruta: rupi-matematica-2 (oficiales) y el título de la ruta
 * (comunidad/docentes), por ejemplo taller-de-cuentos-y-mitos-andinos.
 * El id interno (UUID) no cambia; el slug solo se usa en las URLs.
 */
public final class RouteSlugs {

    static final int SUFFIX_LENGTH = 5;
    static final int MAX_ALIAS_LENGTH = 30;
    static final int MAX_TITLE_LENGTH = 60;
    private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";
    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");
    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final SecureRandom RANDOM = new SecureRandom();

    private RouteSlugs() {
    }

    /** "Ana Gómez_2" -> "ana-gomez-2". Quita tildes, pasa a minúsculas y cambia todo lo demás por guiones. */
    public static String normalizeAlias(String raw) {
        return normalize(raw, MAX_ALIAS_LENGTH);
    }

    /** "Taller de cuentos y mitos andinos" -> "taller-de-cuentos-y-mitos-andinos" (máximo 60 caracteres). */
    public static String normalizeTitle(String raw) {
        return normalize(raw, MAX_TITLE_LENGTH);
    }

    private static String normalize(String raw, int maxLength) {
        if (raw == null) {
            return "";
        }
        String text = DIACRITICS.matcher(Normalizer.normalize(raw, Normalizer.Form.NFD)).replaceAll("");
        String slug = NON_ALNUM.matcher(text.toLowerCase(Locale.ROOT)).replaceAll("-");
        slug = slug.replaceAll("^-+|-+$", "");
        if (slug.length() > maxLength) {
            slug = slug.substring(0, maxLength).replaceAll("-+$", "");
        }
        return slug;
    }

    /** Ruta oficial de un curso y un grado: rupi-matematica-2. */
    public static String officialSlug(String courseWord, int gradeNumber) {
        return "rupi-" + normalizeAlias(courseWord) + "-" + gradeNumber;
    }

    /** Ruta de comunidad o docente por alias: alias-k7x2q. Si el alias queda vacío usa "docente". */
    public static String communitySlug(String alias) {
        String base = normalizeAlias(alias);
        if (base.isEmpty()) {
            base = "docente";
        }
        return base + "-" + randomSuffix();
    }

    /**
     * Slug a partir del título de la ruta. Si ya existe (según {@code exists}) agrega -2, -3 ... -9 y,
     * como último recurso, un sufijo de 5 caracteres. El prefijo "rupi-" queda reservado para rutas oficiales.
     */
    public static String titleSlug(String title, Predicate<String> exists) {
        String base = normalizeTitle(title);
        if (base.isEmpty()) {
            base = "ruta";
        }
        if (base.startsWith("rupi-")) {
            base = "ruta-" + base;
        }
        if (!exists.test(base)) {
            return base;
        }
        for (int n = 2; n <= 9; n++) {
            String candidate = base + "-" + n;
            if (!exists.test(candidate)) {
                return candidate;
            }
        }
        for (int attempt = 0; attempt < 20; attempt++) {
            String candidate = base + "-" + randomSuffix();
            if (!exists.test(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("No se pudo generar un slug único para la ruta");
    }

    static String randomSuffix() {
        StringBuilder suffix = new StringBuilder(SUFFIX_LENGTH);
        for (int i = 0; i < SUFFIX_LENGTH; i++) {
            suffix.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return suffix.toString();
    }
}
