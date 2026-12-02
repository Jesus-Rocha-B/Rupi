package pe.rupi.api.learningroute;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertMatch;

import org.junit.jupiter.api.Test;

class RouteSlugsTest {

    @Test
    void normalizaAliasQuitaTildesEspaciosYSimbolos() {
        assertEquals("ana-gomez-2", RouteSlugs.normalizeAlias("Ana Gómez_2"));
        assertEquals("ninos-de-ayacucho", RouteSlugs.normalizeAlias("  Niños de Ayacucho!! "));
        assertEquals("", RouteSlugs.normalizeAlias("¿¡?"));
        assertEquals("", RouteSlugs.normalizeAlias(null));
    }

    @Test
    void recortaAliasLargoSinTerminarEnGuion() {
        String largo = "a".repeat(29) + " bcdef";
        String slug = RouteSlugs.normalizeAlias(largo);
        assertEquals("a".repeat(29), slug);
    }

    @Test
    void rutaOficialUsaCursoYGrado() {
        assertEquals("rupi-matematica-2", RouteSlugs.officialSlug("matematica", 2));
        assertEquals("rupi-ciencia-tecnologia-5", RouteSlugs.officialSlug("ciencia-tecnologia", 5));
    }

    @Test
    void rutaDeComunidadUsaAliasMasCincoCaracteres() {
        assertMatch("ana-gomez-[a-z0-9]{5}", RouteSlugs.communitySlug("Ana Gómez"));
        assertMatch("docente-[a-z0-9]{5}", RouteSlugs.communitySlug(""));
    }
}
