package com.murciarun;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

class LineaDeSalidaTest {
    private static List<Main.TarjetaLinea> leer(LocalDate hoy) throws Exception {
        try (InputStream in = LineaDeSalidaTest.class.getResourceAsStream("/lineadesalida-proximas.html")) {
            assertNotNull(in, "falta el HTML de muestra");
            Document doc = Jsoup.parse(in, "UTF-8", "https://lineadesalida.net/");
            return Main.leerTarjetasLineaDeSalida(doc, hoy);
        }
    }

    private static Main.TarjetaLinea buscar(List<Main.TarjetaLinea> lista, String fragmento) {
        for (Main.TarjetaLinea t : lista) if (t.titulo.contains(fragmento)) return t;
        fail("No aparece: " + fragmento);
        return null;
    }

    @Test
    void leeLasPruebasSinDuplicadosNiExcluidas() throws Exception {
        List<Main.TarjetaLinea> tarjetas = leer(LocalDate.of(2026, 12, 10));
        assertEquals(20, tarjetas.size());
        Set<String> urls = new HashSet<>();
        for (Main.TarjetaLinea t : tarjetas) {
            assertTrue(urls.add(t.url), "enlace repetido: " + t.url);
            assertTrue(t.url.startsWith("https://lineadesalida.net/carreras/"), t.url);
            if (t.titulo.contains("Ruta 091") || t.titulo.contains("Milla Solidaria")) {
                // La web muestra una imagen de relleno ("cartel próximamente"): no se guarda como cartel.
                assertNull(t.imagen, "relleno guardado como cartel");
            } else {
                assertNotNull(t.imagen, "sin cartel: " + t.titulo);
                assertTrue(t.imagen.startsWith("https://lineadesalida.net/storage/miniaturas/"), t.imagen);
                assertFalse(t.imagen.contains("proximamente"), t.imagen);
            }
            assertFalse(t.titulo.contains("Nordic"));
            assertFalse(t.titulo.contains("Baño"));
            assertFalse(t.titulo.contains("Campoamor"));
            assertFalse(t.titulo.contains("El campo en marcha"));
        }
    }

    @Test
    void fichaConFechaSedeCartelYDisciplina() throws Exception {
        List<Main.TarjetaLinea> tarjetas = leer(LocalDate.of(2026, 12, 10));
        Main.TarjetaLinea cxm = buscar(tarjetas, "CXM Vista Alegre");
        assertEquals("https://lineadesalida.net/carreras/ix-cxm-vista-alegre-sierra-gorda", cxm.url);
        assertEquals(LocalDate.of(2027, 1, 17), cxm.fecha);
        assertEquals("Cartagena", cxm.municipio);
        assertEquals("Trail", cxm.modalidad);

        Main.TarjetaLinea bolnuevo = buscar(tarjetas, "Calas de Bolnuevo");
        assertEquals("Mazarrón", bolnuevo.municipio);
        assertEquals("Trail", bolnuevo.modalidad);
        assertEquals("Trail", buscar(tarjetas, "Trail de Alumbres").modalidad);
        assertEquals("Cartagena", buscar(tarjetas, "Trail de Alumbres").municipio);
        assertEquals("Trail", buscar(tarjetas, "Vrutrail").modalidad);
        assertEquals("Campo a través", buscar(tarjetas, "Cross de Navidad").modalidad);
        assertEquals("Asfalto", buscar(tarjetas, "San Silvestre Cartagena").modalidad);
        assertEquals("Asfalto", buscar(tarjetas, "Media Maratón y 10K").modalidad);
    }

    @Test
    void noIncluyePruebasPasadas() throws Exception {
        List<Main.TarjetaLinea> tarjetas = leer(LocalDate.of(2027, 2, 1));
        for (Main.TarjetaLinea t : tarjetas) assertFalse(t.fecha.isBefore(LocalDate.of(2027, 2, 1)), t.titulo);
        assertTrue(tarjetas.size() < 20);
    }

    @Test
    void detectaLaMismaPruebaPublicadaPorOtraFuente() {
        assertTrue(Main.esMismaCarrera("San Silvestre Cartagena 2026", "Cartagena",
                "San Silvestre de Cartagena 2026", "Cartagena"));
        assertTrue(Main.esMismaCarrera("Media Maratón y 10K ‐ Ciudad de Cartagena 2027", "Cartagena",
                "34 Edición Media Maratón y 10K Ciudad de Cartagena 2027", "Cartagena"));
        assertTrue(Main.esMismaCarrera("Mar Menor Running Challenge 2026", "La Manga",
                "IX Mar Menor Running La Manga 2026", "La Manga del Mar Menor"));
        assertTrue(Main.esMismaCarrera("III Desafío Cimas de Blanca Trail", "Blanca",
                "III Desafío Cimas de Blanca Trail", "Blanca"));
    }

    @Test
    void noFusionaPruebasDistintas() {
        assertFalse(Main.esMismaCarrera("San Silvestre Cartagena 2026", "Cartagena",
                "San Silvestre de Murcia 2026", "Murcia"));
        assertFalse(Main.esMismaCarrera("Media Maratón y 10K ‐ Ciudad de Cartagena 2027", "Cartagena",
                "Media Maratón Molina de Segura 2026", "Molina de Segura"));
        assertFalse(Main.esMismaCarrera("ANIMAL 5K y 10K Academia General del Aire 2027", "San Javier",
                "FloraRun 2027", "Cieza"));
    }

    @Test
    void mismoNombreEnOtroMunicipioNoSeFusiona() {
        assertFalse(Main.esMismaCarrera("Carrera de Navidad", "Lorca", "Carrera de Navidad", "Cieza"));
        assertTrue(Main.esMismaCarrera("Carrera de Navidad", "Lorca", "Carrera de Navidad", "Lorca"));
    }

    @Test
    void laFichaDeBabelSportConYSinReglamentoEsLaMisma() {
        assertEquals("https://www.babelsport.com/evento/santa-cruz-2026/",
                Main.normalizarUrlFicha("https://www.babelsport.com/evento/santa-cruz-2026/Reglamento/"));
        assertEquals("https://www.babelsport.com/evento/santa-cruz-2026/",
                Main.normalizarUrlFicha("https://www.babelsport.com/evento/santa-cruz-2026/"));
        assertEquals("https://lineadesalida.net/carreras/x/reglamento",
                Main.normalizarUrlFicha("https://lineadesalida.net/carreras/x/reglamento"));
    }

    @Test
    void mismoOrganizadorYDiaConPruebasDistintasNoSeFusiona() {
        assertFalse(Main.esMismaCarrera("XIII San Jorge Dragon Trail", "Molina de Segura",
                "XIII San Jorge Dragon Kid Cross", "Molina de Segura"));
        assertFalse(Main.modalidadesCompatibles("Trail", "Asfalto"));
        assertTrue(Main.modalidadesCompatibles("Trail", "trail"));
    }

    @Test
    void laMismaRutaPublicadaPorDosAgendasSeFusiona() {
        assertTrue(Main.esMismaCarrera("RUTA SENDERISTA: Estación del Puerto Cueva del Pruerto", "Calasparra",
                "Ruta senderista Estacion de Calasparra - Cueva del puerto", "Calasparra"));
    }
}
