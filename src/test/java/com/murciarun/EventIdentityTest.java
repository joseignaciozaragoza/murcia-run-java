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
    void ordinalDeCaminataSeIgnoraAlCompararLaMismaPrueba() {
        assertEquals(Main.claveNombreEvento("X Caminata Solidaria Contra el Cáncer Cieza 2026"),
                     Main.claveNombreEvento("Caminata Solidaria Contra el Cáncer Cieza"));
    }

    @Test
    void descartaElTitularDeLaPortadaDeAlcanzaTuMetaComoSiFueraUnEvento() {
        assertTrue(Main.esTituloPocoDescriptivo("Encuentra tu próxima meta"));
        assertFalse(Main.esTituloPocoDescriptivo("40 Subida al Castillo de Lorca 2026"));
    }

    @Test
    void recuperaLosTresCartelesVerificadosDeLaCaptura() {
        assertEquals("https://alcanzatumeta.es/uploads/Cartel/97feac9da4cd968f320d7c66347d5f05.jpeg",
                Main.cartelConocidoPorEvento("XXIV Carrera Popular Ayuntamiento Fuente Álamo 2026"));
        assertEquals("https://alcanzatumeta.es/uploads/Cartel/d98893ce6ee522871d0bf31ad0ac1f58e85d084a8df046c5.jpg",
                Main.cartelConocidoPorEvento("40 Subida al Castillo de Lorca 2026"));
        assertEquals("https://alcanzatumeta.es/uploads/Cartel/c16ae79b1a971cc580714554232df1921ee7967d1f1a655e.jpg",
                Main.cartelConocidoPorEvento("Carrera Popular Día de la Constitución Totana 2026"));
        assertNull(Main.cartelConocidoPorEvento("Carrera Popular Día de la Constitución Totana 2027"));
    }

    @Test
    void unaImagenGenericaNoBloqueaLaRecuperacionDeUnCartelReal() {
        assertTrue(Main.debeReemplazarCartel(
                "https://www.alcanzatumeta.es/images/marcas/asuspuestos.png",
                "https://www.alcanzatumeta.es/uploads/Cartel/carrera-real.jpg",
                "Cross Escolar Jumilla 2026"));
        assertTrue(Main.debeReemplazarCartel(null,
                "https://www.alcanzatumeta.es/uploads/Cartel/carrera-real.jpg",
                "Cross Escolar Jumilla 2026"));
    }

    @Test
    void unCartelValidoNuncaSeSustituyePorUnLogotipo() {
        assertFalse(Main.debeReemplazarCartel(
                "https://www.alcanzatumeta.es/uploads/Cartel/carrera-real.jpg",
                "https://www.alcanzatumeta.es/images/marcas/asuspuestos.png",
                "Cross Escolar Jumilla 2026"));
    }

    @Test
    void noSeAceptanLogotiposComoCandidatoDeCartel() {
        assertFalse(Main.debeReemplazarCartel(null,
                "https://ejemplo.es/assets/logo-evento.png",
                "Carrera Popular de Murcia"));
    }

    @Test
    void logotipoGenericoDelPortalNoSeAceptaComoCartel() {
        assertFalse(Main.esImagenCartelValida(
                "https://www.alcanzatumeta.es/images/marcas/asuspuestos.png", ""));
        assertTrue(Main.esImagenCartelValida(
                "https://www.alcanzatumeta.es/carteles/carrera-cieza.jpg", "cartel carrera"));
    }

    @Test
    void nombresConTildesSeNormalizan() {
        assertEquals(Main.claveNombreEvento("Carrera de Águilas 2026"),
                     Main.claveNombreEvento("Carrera de Aguilas"));
    }

    @Test
    void fechasOficialesDeMaratonMurciaSeDetectanEnPortadaYFichas() {
        assertEquals(LocalDate.of(2027, 2, 7),
                Main.extraerFechaMaratonMurcia("42K - 21K07-FEB-2027 INSCRIPCIONES 2027"));
        assertEquals(LocalDate.of(2027, 2, 6),
                Main.extraerFechaMaratonMurcia("Sábado 6 de febrero de 2027 a las 9:00 h."));
        assertEquals(LocalDate.of(2027, 2, 6),
                Main.extraerFechaMaratonMurcia("sábado día 06 de FEBRERO 2027 con salida"));
        assertNull(Main.extraerFechaMaratonMurcia("42K - 21K fecha por confirmar"));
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
    void urlPublicaAlcanzaSeNormalizaSinParametrosNiBarraFinal() {
        assertEquals("https://www.alcanzatumeta.es/media-maraton-cieza",
                Main.normalizarUrlAlcanzaTuMeta("http://alcanzatumeta.es/media-maraton-cieza/?utm_source=calendario"));
    }

    @Test
    void rutasInternasDeAlcanzaNoSeImportanComoEventos() {
        assertNull(Main.normalizarUrlAlcanzaTuMeta("https://www.alcanzatumeta.es/panelmanager/media-maraton-cieza"));
        assertNull(Main.normalizarUrlAlcanzaTuMeta("https://www.alcanzatumeta.es/media-maraton-cieza/inscripcion-previa"));
        assertNull(Main.normalizarUrlAlcanzaTuMeta("https://www.alcanzatumeta.es/calendario"));
        assertNull(Main.normalizarUrlAlcanzaTuMeta("https://otro-dominio.test/media-maraton-cieza"));
    }

    @Test
    void variantesDeMunicipioUsanLaMismaIdentidadEnElRastreador() {
        LocalDate fecha = LocalDate.of(2026, 11, 22);
        String puerto = Main.construirClaveRegistro("Sendero Azul", fecha,
                "Puerto de Mazarrón", "https://ejemplo.test/sendero-azul");
        String mazarron = Main.construirClaveRegistro("Sendero Azul", fecha,
                "Mazarrón", "https://otro.test/sendero-azul");
        assertEquals(puerto, mazarron);
    }

    @Test
    void eventosSinMunicipioNoSeFusionanPorCompartirNombreYFecha() {
        LocalDate fecha = LocalDate.of(2026, 11, 22);
        String a = Main.construirClaveRegistro("Carrera Popular", fecha,
                "Región de Murcia", "https://fuente-a.test/carrera");
        String b = Main.construirClaveRegistro("Carrera Popular", fecha,
                "Región de Murcia", "https://fuente-b.test/carrera");
        String aRepetido = Main.construirClaveRegistro("Carrera Popular", fecha,
                "Región de Murcia", "https://fuente-a.test/carrera/");
        assertNotEquals(a, b);
        assertEquals(a, aRepetido);
    }

    @Test
    void eventoSinMunicipioSeConservaConIdentificadorDeFuenteEstable() {
        String url = "https://ejemplo.test/evento/123";
        assertEquals(Main.construirIdDocumentoEvento("", url),
                     Main.construirIdDocumentoEvento("", url));
        assertNotEquals(Main.construirIdDocumentoEvento("", url),
                        Main.construirIdDocumentoEvento("", "https://ejemplo.test/evento/456"));
    }

    @Test
    void natacionSeDetectaYTravesiaSinNadoNoEsNatacion() {
        assertEquals("Natación", Main.detectarModalidad("XXXIII Travesía a Nado al Puerto de Cartagena", "Asfalto"));
        assertEquals("Natación", Main.detectarModalidad("Campeonato Regional de Natación", "Asfalto"));
        assertEquals("Asfalto", Main.detectarModalidad("Travesía Sierra Espuña", "Asfalto"));
    }

    @Test
    void laDescripcionNoCambiaLaDisciplinaDeUnaCarrera() {
        assertEquals("Asfalto", Main.detectarModalidad("Media Maratón Ciudad de Murcia",
                "Patrocina CrossFit Lorca. Salida por la carretera de Alicante", "Asfalto"));
        assertEquals("Asfalto", Main.detectarModalidad("Prueba de Verano",
                "Triatlón sprint en la playa de una ficha compartida", "Asfalto"));
        assertEquals("Triatlón", Main.detectarModalidad("Triatlón Sprint en la Playa",
                "Carrera Popular de Navidad en la misma página", "Asfalto"));
    }


    @Test
    void unaTarjetaConVariasLocalidadesNoAsignaLaPrimeraPorAzar() {
        assertEquals("Cieza", Main.detectarMunicipioUnicoEnTexto("Localidad: Cieza, Murcia"));
        assertEquals("Región de Murcia", Main.detectarMunicipioUnicoEnTexto(
                "Carrera en Cieza y prueba distinta en Lorca"));
    }

    @Test
    void omiteEventosConocidosDeFueraDeLaRegionDeMurcia() {
        assertTrue(Main.esEventoConocidoFueraDeMurcia("XIII Carrera de Navidad Vera 2026"));
        assertTrue(Main.esEventoConocidoFueraDeMurcia("I Carrera Popular San Jeromín de Benferri 2026"));
        assertTrue(Main.esEventoConocidoFueraDeMurcia("12ª San Silvestre Pilareña 2026"));
        assertFalse(Main.esEventoConocidoFueraDeMurcia(
                "Carrera Popular de Navidad Subida al Castillo de Águilas 2026"));
    }

    @Test
    void carreteraYCrossNoCambianCarrerasAPie() {
        assertEquals("Asfalto", Main.detectarModalidad("10K por carretera Ciudad de Murcia", "Asfalto"));
        assertEquals("Ciclismo de carretera", Main.detectarModalidad("Ciclocross Alhama", "Asfalto"));
        assertEquals("Triatlón", Main.detectarModalidad("Triatlón Cross Águilas", "Asfalto"));
    }

    @Test
    void carteloConLogoComoSubcadenaNoSeDescarta() {
        assertTrue(Main.esImagenCartelValida(
                "https://ejemplo.es/uploads/Cartel/catalogo-carrera.jpg", "cartel Carrera del Catálogo"));
        assertFalse(Main.esImagenCartelValida("https://ejemplo.es/assets/logo-evento.png", ""));
    }

    @Test
    void crossTrailEsTrail() {
        assertEquals("Trail", Main.detectarModalidad("XIII Cross-Trail Calas de Bolnuevo", "Asfalto"));
        assertEquals("Campo a través", Main.detectarModalidad("XVIII Cross de Navidad de la Armada", "Asfalto"));
    }
}
