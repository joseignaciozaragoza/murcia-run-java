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

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import com.google.cloud.firestore.WriteBatch;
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
            "consultar inscripción", "consultar inscripcion", "modificar inscripción",
            "ticket de soporte", "ticket", "soporte", "support", "organizadores", "organizer",
            "organizers", "privacidad", "privacy", "protección de datos", "proteccion de datos",
            "política de privacidad", "politica de privacidad", "aviso legal", "política de cookies",
            "politica de cookies", "home", "login", "registro", "más información", "mas informacion"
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
        try (InputStream serviceAccount = obtenerCredencialFirebase()) {
            System.out.println("Conectando con Firebase...");
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(serviceAccount))
                    .build();

            if (FirebaseApp.getApps().isEmpty()) {
                FirebaseApp.initializeApp(options);
            }

            Firestore db = FirestoreClient.getFirestore();
            System.out.println("Iniciando rastreo de portales deportivos...");
            ArrayList carreras = extraerTodasLasCarreras();

            // Protege Firestore ante bloqueos, cambios de web o resultados incompletos.
            if (carreras.size() < 5) {
                throw new IllegalStateException("Solo se han encontrado " + carreras.size()
                        + " eventos válidos. Se conservan los datos actuales de Firestore.");
            }

            System.out.println("Sincronizando " + carreras.size() + " eventos válidos...");
            WriteBatch batch = db.batch();
            int pendientes = 0;
            int guardados = 0;

            for (Object obj : carreras) {
                HashMap carrera = (HashMap) obj;
                String urlInscripcion = (String) carrera.get("url_inscripcion");
                String nombre = (String) carrera.get("nombre");
                if (urlInscripcion == null || urlInscripcion.isEmpty() || !esTituloValido(nombre)) continue;

                // Mantiene el ID anterior para actualizar sin duplicar documentos.
                String docId = "carrera_" + Math.abs((long) urlInscripcion.hashCode());
                batch.set(db.collection("carreras").document(docId), carrera, SetOptions.merge());
                pendientes++;
                guardados++;

                if (pendientes >= 400) {
                    batch.commit().get();
                    batch = db.batch();
                    pendientes = 0;
                }
            }

            if (pendientes > 0) batch.commit().get();
            System.out.println("Proceso finalizado. Eventos sincronizados: " + guardados
                    + ". No se han borrado registros antiguos preventivamente.");
        } catch (Exception e) {
            System.err.println("Error general: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static InputStream obtenerCredencialFirebase() throws Exception {
        String base64 = System.getenv("FIREBASE_SERVICE_ACCOUNT_BASE64");
        if (base64 != null && !base64.trim().isEmpty()) {
            return new ByteArrayInputStream(Base64.getDecoder().decode(base64.trim()));
        }
        String json = System.getenv("FIREBASE_SERVICE_ACCOUNT_JSON");
        if (json != null && !json.trim().isEmpty()) {
            return new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
        }
        String ruta = System.getenv("GOOGLE_APPLICATION_CREDENTIALS");
        if (ruta != null && !ruta.trim().isEmpty()) return new FileInputStream(ruta);
        return new FileInputStream("serviceAccountKey.json");
    }

    private static ArrayList extraerTodasLasCarreras() {
        LinkedHashMap mapaUnico = new LinkedHashMap();
        HashSet nombresVistos = new HashSet();

        // 1. Alcanza Tu Meta
        rastrearPortal(mapaUnico, nombresVistos, "https://www.alcanzatumeta.es/", "Alcanza Tu Meta", "Asfalto",
                new String[]{"/evento/", "/carrera/", "/prueba/", "id="}, false);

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
        LocalDate hoy = LocalDate.now(ZoneId.of("Europe/Madrid"));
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

            LocalDate hoy = LocalDate.now(ZoneId.of("Europe/Madrid"));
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
                    hrefLower.contains("resultado") || hrefLower.contains("clasificacion") ||
                    hrefLower.contains("/soporte") || hrefLower.contains("/support") ||
                    hrefLower.contains("/ticket") || hrefLower.contains("/organizador") ||
                    hrefLower.contains("/privacidad") || hrefLower.contains("/privacy") ||
                    hrefLower.contains("/cookies") || hrefLower.contains("/politica") ||
                    hrefLower.contains("/aviso-legal") || hrefLower.contains("/login") ||
                    hrefLower.endsWith("/directo") || hrefLower.contains("/directo/") || hrefLower.contains("/servicios") || hrefLower.contains("/contacto") ||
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
        if (titulo == null) return false;
        String limpio = titulo.replaceAll("\\s+", " ").trim();
        if (limpio.length() < 6 || limpio.length() > 180) return false;
        String lower = normalizarTexto(limpio);
        if (lower.isEmpty()) return false;

        for (Object obj : TEXTOS_BASURA) {
            String basura = normalizarTexto((String) obj);
            if (!basura.isEmpty() && lower.contains(basura)) return false;
        }

        Set genericos = new HashSet(Arrays.asList(
                "running", "triatlon", "duatlon", "acuatlon", "natacion", "atletismo",
                "asfalto", "trail", "carreras", "carrera", "eventos", "evento",
                "pruebas deportivas", "eventos deportivos", "calendario deportivo"));
        return !genericos.contains(lower);
    }

    private static String normalizarTexto(String texto) {
        if (texto == null) return "";
        String normalizado = java.text.Normalizer.normalize(texto, java.text.Normalizer.Form.NFD);
        return normalizado.replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static String detectarMunicipio(String texto) {
        if (texto == null) return "Región de Murcia";
        String normalizado = " " + normalizarTexto(texto) + " ";

        LinkedHashMap alias = new LinkedHashMap();
        alias.put("san pedro del pinatar", "San Pedro del Pinatar");
        alias.put("caravaca de la cruz", "Caravaca de la Cruz");
        alias.put("las torres de cotillas", "Las Torres de Cotillas");
        alias.put("alhama de murcia", "Alhama de Murcia");
        alias.put("molina de segura", "Molina de Segura");
        alias.put("puerto lumbreras", "Puerto Lumbreras");
        alias.put("torre pacheco", "Torre-Pacheco");
        alias.put("los alcazares", "Los Alcázares");
        alias.put("fuente alamo", "Fuente Álamo");
        alias.put("villanueva del rio segura", "Villanueva del Río Segura");
        alias.put("aguilas", "Águilas");
        alias.put("calabardina", "Águilas");
        alias.put("los arejos", "Águilas");
        alias.put("cuesta de gos", "Águilas");
        alias.put("cope", "Águilas");
        alias.put("mazarron", "Mazarrón");
        alias.put("la union", "La Unión");
        alias.put("cehegin", "Cehegín");
        alias.put("abaran", "Abarán");
        alias.put("portman", "Portmán");
        alias.put("cabo de palos", "Cartagena");
        alias.put("la manga", "Cartagena");
        alias.put("el algar", "Cartagena");
        alias.put("pozo estrecho", "Cartagena");
        alias.put("roldan", "Torre-Pacheco");
        alias.put("sucina", "Murcia");
        alias.put("la alberca", "Murcia");
        alias.put("sangonera", "Murcia");
        alias.put("el palmar", "Murcia");
        alias.put("lorca", "Lorca");
        alias.put("cartagena", "Cartagena");
        alias.put("murcia", "Murcia");
        alias.put("alcantarilla", "Alcantarilla");
        alias.put("cieza", "Cieza");
        alias.put("yecla", "Yecla");
        alias.put("jumilla", "Jumilla");
        alias.put("totana", "Totana");
        alias.put("san javier", "San Javier");
        alias.put("archena", "Archena");
        alias.put("mula", "Mula");
        alias.put("santomera", "Santomera");
        alias.put("ceuti", "Ceutí");
        alias.put("bullas", "Bullas");
        alias.put("beniel", "Beniel");
        alias.put("calasparra", "Calasparra");
        alias.put("fortuna", "Fortuna");
        alias.put("moratalla", "Moratalla");
        alias.put("blanca", "Blanca");
        alias.put("librilla", "Librilla");
        alias.put("pliego", "Pliego");
        alias.put("ricote", "Ricote");
        alias.put("ojos", "Ojós");
        alias.put("ulea", "Ulea");
        alias.put("alguazas", "Alguazas");
        alias.put("lorqui", "Lorquí");
        alias.put("abanilla", "Abanilla");
        alias.put("albudeite", "Albudeite");
        alias.put("aledo", "Aledo");
        alias.put("campos del rio", "Campos del Río");

        List claves = new ArrayList(alias.keySet());
        claves.sort((a, b) -> ((String) b).length() - ((String) a).length());
        for (Object obj : claves) {
            String clave = (String) obj;
            if (normalizado.contains(" " + clave + " ")) return (String) alias.get(clave);
        }
        return "Región de Murcia";
    }

    private static String detectarModalidad(String titulo, String defecto) {
        String lower = titulo.toLowerCase();
        if (lower.contains("triatl")) return "Triatlón";
        if (lower.contains("duatl")) return "Duatlón";
        if (lower.contains("acuatl")) return "Acuatlón";
        if (lower.contains("trail") || lower.contains("montaña") || lower.contains("cxm")) return "Trail";
        if (lower.contains("natación") || lower.contains("natacion") || lower.contains("travesía") || lower.contains("travesia")) return "Natación";
        if (lower.contains("atletismo") || lower.contains("pista")) return "Atletismo";
        return defecto;
    }
}