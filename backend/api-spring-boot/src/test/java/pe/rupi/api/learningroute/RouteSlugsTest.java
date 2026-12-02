package pe.rupi.api.learningroute;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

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
        assertTrue(RouteSlugs.communitySlug("Ana Gómez").matches("ana-gomez-[a-z0-9]{5}"));
        assertTrue(RouteSlugs.communitySlug("").matches("docente-[a-z0-9]{5}"));
    }

    @Test
    void slugDeTituloQuitaTildesYSimbolos() {
        assertEquals("taller-de-cuentos-y-mitos-andinos",
                RouteSlugs.titleSlug("Taller de cuentos y mitos andinos", s -> false));
        assertEquals("mi-ruta-algebra", RouteSlugs.titleSlug("¡Mi ruta! (Álgebra)", s -> false));
    }

    @Test
    void slugDeTituloAgregaNumeroSiYaExiste() {
        Set<String> usados = Set.of("mitos-andinos", "mitos-andinos-2");
        assertEquals("mitos-andinos-3", RouteSlugs.titleSlug("Mitos andinos", usados::contains));
    }

    @Test
    void slugDeTituloUsaSufijoAleatorioSiSeAgotanLosNumeros() {
        String slug = RouteSlugs.titleSlug("Mitos", s -> s.equals("mitos") || s.matches("mitos-[2-9]"));
        assertTrue(slug.matches("mitos-[a-z0-9]{5}"));
    }

    @Test
    void slugDeTituloVacioOReservadoSeAjusta() {
        assertEquals("ruta", RouteSlugs.titleSlug("¿?", s -> false));
        assertEquals("ruta-rupi-matematica-2", RouteSlugs.titleSlug("Rupi Matemática 2", s -> false));
    }

    @Test
    void slugDeTituloLargoSeRecorta() {
        String slug = RouteSlugs.titleSlug("palabra ".repeat(20), s -> false);
        assertTrue(slug.length() <= RouteSlugs.MAX_TITLE_LENGTH);
        assertTrue(!slug.endsWith("-"));
    }
}
