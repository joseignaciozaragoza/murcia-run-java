package com.murciarun;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class EventIdentityTest {
    @Test
    void mismoEventoMismaFechaYMismoMunicipioTieneLaMismaClave() {
        LocalDate fecha = LocalDate.of(2026, 11, 15);
        String a = Main.construirClaveEvento("XLVIII Subida al Castillo 2026", fecha, "Águilas");
        String b = Main.construirClaveEvento("40 Subida al Castillo", fecha, "Aguilas");
        assertFalse(a.isEmpty());
        assertEquals(a, b);
    }

    @Test
    void mismaPruebaEnOtraFechaNoEsDuplicado() {
        String a = Main.construirClaveEvento("Carrera Popular del Puerto", LocalDate.of(2026, 11, 15), "Águilas");
        String b = Main.construirClaveEvento("Carrera Popular del Puerto", LocalDate.of(2026, 11, 16), "Águilas");
        assertNotEquals(a, b);
    }

    @Test
    void mismaPruebaEnOtroMunicipioNoEsDuplicado() {
        LocalDate fecha = LocalDate.of(2026, 11, 15);
        String a = Main.construirClaveEvento("Carrera Popular del Puerto", fecha, "Águilas");
        String b = Main.construirClaveEvento("Carrera Popular del Puerto", fecha, "Lorca");
        assertNotEquals(a, b);
    }

    @Test
    void variantesDeLocalidadSeAgrupanEnSuMunicipio() {
        LocalDate fecha = LocalDate.of(2026, 11, 15);
        String puerto = Main.construirClaveEvento("Sendero Azul", fecha, "Puerto de Mazarrón");
        String mazarron = Main.construirClaveEvento("Sendero Azul", fecha, "Mazarrón");
        assertEquals(mazarron, puerto);
    }

    @Test
    void nombresConTildesSeNormalizan() {
        assertEquals(Main.claveNombreEvento("Carrera de Águilas 2026"),
                     Main.claveNombreEvento("Carrera de Aguilas"));
    }

    @Test
    void fechaNoInterpretableNoSeConvierteEnHoy() {
        assertNull(Main.parsearFecha("fecha pendiente de confirmar", LocalDate.of(2026, 11, 22)));
        assertNull(Main.parsearFecha(null, LocalDate.of(2026, 11, 22)));
    }

    @Test
    void fechaValidaSeInterpretaSinInventarOtraFecha() {
        assertEquals(LocalDate.of(2026, 11, 15),
                     Main.parsearFecha("15/11/2026", LocalDate.of(2026, 11, 22)));
    }

    @Test
    void municipioDesconocidoNoSeAsignaAlAzar() {
        assertEquals("", Main.construirClaveEvento("Carrera Popular del Puerto",
                     LocalDate.of(2026, 11, 15), "Municipio desconocido"));
    }

    @Test
    void eventoSinMunicipioSeConservaConIdentificadorDeFuenteEstable() {
        String url = "https://ejemplo.test/evento/123";
        assertEquals(Main.construirIdDocumentoEvento("", url),
                     Main.construirIdDocumentoEvento("", url));
        assertNotEquals(Main.construirIdDocumentoEvento("", url),
                        Main.construirIdDocumentoEvento("", "https://ejemplo.test/evento/456"));
    }
}
