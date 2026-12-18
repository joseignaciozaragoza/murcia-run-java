package com.murciarun;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStream;
import java.time.LocalDate;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.Test;

class AlcanzaTarjetaTest {
    private static Document calendario() throws Exception {
        try (InputStream in = AlcanzaTarjetaTest.class.getResourceAsStream("/alcanza-calendario.html")) {
            assertNotNull(in, "falta el HTML de muestra");
            return Jsoup.parse(in, "UTF-8", "https://www.alcanzatumeta.es/");
        }
    }

    private static Element enlace(Document doc, String titulo) {
        for (Element h3 : doc.select("article.atmc-card h3 a")) {
            if (h3.text().trim().equals(titulo)) return h3;
        }
        fail("No aparece: " + titulo);
        return null;
    }

    @Test
    void laFechaSaleDeLaTarjetaYNoDelTextoDeLaFicha() throws Exception {
        Document doc = calendario();
        assertEquals(LocalDate.of(2026, 12, 31), Main.fechaTarjetaAlcanza(enlace(doc, "San Silvestre de Cartagena 2026")));
        assertEquals(LocalDate.of(2027, 3, 7),
                Main.fechaTarjetaAlcanza(enlace(doc, "34 Edición Media Maratón y 10K Ciudad de Cartagena 2027")));
        assertEquals(LocalDate.of(2026, 12, 13), Main.fechaTarjetaAlcanza(enlace(doc, "IX Mar Menor Running La Manga 2026")));
        assertEquals(LocalDate.of(2026, 12, 19), Main.fechaTarjetaAlcanza(enlace(doc, "San Silvestre Bruja Alcantarilla 2026")));
    }

    @Test
    void todasLasTarjetasTienenFecha() throws Exception {
        Document doc = calendario();
        int n = 0;
        for (Element a : doc.select("article.atmc-card h3 a")) {
            assertNotNull(Main.fechaTarjetaAlcanza(a), a.text());
            n++;
        }
        assertEquals(51, n);
    }

    @Test
    void laModalidadSigueLoQueDeclaraLaOrganizacion() throws Exception {
        Document doc = calendario();
        assertEquals("Trail", Main.modalidadTarjetaAlcanza(
                enlace(doc, "VI Carrera Solidaria Virgen de los Dolores Ricote 2027"), "Asfalto"));
        assertEquals("Campo a través", Main.modalidadTarjetaAlcanza(
                enlace(doc, "IV Carrera Popular La Molineta 2027"), "Asfalto"));
        assertEquals("Asfalto", Main.modalidadTarjetaAlcanza(
                enlace(doc, "San Silvestre de Cartagena 2026"), "Asfalto"));
        assertEquals("Trail", Main.modalidadTarjetaAlcanza(
                enlace(doc, "San Silvestre Trail de Pliego 2026"), "Asfalto"));
        assertEquals("Senderismo", Main.modalidadTarjetaAlcanza(
                enlace(doc, "X Caminata Solidaria Contra el Cáncer Cieza 2026"), "Asfalto"));
    }

    @Test
    void laPruebaDestacadaEnElCarruselTomaLaFechaDeSuTarjeta() throws Exception {
        Document doc;
        try (InputStream in = AlcanzaTarjetaTest.class.getResourceAsStream("/alcanza-calendario-destacadas.html")) {
            assertNotNull(in);
            doc = Jsoup.parse(in, "UTF-8", "https://www.alcanzatumeta.es/");
        }
        // El primer enlace de estas pruebas está en section.atmc-hero, fuera de la tarjeta.
        Element pliego = doc.selectFirst("a[href$=san-silvestre-trail-de-pliego-2026]");
        assertNotNull(pliego);
        assertNull(pliego.closest("article.atmc-card"));
        assertEquals(LocalDate.of(2026, 12, 26), Main.fechaTarjetaAlcanza(pliego));
        assertEquals("Trail", Main.modalidadTarjetaAlcanza(pliego, "Asfalto"));
        Element dragon = doc.selectFirst("a[href$=xiii-san-jorge-dragon-trail]");
        assertNotNull(dragon);
        assertEquals(LocalDate.of(2027, 2, 14), Main.fechaTarjetaAlcanza(dragon));
    }
}
