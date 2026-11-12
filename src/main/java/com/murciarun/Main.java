package com.murciarun;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.SetOptions;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.cloud.FirestoreClient;

import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.io.FileInputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Main {

    private static final List MUNICIPIOS_MURCIA = Arrays.asList(
            "Águilas", "Aguilas", "Lorca", "Cartagena", "Molina de Segura",
            "Alcantarilla", "Mazarrón", "Mazarron", "Cieza", "Yecla", "Jumilla",
            "Totana", "Caravaca de la Cruz", "Caravaca", "San Javier", "San Pedro del Pinatar",
            "Torre-Pacheco", "Torre Pacheco", "Torrepacheco", "Las Torres de Cotillas",
            "Alhama de Murcia", "Alhama", "La Unión", "La Union", "Archena", "Mula",
            "Fuente Álamo", "Santomera", "Los Alcázares", "Los Alcazares", "Puerto Lumbreras",
            "Cehegín", "Cehegin", "Abarán", "Abaran", "Bullas", "Beniel", "Calasparra",
            "Fortuna", "Moratalla", "Blanca", "Librilla", "Pliego", "Ricote", "Ojós", "Ulea",
            "Cabo de Palos", "La Manga", "El Algar", "Pozo Estrecho", "Roldán", "Sucina",
            "Portman", "Portmán", "La Parroquia", "Murcia"
    );

    private static final List TEXTOS_BASURA = Arrays.asList(
            "inscríbete", "inscribete", "inscribirme", "inscripción", "inscripcion",
            "inscritos", "lista de espera", "el organizador", "listado de",
            "directo", "cronometraje", "servicios", "quienes somos", "blog", "reglamento", "resultados", "clasificaciones", "ver más", "leer más",
            "entradas recientes", "calendario", "inicio", "contacto", "aviso legal",
            "política de privacidad", "cookies", "noticias", "más info", "mas info",
            "circulares", "normativa", "ranking", "escuelas", "federación", "federacion",
            "consultar inscripción", "consultar inscripcion", "modificar inscripción"
    );

    private static final Map MESES = crearMapaMeses();

    private static Map crearMapaMeses() {
        Map m = new HashMap();
        m.put("ene", 1); m.put("enero", 1);
        m.put("feb", 2); m.put("febrero", 2);
        m.put("mar", 3); m.put("marzo", 3);
        m.put("abr", 4); m.put("abril", 4);
        m.put("may", 5); m.put("mayo", 5);
        m.put("jun", 6); m.put("junio", 6);
        m.put("jul", 7); m.put("julio", 7);
        m.put("ago", 8); m.put("agosto", 8);
        m.put("sep", 9); m.put("sept", 9); m.put("septiembre", 9);
        m.put("oct", 10); m.put("octubre", 10);
        m.put("nov", 11); m.put("noviembre", 11);
        m.put("dic", 12); m.put("diciembre", 12);
        return m;
    }

    public static void main(String[] args) {
        try {
            System.out.println("Conectando con Firebase...");
            InputStream serviceAccount = new FileInputStream("serviceAccountKey.json");

            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(serviceAccount))
                    .build();

            if (FirebaseApp.getApps().isEmpty()) {
                FirebaseApp.initializeApp(options);
            }

            Firestore db = FirestoreClient.getFirestore();

            System.out.println("Limpiando registros antiguos en Firestore...");
            for (QueryDocumentSnapshot doc : db.collection("carreras").get().get().getDocuments()) {
                doc.getReference().delete().get();
            }

            System.out.println("Iniciando rastreo limpio de los 4 portales...");
            ArrayList carreras = extraerTodasLasCarreras();

            System.out.println("Guardando " + carreras.size() + " competiciones unicas en Firebase...");
            for (Object obj : carreras) {
                HashMap carrera = (HashMap) obj;
                String urlInscripcion = (String) carrera.get("url_inscripcion");
                if (urlInscripcion != null && !urlInscripcion.isEmpty()) {
                    String docId = "carrera_" + Math.abs(urlInscripcion.hashCode());
                    db.collection("carreras")
                            .document(docId)
                            .set(carrera, SetOptions.merge())
                            .get();
                }
            }

            System.out.println("Proceso finalizado con exito. Total sincronizado: " + carreras.size());
            System.exit(0);

        } catch (Exception e) {
            System.err.println("Error general: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static ArrayList extraerTodasLasCarreras() {
        LinkedHashMap mapaUnico = new LinkedHashMap();
        HashSet nombresVistos = new HashSet();

        // 1. Alcanza Tu Meta
        rastrearPortal(mapaUnico, nombresVistos, "https://www.alcanzatumeta.es/", "Alcanza Tu Meta", "Asfalto",
                new String[]{"/evento", "/carrera", "/prueba", "id=", "alcanzatumeta.es/"}, false);

        // 2. TriMurcia
        rastrearPortal(mapaUnico, nombresVistos, "https://trimurcia.es/", "TriMurcia", "Triatlón",
                new String[]{"/evento/", "/prueba/", "/competicion/", "triatlon", "duatlon", "acuatlon"}, false);
        rastrearPortal(mapaUnico, nombresVistos, "https://trimurcia.es/calendario/", "TriMurcia", "Triatlón",
                new String[]{"/evento/", "/prueba/", "/competicion/", "triatlon", "duatlon", "acuatlon"}, false);

        // 3. Asuspuestos
        rastrearPortal(mapaUnico, nombresVistos, "https://www.asuspuestos.es/", "Asuspuestos", "Asfalto",
                new String[]{"/evento", "/carrera", "/inscripcion", "/prueba"}, false);
        rastrearPortal(mapaUnico, nombresVistos, "https://www.asuspuestos.com/eventos", "Asuspuestos", "Asfalto",
                new String[]{"/evento", "/carrera", "/inscripcion", "/prueba"}, false);

        // 4. RockTheSport
        rastrearRockTheSport(mapaUnico, nombresVistos);

        return new ArrayList(mapaUnico.values());
    }

    private static void rastrearRockTheSport(LinkedHashMap mapaUnico, HashSet nombresVistos) {
        LocalDate hoy = LocalDate.now();
        int antes = mapaUnico.size();

        String[] endpointsApi = new String[]{
            "https://web.rockthesport.com/api/events?province=Murcia&pageSize=100",
            "https://web.rockthesport.com/api/v1/events?search=Murcia&limit=100",
            "https://www.rockthesport.com/es/eventos/murcia"
        };

        for (String apiUrl : endpointsApi) {
            try {
                Connection.Response res = Jsoup.connect(apiUrl)
                        .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                        .ignoreContentType(true)
                        .timeout(12000)
                        .execute();
                String body = res.body();
                if (body != null && body.contains("\"slug\"")) {
                    Matcher mSlug = Pattern.compile("\"slug\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
                    Matcher mName = Pattern.compile("\"(?:name|title)\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
                    while (mSlug.find()) {
                        String slug = mSlug.group(1);
                        String nombre = mName.find() ? limpiarTituloCarrera(mName.group(1)) : limpiarTituloCarrera(slug.replace("-", " "));
                        String href = "https://web.rockthesport.com/es/es/evento/" + slug;
                        if (esTituloValido(nombre)) {
                            String muni = detectarMunicipio(nombre);
                            LocalDate f = parsearFecha(nombre, hoy);
                            if (f != null && f.isBefore(hoy)) continue;
                            registrarCarrera(mapaUnico, nombresVistos, nombre, href, "RockTheSport", muni, f, detectarModalidad(nombre, "Asfalto"));
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        rastrearPortal(mapaUnico, nombresVistos, "https://web.rockthesport.com/es/allEvents", "RockTheSport", "Asfalto",
                new String[]{"/evento/"}, true);

        System.out.println("OK -> RockTheSport anadio " + (mapaUnico.size() - antes) + " carreras.");
    }

    private static void rastrearPortal(LinkedHashMap mapaUnico,
                                       HashSet nombresVistos,
                                       String urlPortal,
                                       String fuente,
                                       String modalidadPorDefecto,
                                       String[] patronesUrl,
                                       boolean exigirMunicipioMurcia) {
        try {
            Document doc = Jsoup.connect(urlPortal)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                    .timeout(15000)
                    .get();

            LocalDate hoy = LocalDate.now();
            int detallesConsultados = 0;

            for (Element a : doc.select("a[href]")) {
                String href = a.attr("abs:href").trim();
                if (!href.startsWith("http") || href.equals(urlPortal) || href.contains("#")) continue;

                String hrefLower = href.toLowerCase();
                // Excluir enlaces secundarios de inscritos, espera, resultados o redes
                if (hrefLower.contains("facebook.com") || hrefLower.contains("instagram.com") ||
                    hrefLower.contains("twitter.com") || hrefLower.contains("whatsapp.com") ||
                    hrefLower.contains("mailto:") || hrefLower.contains("javascript:") ||
                    hrefLower.contains("inscritos") || hrefLower.contains("espera") ||
                    hrefLower.contains("resultado") || hrefLower.contains("clasificacion") || hrefLower.endsWith("/directo") || hrefLower.contains("/directo/") || hrefLower.contains("/servicios") || hrefLower.contains("/contacto") ||
                    hrefLower.endsWith(".pdf")) continue;

                boolean coincidePatron = false;
                for (String p : patronesUrl) {
                    if (hrefLower.contains(p)) {
                        coincidePatron = true;
                        break;
                    }
                }
                if (!coincidePatron) continue;

                String textoEnlace = a.text().trim();
                Element contenedor = obtenerContenedorFicha(a);
                String textoCompleto = contenedor != null ? contenedor.text().trim() : textoEnlace;

                String tituloRaw = extraerTituloReal(a, contenedor, textoEnlace);
                String titulo = limpiarTituloCarrera(tituloRaw);
                if (!esTituloValido(titulo)) continue;

                if (titulo.contains("2024") || titulo.contains("2025")) continue;

                String contextoBusqueda = titulo + " " + textoCompleto;
                String municipio = detectarMunicipio(contextoBusqueda);
                LocalDate fechaDetectada = parsearFecha(contextoBusqueda, hoy);

                if ((fechaDetectada == null || municipio.equals("Región de Murcia")) && detallesConsultados < 80) {
                    String textoDetalle = obtenerTextoDetalle(href);
                    if (!textoDetalle.isEmpty()) {
                        detallesConsultados++;
                        if (fechaDetectada == null) {
                            fechaDetectada = parsearFecha(textoDetalle, hoy);
                        }
                        if (municipio.equals("Región de Murcia")) {
                            municipio = detectarMunicipio(textoDetalle);
                        }
                        if (exigirMunicipioMurcia && municipio.equals("Región de Murcia") && textoDetalle.toLowerCase().contains("murcia")) {
                            municipio = "Murcia";
                        }
                    }
                }

                if (exigirMunicipioMurcia && municipio.equals("Región de Murcia") && !contextoBusqueda.toLowerCase().contains("murcia")) {
                    continue;
                }

                if (fechaDetectada != null && fechaDetectada.isBefore(hoy)) {
                    continue;
                }

                String modalidad = detectarModalidad(titulo, modalidadPorDefecto);
                registrarCarrera(mapaUnico, nombresVistos, titulo, href, fuente, municipio, fechaDetectada, modalidad);
            }
            System.out.println("OK -> " + fuente + " (" + urlPortal + ") -> " + mapaUnico.size() + " acumuladas.");
        } catch (Exception e) {
            System.out.println("Aviso " + fuente + ": " + e.getMessage());
        }
    }

    private static void registrarCarrera(LinkedHashMap mapaUnico,
                                         HashSet nombresVistos,
                                         String titulo,
                                         String href,
                                         String fuente,
                                         String municipio,
                                         LocalDate fechaDetectada,
                                         String modalidad) {
        if (mapaUnico.containsKey(href)) return;

        // Deduplicar tambien por nombre normalizado para no repetir la misma carrera
        String claveNombre = titulo.toLowerCase().replaceAll("[^a-z0-9]", "");
        if (claveNombre.length() > 8 && nombresVistos.contains(claveNombre)) return;
        nombresVistos.add(claveNombre);

        String fechaFormateada = fechaDetectada != null
                ? fechaDetectada.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                : "Fecha por confirmar";
        long ordenTimestamp = fechaDetectada != null
                ? fechaDetectada.toEpochDay()
                : 999999L;

        HashMap c = new HashMap();
        c.put("nombre", titulo);
        c.put("url_inscripcion", href);
        c.put("url", href);
        c.put("fuente", fuente);
        c.put("municipio", municipio);
        c.put("fecha", fechaFormateada);
        c.put("orden", ordenTimestamp);
        c.put("modalidad", modalidad);
        c.put("actualizado_el", new Date().toString());
        mapaUnico.put(href, c);
    }

    private static String limpiarTituloCarrera(String raw) {
        if (raw == null) return "";
        String t = raw.replaceAll("\\s+", " ").trim();
        // Eliminar prefijos tipo "15 nov · 10:00" o "15/11/2026 -" pegados al nombre
        t = t.replaceFirst("^\\d{1,2}\\s+(?:ene|feb|mar|abr|may|jun|jul|ago|sep|oct|nov|dic)[a-z]*\\s*[·\\-•]?\\s*(?:\\d{1,2}:\\d{2})?\\s*", "");
        t = t.replaceFirst("^\\d{1,2}[/\\-]\\d{1,2}[/\\-]\\d{2,4}\\s*[·\\-•:]?\\s*", "");
        return t.trim();
    }

    private static String obtenerTextoDetalle(String url) {
        try {
            Document subDoc = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .timeout(7000)
                    .get();
            String bodyText = subDoc.body() != null ? subDoc.body().text() : "";
            return bodyText.length() > 2500 ? bodyText.substring(0, 2500) : bodyText;
        } catch (Exception e) {
            return "";
        }
    }

    private static LocalDate parsearFecha(String texto, LocalDate hoy) {
        Matcher m1 = Pattern.compile("\\b(\\d{1,2})[/\\-](\\d{1,2})[/\\-](20\\d{2})\\b").matcher(texto);
        while (m1.find()) {
            try {
                int dia = Integer.parseInt(m1.group(1));
                int mes = Integer.parseInt(m1.group(2));
                int anio = Integer.parseInt(m1.group(3));
                if (mes >= 1 && mes <= 12 && dia >= 1 && dia <= 31) {
                    return LocalDate.of(anio, mes, dia);
                }
            } catch (Exception ignored) {}
        }

        Matcher m2 = Pattern.compile("\\b(\\d{1,2})\\s+(?:de\\s+)?([a-zA-Záéíóú]+)(?:\\s+(?:de\\s+)?(20\\d{2}))?\\b", Pattern.CASE_INSENSITIVE).matcher(texto);
        while (m2.find()) {
            try {
                int dia = Integer.parseInt(m2.group(1));
                String mesStr = m2.group(2).toLowerCase();
                if (MESES.containsKey(mesStr)) {
                    int mes = (Integer) MESES.get(mesStr);
                    int anio = m2.group(3) != null ? Integer.parseInt(m2.group(3)) : hoy.getYear();
                    if (m2.group(3) == null && mes < hoy.getMonthValue()) {
                        anio = hoy.getYear() + 1;
                    }
                    if (dia >= 1 && dia <= 31) {
                        return LocalDate.of(anio, mes, dia);
                    }
                }
            } catch (Exception ignored) {}
        }

        return null;
    }

    private static Element obtenerContenedorFicha(Element a) {
        Element actual = a.parent();
        for (int i = 0; i < 4 && actual != null; i++) {
            String tag = actual.tagName();
            if (tag.equals("tr") || tag.equals("article") || tag.equals("li") ||
                actual.className().toLowerCase().matches(".*(card|event|carrera|item|prueba|row|box).*")) {
                return actual;
            }
            actual = actual.parent();
        }
        return a.parent();
    }

    private static String extraerTituloReal(Element a, Element contenedor, String textoEnlace) {
        String lower = textoEnlace.toLowerCase();
        boolean esBotonGenerico = false;
        for (Object obj : TEXTOS_BASURA) {
            String b = (String) obj;
            if (lower.equals(b) || lower.contains(b)) {
                esBotonGenerico = true;
                break;
            }
        }

        if (!esBotonGenerico && textoEnlace.length() >= 6) {
            return textoEnlace;
        }

        if (contenedor != null) {
            for (Element heading : contenedor.select("h1, h2, h3, h4, .titulo, .title, strong, td:first-child")) {
                String cand = heading.text().trim();
                String candLower = cand.toLowerCase();
                boolean candBasura = false;
                for (Object obj : TEXTOS_BASURA) {
                    if (candLower.contains((String) obj)) {
                        candBasura = true;
                        break;
                    }
                }
                if (cand.length() >= 6 && !candBasura) {
                    return cand;
                }
            }
        }
        return "";
    }

    private static boolean esTituloValido(String titulo) {
        if (titulo == null || titulo.length() < 6) return false;
        String lower = titulo.toLowerCase().trim();
        for (Object obj : TEXTOS_BASURA) {
            String basura = (String) obj;
            if (lower.equals(basura) || lower.contains(basura)) return false;
        }
        return true;
    }

    private static String detectarMunicipio(String texto) {
        for (Object obj : MUNICIPIOS_MURCIA) {
            String muni = (String) obj;
            Pattern p = Pattern.compile("\\b" + Pattern.quote(muni) + "\\b", Pattern.CASE_INSENSITIVE);
            if (p.matcher(texto).find()) {
                if (muni.equalsIgnoreCase("Aguilas")) return "Águilas";
                if (muni.equalsIgnoreCase("Mazarron")) return "Mazarrón";
                if (muni.equalsIgnoreCase("La Union")) return "La Unión";
                if (muni.equalsIgnoreCase("Cehegin")) return "Cehegín";
                if (muni.equalsIgnoreCase("Abaran")) return "Abarán";
                if (muni.equalsIgnoreCase("Los Alcazares")) return "Los Alcázares";
                if (muni.equalsIgnoreCase("Torrepacheco")) return "Torre-Pacheco";
                if (muni.equalsIgnoreCase("Portman")) return "Portmán";
                return muni;
            }
        }
        return "Región de Murcia";
    }

    private static String detectarModalidad(String titulo, String defecto) {
        String lower = titulo.toLowerCase();
        if (lower.contains("triatl")) return "Triatlón";
        if (lower.contains("duatl")) return "Duatlón";
        if (lower.contains("acuatl")) return "Acuatlón";
        if (lower.contains("trail") || lower.contains("montaña") || lower.contains("cxm")) return "Trail";
        return defecto;
    }
}