package com.murciarun;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.List;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

class RockTheSportTest {
    private static Document leer(String recurso) throws Exception {
        try (InputStream in = RockTheSportTest.class.getResourceAsStream(recurso)) {
            assertNotNull(in, "falta " + recurso);
            return Jsoup.parse(in, "UTF-8", "https://web.rockthesport.com/");
        }
    }

    @Test
    void leeLasTresPruebasDeMurciaConFechaSedeYDisciplina() throws Exception {
        List<Main.TarjetaRockTheSport> t = Main.leerTarjetasRockTheSport(leer("/rockthesport-murcia.html"), LocalDate.of(2026, 12, 20));
        assertEquals(3, t.size());

        assertEquals("Carnival Cuerva Run", t.get(0).titulo);
        assertEquals("https://web.rockthesport.com/es/event/carnival-cuerva-run", t.get(0).url);
        assertEquals(LocalDate.of(2027, 1, 23), t.get(0).fecha);
        assertEquals("Águilas", t.get(0).municipio);
        assertEquals("Trail", t.get(0).modalidad);

        assertEquals("I OPEN WATER Nadar Bien", t.get(1).titulo);
        assertEquals(LocalDate.of(2027, 5, 7), t.get(1).fecha);
        assertEquals("Cartagena", t.get(1).municipio, "Cabo de Palos pertenece a Cartagena");
        assertEquals("Natación", t.get(1).modalidad);

        assertEquals(LocalDate.of(2027, 5, 15), t.get(2).fecha);
        assertEquals("Cartagena", t.get(2).municipio);
        assertEquals("Natación", t.get(2).modalidad);
        assertTrue(t.get(2).titulo.startsWith("TRAVESIA POR EL MAR MENOR"));
    }

    @Test
    void noIncluyePruebasPasadas() throws Exception {
        List<Main.TarjetaRockTheSport> t = Main.leerTarjetasRockTheSport(leer("/rockthesport-murcia.html"), LocalDate.of(2027, 2, 1));
        assertEquals(2, t.size());
        assertEquals("I OPEN WATER Nadar Bien", t.get(0).titulo);
    }

    @Test
    void elMunicipioSeSacaDeLaDireccionSinConfundirLaProvincia() {
        assertEquals("Águilas", Main.municipioDesdeDireccion("Águilas, Murcia"));
        assertEquals("Cartagena", Main.municipioDesdeDireccion("Calle Amoladeras, 13, Cabo De Palos, Murcia"));
        assertEquals("Cartagena", Main.municipioDesdeDireccion("Paseo Marítimo, S/N, Los Nietos, Cartagena, Murcia, Murcia"));
        assertEquals("Murcia", Main.municipioDesdeDireccion("Murcia, Murcia"));
        assertEquals("Región de Murcia", Main.municipioDesdeDireccion(""));
        assertEquals("Región de Murcia", Main.municipioDesdeDireccion("Murcia"));
    }

    @Test
    void laModalidadSigueElDeporteDeLaFicha() {
        assertEquals("Trail", Main.modalidadRockTheSport("Trail", "Carnival Cuerva Run"));
        assertEquals("Natación", Main.modalidadRockTheSport("Natación", "Travesía"));
        assertEquals("Triatlón", Main.modalidadRockTheSport("Triatlón", "X"));
        assertEquals("Asfalto", Main.modalidadRockTheSport("Running", "10K Ciudad de Murcia"));
    }

    @Test
    void elCartelEsLaUrlOriginalYNoLaRedimensionadaDeNext() throws Exception {
        String cartel = Main.cartelDesdeMetaRockTheSport(leer("/rockthesport-ficha.html"));
        assertNotNull(cartel);
        assertTrue(cartel.startsWith("https://rtsfiles.blob.core.windows.net/manager/14242/library/root/"), cartel);
        assertFalse(cartel.contains("_next/image"), cartel);
    }
}
