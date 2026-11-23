package com.murciarun;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jsoup.Jsoup;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Recolector del calendario público JSON de AsusPuestos.
 * La web no incluye las tarjetas en el HTML inicial: las pinta desde api/datos.php.
 */
final class AsusPuestosApi {
    private static final String ENDPOINT = "https://www.asuspuestos.es/api/datos.php";
    private static final ZoneId ZONA_LOCAL = ZoneId.of("Europe/Madrid");

    record Evento(String nombre, String url, String municipio, LocalDate fecha,
                  String modalidad, String cartel) { }

    private AsusPuestosApi() { }

    static List<Evento> descargarEventosMurcia() {
        try {
            String json = Jsoup.connect(ENDPOINT)
                    .userAgent("Mozilla/5.0 (compatible; MurciaRun/1.0)")
                    .ignoreContentType(true)
                    .timeout(20000)
                    .execute()
                    .body();
            List<Evento> eventos = parsearEventosMurcia(json,
                    LocalDate.now(ZONA_LOCAL));
            System.out.println("OK -> AsusPuestos API | eventos futuros de Murcia="
                    + eventos.size() + " | endpoint=" + ENDPOINT);
            return eventos;
        } catch (Exception e) {
            System.out.println("Aviso AsusPuestos API: " + e.getMessage());
            return List.of();
        }
    }

    static List<Evento> parsearEventosMurcia(String json, LocalDate hoy) {
        JsonObject raiz = JsonParser.parseString(json).getAsJsonObject();
        if (!raiz.has("ok") || !raiz.get("ok").getAsBoolean()) {
            throw new IllegalArgumentException("La API de AsusPuestos no confirma ok=true");
        }
        JsonArray proximos = raiz.has("proximos") && raiz.get("proximos").isJsonArray()
                ? raiz.getAsJsonArray("proximos") : new JsonArray();

        Map<String, Evento> unicos = new LinkedHashMap<>();
        int provinciaMurcia = 0;
        for (JsonElement elemento : proximos) {
            if (!elemento.isJsonObject()) continue;
            JsonObject item = elemento.getAsJsonObject();

            // El API identifica Murcia con el código provincial INE 30.
            String provincia = texto(item, "provincia");
            if (!"30".equals(provincia)) continue;
            provinciaMurcia++;

            String slug = texto(item, "slug");
            String nombre = texto(item, "nombre");
            String localidad = texto(item, "localidad");
            if (slug.isBlank() || !slug.matches("[a-zA-Z0-9-]{3,180}")
                    || nombre.isBlank() || localidad.isBlank()) continue;

            if (!item.has("fecha") || item.get("fecha").isJsonNull()) continue;
            long epoch;
            try {
                epoch = item.get("fecha").getAsLong();
            } catch (RuntimeException invalida) {
                continue;
            }
            if (epoch <= 0) continue;

            LocalDate fecha;
            try {
                fecha = Instant.ofEpochSecond(epoch).atZone(ZONA_LOCAL).toLocalDate();
            } catch (RuntimeException invalida) {
                continue;
            }
            if (fecha.isBefore(hoy)) continue;

            String url = Main.normalizarUrlAlcanzaTuMeta(
                    "https://www.alcanzatumeta.es/" + slug);
            if (url == null) continue;

            String municipio = Main.detectarMunicipio(localidad);
            // La provincia 30 ya confirma la Región de Murcia. Si la localidad es una
            // pedanía aún no incluida en los alias, conservamos el nombre que da la API.
            if (municipio == null || municipio.equals("Región de Murcia")) {
                municipio = localidad.trim();
            }

            String codigo = texto(item, "modalidad").toUpperCase(Locale.ROOT);
            String modalidad = modalidad(codigo, nombre, texto(item, "distancias"));

            String cartel = texto(item, "cartel");
            if (!cartel.startsWith("https://") || cartel.toLowerCase(Locale.ROOT).contains("asuspuestos.png")) {
                cartel = null;
            }

            unicos.putIfAbsent(slug, new Evento(nombre.trim(), url, municipio,
                    fecha, modalidad, cartel));
        }

        System.out.println("AsusPuestos API | próximos=" + proximos.size()
                + " | provincia 30=" + provinciaMurcia
                + " | válidos futuros y únicos=" + unicos.size());
        return new ArrayList<>(unicos.values());
    }

    private static String texto(JsonObject item, String clave) {
        if (!item.has(clave) || item.get(clave).isJsonNull()) return "";
        try {
            return item.get(clave).getAsString().trim();
        } catch (RuntimeException ignorado) {
            return "";
        }
    }

    private static String modalidad(String codigo, String nombre, String distancias) {
        String texto = Main.normalizarTexto(nombre + " " + distancias);
        return switch (codigo) {
            case "CT" -> "Campo a través";
            case "TRI" -> "Triatlón";
            case "DU", "DC" -> "Duatlón";
            case "AC" -> "Acuatlón";
            case "MTB", "BTT" -> "MTB";
            case "TRS" -> texto.contains("senderismo") && !texto.contains("trail")
                    ? "Senderismo" : "Trail";
            case "OBS" -> texto.contains("hyrox") ? "HYROX"
                    : texto.contains("crossfit") ? "CrossFit" : "Carrera de obstáculos";
            case "MLT" -> "Multideporte";
            case "RU" -> "Running";
            default -> {
                if (texto.contains("acuatlon")) yield "Acuatlón";
                if (texto.contains("triatlon")) yield "Triatlón";
                if (texto.contains("duatlon")) yield "Duatlón";
                if (texto.contains("senderismo")) yield "Senderismo";
                if (texto.contains("trail")) yield "Trail";
                if (texto.contains("campo a traves") || texto.contains("cross")) yield "Campo a través";
                if (texto.contains("hyrox")) yield "HYROX";
                if (texto.contains("crossfit")) yield "CrossFit";
                yield "Running";
            }
        };
    }
}
