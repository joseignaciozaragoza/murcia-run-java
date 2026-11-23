package com.murciarun;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class AsusPuestosApiTest {
    @Test
    void importaSoloEventosFuturosDeLaProvinciaDeMurcia() {
        long futuro = Instant.parse("2026-12-01T09:00:00Z").getEpochSecond();
        long pasado = Instant.parse("2026-11-01T09:00:00Z").getEpochSecond();
        String json = """
                {
                  "ok": true,
                  "proximos": [
                    {"slug":"falcotrail-2026","nombre":"FalcoTrail 2026","fecha":%d,
                     "localidad":"Cehegin","provincia":"30","modalidad":"TRS",
                     "distancias":"22K Trail","cartel":"https://www.alcanzatumeta.es/cartel.jpg"},
                    {"slug":"evento-alicante","nombre":"Evento Alicante","fecha":%d,
                     "localidad":"Alicante","provincia":"03","modalidad":"RU","cartel":null},
                    {"slug":"evento-pasado","nombre":"Evento pasado","fecha":%d,
                     "localidad":"Murcia","provincia":"30","modalidad":"RU","cartel":null}
                  ]
                }
                """.formatted(futuro, futuro, pasado);

        var eventos = AsusPuestosApi.parsearEventosMurcia(json, LocalDate.of(2026, 11, 23));

        assertEquals(1, eventos.size());
        var evento = eventos.get(0);
        assertEquals("FalcoTrail 2026", evento.nombre());
        assertEquals("Cehegín", evento.municipio());
        assertEquals("Trail", evento.modalidad());
        assertEquals("https://www.alcanzatumeta.es/falcotrail-2026", evento.url());
        assertEquals("https://www.alcanzatumeta.es/cartel.jpg", evento.cartel());
    }

    @Test
    void interpretaFechaConZonaHorariaPeninsular() {
        long epoch = Instant.parse("2026-11-30T23:30:00Z").getEpochSecond();
        String json = """
                {"ok":true,"proximos":[
                  {"slug":"evento-murcia","nombre":"Evento Murcia","fecha":%d,
                   "localidad":"Murcia","provincia":"30","modalidad":"RU","cartel":null}
                ]}
                """.formatted(epoch);

        var eventos = AsusPuestosApi.parsearEventosMurcia(json, LocalDate.of(2026, 12, 1));

        assertEquals(1, eventos.size());
        assertEquals(LocalDate.of(2026, 12, 1), eventos.get(0).fecha());
    }

    @Test
    void rechazaRespuestaQueNoConfirmaOk() {
        assertThrows(IllegalArgumentException.class,
                () -> AsusPuestosApi.parsearEventosMurcia("{\"ok\":false,\"proximos\":[]}",
                        LocalDate.of(2026, 11, 23)));
    }

    @Test
    void evitaDuplicadosConElMismoSlug() {
        long futuro = Instant.parse("2026-12-01T09:00:00Z").getEpochSecond();
        String json = """
                {"ok":true,"proximos":[
                  {"slug":"misma-prueba","nombre":"Prueba Murcia","fecha":%d,
                   "localidad":"Murcia","provincia":"30","modalidad":"RU"},
                  {"slug":"misma-prueba","nombre":"Prueba Murcia repetida","fecha":%d,
                   "localidad":"Murcia","provincia":"30","modalidad":"RU"}
                ]}
                """.formatted(futuro, futuro);

        var eventos = AsusPuestosApi.parsearEventosMurcia(json, LocalDate.of(2026, 11, 23));

        assertEquals(1, eventos.size());
        assertEquals("Prueba Murcia", eventos.get(0).nombre());
    }
}
