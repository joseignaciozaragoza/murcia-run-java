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
            "politica de cookies", "home", "login", "registro", "más información", "mas informacion",
            "terminos y condiciones", "términos y condiciones", "terms and conditions", "terms conditions",
            "our sport is hyrox", "ours sport is hyrox", "hyrox is our sport", "official hyrox partner",
            "rulebook", "rulebooks", "reglas oficiales", "bases legales",
            "our sport is hyrox", "ours sport is hyrox", "hyrox is our sport", "official hyrox partner",
            "the home of hyrox", "find your next event", "discover our events", "book now", "buy tickets",
            "ver todos los eventos", "más eventos", "mas eventos"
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
            // Diagnóstico explícito de las ciudades detectadas en cada sincronización.
            LinkedHashMap<String, Integer> resumenCiudades = new LinkedHashMap<>();
            for (Object obj : carreras) {
                HashMap evento = (HashMap) obj;
                String ciudad = String.valueOf(evento.getOrDefault("municipio", "Ciudad por confirmar"));
                resumenCiudades.put(ciudad, resumenCiudades.getOrDefault(ciudad, 0) + 1);
                if (ciudad.equals("Región de Murcia")) {
                    System.out.println("CIUDAD_SIN_IDENTIFICAR -> " + evento.get("nombre")
                            + " | fuente=" + evento.get("fuente")
                            + " | fecha=" + evento.get("fecha")
                            + " | url=" + evento.get("url_inscripcion"));
                }
                if (normalizarTexto(String.valueOf(evento.get("nombre"))).contains("campo a traves")) {
                    System.out.println("CAMPO_A_TRAVES -> " + evento.get("nombre") + " | ciudad=" + ciudad
                            + " | cartel=" + (evento.get("imagen") != null));
                }
            }
            System.out.println("CIUDADES_DETECTADAS -> " + resumenCiudades);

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

            // Limpia de Firestore fichas antiguas que nunca fueron competiciones (botones, legales o publicidad).
            WriteBatch limpieza = db.batch();
            int eliminados = 0;
            for (QueryDocumentSnapshot existente : db.collection("carreras").get().get().getDocuments()) {
                Object nombreAntiguo = existente.get("nombre");
                if (!(nombreAntiguo instanceof String) || !esTituloValido((String) nombreAntiguo)) {
                    limpieza.delete(existente.getReference());
                    eliminados++;
                    if (eliminados % 400 == 0) { limpieza.commit().get(); limpieza = db.batch(); }
                }
            }
            if (eliminados % 400 != 0) limpieza.commit().get();
            System.out.println("Proceso finalizado. Eventos sincronizados: " + guardados
                    + ". Fichas basura eliminadas: " + eliminados + ".");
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
        HashMap nombresVistos = new HashMap();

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

        // 4. Atletismo federado: FAMU publica un calendario de competiciones y enlaces de ficha/inscripción.
        rastrearPortal(mapaUnico, nombresVistos, "https://www.famu.es/", "FAMU", "Asfalto",
                new String[]{"alcanzatumeta.es/", "/competicion/", "/evento/"}, false);
        rastrearPortal(mapaUnico, nombresVistos, "https://www.famu.es/calendario-y-resultados/", "FAMU", "Asfalto",
                new String[]{"alcanzatumeta.es/", "/competicion/", "/evento/"}, false);

        // 5. Triatlón y duatlón regional: calendario oficial FTRM 2027.
        rastrearCalendarioFTRM(mapaUnico, nombresVistos);

        // 6. Natación en aguas abiertas: calendario oficial FNRM.
        rastrearCalendarioFNRM(mapaUnico, nombresVistos);

        // 6. Carreras por montaña: calendario oficial FMRM.
        rastrearCalendarioFMRM(mapaUnico, nombresVistos);

        // 7. Ciclismo regional: noticias y calendarios publicados por FCRM.
        rastrearPortal(mapaUnico, nombresVistos, "https://www.murciaciclismo.com/", "FCRM", "Ciclismo",
                new String[]{"memorial", "vuelta", "trofeo", "copa", "escalada", "challenge", "btt", "xco", "ciclocross"}, false);

        // 8. Plataformas de inscripción multideporte.
        rastrearRockTheSport(mapaUnico, nombresVistos);

        // 9. CrossFit, crosstraining y carreras híbridas anunciadas en Murcia.
        rastrearFitnessMurcia(mapaUnico, nombresVistos);

        // 10. HYROX oficial en España (calendario del organizador).
        rastrearPortal(mapaUnico, nombresVistos, "https://hyrox.es/eventos/", "HYROX España", "HYROX",
                new String[]{"hyrox"}, true);

        return new ArrayList(mapaUnico.values());
    }

    private static void rastrearFitnessMurcia(LinkedHashMap mapaUnico, HashMap nombresVistos) {
        String url = "https://www.streetwodzone.com/calendario/murcia";
        LocalDate hoy = LocalDate.now(ZoneId.of("Europe/Madrid"));
        int antes = mapaUnico.size();
        try {
            Document doc = Jsoup.connect(url).userAgent("Mozilla/5.0 (compatible; MurciaRun/1.0)")
                    .timeout(20000).get();
            for (Element a : doc.select("a[href]")) {
                String href = a.attr("abs:href");
                if (!href.startsWith("http") || href.equals(url) || href.contains("#")) continue;
                Element contenedor = obtenerContenedorFicha(a);
                String contexto = (contenedor != null ? contenedor.text() : a.text()).replaceAll("\\s+", " ").trim();
                String normal = normalizarTexto(contexto + " " + href);
                if (!(normal.contains("crossfit") || normal.contains("crosstraining") || normal.contains("throwdown")
                        || normal.contains("hyrox") || normal.contains("hybrid") || normal.contains("hibrida")
                        || normal.contains("wod") || normal.contains("fitness race"))) continue;
                String titulo = limpiarTituloCarrera(extraerTituloReal(a, contenedor, a.text()));
                if (!esTituloValido(titulo) || esTituloPocoDescriptivo(titulo)) {
                    String tituloDetalle = obtenerTituloDetalle(href);
                    if (esTituloValido(tituloDetalle)) titulo = limpiarTituloCarrera(tituloDetalle);
                }
                if (!esTituloValido(titulo)) continue;
                LocalDate fecha = parsearFecha(contexto, hoy);
                if (fecha == null) fecha = parsearFecha(obtenerTextoDetalle(href), hoy);
                if (fecha == null || fecha.isBefore(hoy)) continue;
                String modalidad = detectarModalidad(titulo + " " + contexto, "CrossFit");
                String municipio = detectarMunicipioFicha(contenedor);
                if (municipio.equals("Región de Murcia")) municipio = obtenerMunicipioDetalle(href);
                String imagen = extraerImagenEvento(contenedor);
                if (imagen == null) imagen = obtenerImagenDetalle(href);
                registrarCarrera(mapaUnico, nombresVistos, titulo, href, "StreetWOD", municipio, fecha, modalidad, imagen);
            }
            System.out.println("OK -> StreetWOD añadió " + (mapaUnico.size() - antes) + " pruebas CrossFit/híbridas de Murcia.");
        } catch (Exception e) { System.out.println("Aviso StreetWOD: " + e.getMessage()); }
    }

    private static String obtenerTituloDetalle(String url) {
        try {
            Document doc = Jsoup.connect(url).userAgent("Mozilla/5.0 (compatible; MurciaRun/1.0)").timeout(10000).get();
            Element og = doc.selectFirst("meta[property=og:title], meta[name=twitter:title]");
            if (og != null && !og.attr("content").trim().isEmpty()) {
                String candidate = og.attr("content").replaceAll("\\s*[|·–-]\\s*[^|·–-]{2,50}$", "").trim();
                if (esTituloValido(candidate) && !esTituloPocoDescriptivo(candidate)) return candidate;
            }
            Element h1 = doc.selectFirst("h1");
            if (h1 != null && esTituloValido(h1.text()) && !esTituloPocoDescriptivo(h1.text())) return h1.text().trim();
            return "";
        } catch (Exception e) { return ""; }
    }

    private static boolean esTituloPocoDescriptivo(String titulo) {
        String n = normalizarTexto(titulo);
        return n.matches("(hibrida|hibrido|hybrid|fitness race|crossfit|hyrox|hyroxx)\\s*(\\d{1,2}\\s*(ene|feb|mar|abr|may|jun|jul|ago|sep|oct|nov|dic).*)?")
                || n.matches("(evento|prueba|competicion)\\s*\\d*");
    }

    private static String obtenerImagenDetalle(String url) {
        try {
            Document doc = Jsoup.connect(url).userAgent("Mozilla/5.0 (compatible; MurciaRun/1.0)")
                    .timeout(9000).get();
            Element og = doc.selectFirst("meta[property=og:image], meta[name=twitter:image]");
            if (og != null) {
                String image = og.attr("content");
                if (image.startsWith("https://") || image.startsWith("http://")) return image;
            }
            return extraerImagenEvento(doc.body());
        } catch (Exception e) { return null; }
    }

    private static String extraerImagenEvento(Element contenedor) {
        if (contenedor == null) return null;
        for (Element img : contenedor.select("img")) {
            String src = img.hasAttr("abs:src") ? img.attr("abs:src") : "";
            if (src.isEmpty()) src = img.attr("data-src");
            if (src.isEmpty()) src = img.attr("data-lazy-src");
            String lower = src.toLowerCase(Locale.ROOT);
            if ((src.startsWith("https://") || src.startsWith("http://"))
                    && !lower.contains("logo") && !lower.contains("avatar")
                    && !lower.contains("icon") && !lower.endsWith(".svg")) {
                return src;
            }
        }
        return null;
    }

    private static void rastrearCalendarioFTRM(LinkedHashMap mapaUnico, HashMap nombresVistos) {
        String url = "https://trimurcia.es/calendario-2027";
        LocalDate hoy = LocalDate.now(ZoneId.of("Europe/Madrid"));
        int antes = mapaUnico.size();
        try {
            Document doc = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (compatible; MurciaRun/1.0)")
                    .timeout(18000)
                    .get();

            int anioCalendario = detectarAnioCalendario(url + " " + doc.text(), hoy.getYear());
            String mesActual = null;
            int duatlonesFtrm = 0;
            HashSet<String> nombresFtrm = new HashSet<>();
            for (Element fila : doc.select("tr")) {
                List<Element> celdas = fila.select("td");
                if (celdas.size() < 6) continue;

                String mesTexto = normalizarTexto(celdas.get(0).text()).replace(" ", "");
                if (MESES.containsKey(mesTexto)) mesActual = mesTexto;
                if (mesActual == null) continue;
                int mes = (Integer) MESES.get(mesActual);

                Matcher diaMatcher = Pattern.compile("\\d{1,2}").matcher(celdas.get(1).text());
                if (!diaMatcher.find()) continue;
                int dia = Integer.parseInt(diaMatcher.group());
                LocalDate fecha;
                try { fecha = LocalDate.of(anioCalendario, mes, dia); }
                catch (Exception fechaInvalida) { continue; }
                if (fecha.isBefore(hoy)) continue;

                String nombre = limpiarTituloCarrera(celdas.get(2).text());
                if (!esTituloValido(nombre)) continue;

                String municipioTexto = celdas.get(5).text().trim();
                String municipio = detectarMunicipio(municipioTexto);
                // Orihuela pertenece a Alicante; no se incorpora al calendario regional.
                if (normalizarTexto(municipioTexto).contains("orihuela")) continue;
                if (municipio.equals("Región de Murcia")) continue;

                String tipo = normalizarTexto(celdas.get(3).text());
                String modalidad = tipo.contains("acuatlon") ? "Acuatlón"
                        : tipo.contains("duatlon") ? "Duatlón" : "Triatlón";

                // Algunas filas no tienen enlace propio. Usar una URL estable y única por evento
                // evita que todas colisionen en el mismo documento de Firestore.
                Element enlace = fila.select("a[href]").first();
                String baseDestino = enlace != null ? enlace.attr("abs:href") : url;
                String claveEvento = normalizarTexto(nombre).replace(" ", "-") + "-"
                        + fecha.toString() + "-" + normalizarTexto(municipio).replace(" ", "-");
                String destino = baseDestino + (baseDestino.contains("#") ? "-" : "#") + claveEvento;

                // Hay pruebas de menores con el mismo nombre en distintas sedes.
                String claveNombre = normalizarTexto(nombre);
                if (nombresFtrm.contains(claveNombre)) nombre = nombre + " - " + municipio;
                nombresFtrm.add(claveNombre);

                registrarCarrera(mapaUnico, nombresVistos, nombre, destino, "FTRM",
                        municipio, fecha, modalidad, extraerImagenEvento(fila));
                if (modalidad.equals("Duatlón")) duatlonesFtrm++;
            }
            System.out.println("OK -> FTRM añadió " + (mapaUnico.size() - antes) + " pruebas futuras; duatlones incorporados: " + duatlonesFtrm + ".");
        } catch (Exception e) {
            System.out.println("Aviso FTRM: " + e.getMessage());
        }
    }

    private static void rastrearCalendarioFNRM(LinkedHashMap mapaUnico, HashMap nombresVistos) {
        String url = "https://fnrm.es/aguas-abiertas-competiciones/";
        LocalDate hoy = LocalDate.now(ZoneId.of("Europe/Madrid"));
        int antes = mapaUnico.size();
        try {
            Document doc = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (compatible; MurciaRun/1.0)")
                    .timeout(18000)
                    .get();

            for (Element fila : doc.select("tr")) {
                List<Element> celdas = fila.select("td");
                if (celdas.size() < 3) continue;

                String nombre = limpiarTituloCarrera(celdas.get(0).text());
                if (!esTituloValido(nombre)) continue;

                LocalDate fecha = parsearFecha(celdas.get(1).text(), hoy);
                if (fecha == null || fecha.isBefore(hoy)) continue;

                String municipio = detectarMunicipio(celdas.get(2).text());
                Element enlace = fila.select("a[href]").first();
                String destino = enlace != null ? enlace.attr("abs:href")
                        : url + "#evento-" + normalizarTexto(nombre).replace(" ", "-")
                                + "-" + fecha.toString() + "-" + normalizarTexto(municipio).replace(" ", "-");
                String imagen = extraerImagenEvento(fila);

                registrarCarrera(mapaUnico, nombresVistos, nombre, destino, "FNRM",
                        municipio, fecha, "Natación", imagen);
            }
            System.out.println("OK -> FNRM añadió " + (mapaUnico.size() - antes) + " travesías futuras.");
        } catch (Exception e) {
            System.out.println("Aviso FNRM: " + e.getMessage());
        }
    }

    private static void rastrearCalendarioFMRM(LinkedHashMap mapaUnico, HashMap nombresVistos) {
        String url = "https://www.fmrm.net/competiciones/competiciones-oficiales-de-carreras-por-montana/toda-la-actualidad/2288-calendario-cxm-2027-nueve-citas-con-las-carreras-por-montana-en-la-region-de-murcia";
        LocalDate hoy = LocalDate.now(ZoneId.of("Europe/Madrid"));
        int antes = mapaUnico.size();
        try {
            Document doc = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (compatible; MurciaRun/1.0)")
                    .timeout(18000)
                    .get();
            int anioCalendario = detectarAnioCalendario(url + " " + doc.text(), hoy.getYear());
            Pattern patron = Pattern.compile("(?i)\\b(\\d{1,2})\\s+de\\s+(enero|febrero|marzo|abril|mayo|junio|julio|agosto|septiembre|octubre|noviembre|diciembre)\\s*[·•\\-:]\\s*([^.;]{4,100})");
            // Mantener cada bloque por separado para asociar el enlace y el cartel correctos.
            LinkedHashMap<String, Element> fragmentos = new LinkedHashMap<>();
            for (Element item : doc.select("article p, .item-page p, .entry-content p, li, tr")) {
                String linea = item.text().trim();
                if (!linea.isEmpty()) fragmentos.putIfAbsent(linea, item);
            }
            if (fragmentos.isEmpty() && doc.body() != null) fragmentos.put(doc.body().text(), doc.body());

            for (Map.Entry<String, Element> fragmento : fragmentos.entrySet()) {
                String linea = fragmento.getKey();
                Element bloque = fragmento.getValue();
                Matcher matcher = patron.matcher(linea);
                while (matcher.find()) {
                    try {
                        int dia = Integer.parseInt(matcher.group(1));
                        int mes = (Integer) MESES.get(matcher.group(2).toLowerCase(Locale.ROOT));
                        LocalDate fecha = LocalDate.of(anioCalendario, mes, dia);
                        if (fecha.isBefore(hoy)) continue;
                        String nombre = matcher.group(3).trim();
                        int dosPuntos = nombre.indexOf(':');
                        if (dosPuntos > 0) nombre = nombre.substring(0, dosPuntos).trim();
                        nombre = limpiarTituloCarrera(nombre);
                        if (!esTituloValido(nombre)) continue;

                        Element enlaceEvento = null;
                        String nombreNormalizado = normalizarTexto(nombre);
                        for (Element enlace : bloque.select("a[href]")) {
                            if (normalizarTexto(enlace.text()).contains(nombreNormalizado)) {
                                enlaceEvento = enlace;
                                break;
                            }
                        }
                        String destino = enlaceEvento != null ? enlaceEvento.attr("abs:href") : "";
                        if (destino.isEmpty() || destino.equals(url)) {
                            destino = url + "#evento-" + nombreNormalizado.replace(" ", "-")
                                    + "-" + fecha.toString() + "-" + normalizarTexto(municipio).replace(" ", "-");
                        }
                        String imagen = extraerImagenEvento(bloque);
                        if (imagen == null && enlaceEvento != null) imagen = obtenerImagenDetalle(destino);

                        String municipio = detectarMunicipioFicha(bloque);
                        if (municipio.equals("Región de Murcia") && !destino.equals(url)) {
                            municipio = obtenerMunicipioDetalle(destino);
                        }
                        registrarCarrera(mapaUnico, nombresVistos, nombre, destino, "FMRM",
                                municipio, fecha, "Trail", imagen);
                    } catch (Exception ignored) { }
                }
            }
            System.out.println("OK -> FMRM añadió " + (mapaUnico.size() - antes) + " carreras por montaña futuras.");
        } catch (Exception e) {
            System.out.println("Aviso FMRM: " + e.getMessage());
        }
    }

    private static void rastrearRockTheSport(LinkedHashMap mapaUnico, HashMap nombresVistos) {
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
                                       HashMap nombresVistos,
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
                    hrefLower.contains("/aviso-legal") || hrefLower.contains("/terminos") || hrefLower.contains("/terms") ||
                    hrefLower.contains("rulebook") || hrefLower.contains("rulebooks") || hrefLower.contains("/login") ||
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
                if (!esTituloValido(titulo) || esTituloPocoDescriptivo(titulo)) {
                    String tituloDetalle = obtenerTituloDetalle(href);
                    if (esTituloValido(tituloDetalle)) titulo = limpiarTituloCarrera(tituloDetalle);
                }
                if (!esTituloValido(titulo)) continue;

                if (titulo.contains("2024") || titulo.contains("2025")) continue;

                String contextoBusqueda = titulo + " " + textoCompleto;
                // La ubicación solo se obtiene de campos de sede/localidad o de la ficha oficial.
                // Nunca se deduce buscando nombres de municipios en el título o en la descripción:
                // eso confundía menciones y sedes de otros eventos.
                String municipio = detectarMunicipioFicha(contenedor);
                LocalDate fechaDetectada = parsearFecha(contextoBusqueda, hoy);

                if ((fechaDetectada == null || municipio.equals("Región de Murcia")) && detallesConsultados < 80) {
                    String textoDetalle = obtenerTextoDetalle(href);
                    if (!textoDetalle.isEmpty()) {
                        detallesConsultados++;
                        if (fechaDetectada == null) fechaDetectada = parsearFecha(textoDetalle, hoy);
                    }
                    if (municipio.equals("Región de Murcia")) municipio = obtenerMunicipioDetalle(href);
                }

                // HYROX: no convertir eslóganes, páginas corporativas o enlaces de marca en competiciones.
                if (fuente.equals("HYROX España") &&
                        (!normalizarTexto(titulo).contains("hyrox") || fechaDetectada == null || municipio.equals("Región de Murcia"))) continue;

                if (exigirMunicipioMurcia && municipio.equals("Región de Murcia") && !contextoBusqueda.toLowerCase().contains("murcia")) {
                    continue;
                }

                if (fechaDetectada != null && fechaDetectada.isBefore(hoy)) {
                    continue;
                }

                String modalidad = detectarModalidad(titulo + " " + textoCompleto, modalidadPorDefecto);
                String imagen = extraerImagenEvento(contenedor);
                // Si el bloque del calendario no lleva cartel, consulta metadatos Open Graph de la ficha.
                if (imagen == null && detallesConsultados < 45) {
                    imagen = obtenerImagenDetalle(href);
                    detallesConsultados++;
                }
                registrarCarrera(mapaUnico, nombresVistos, titulo, href, fuente, municipio, fechaDetectada, modalidad, imagen);
            }
            System.out.println("OK -> " + fuente + " (" + urlPortal + ") -> " + mapaUnico.size() + " acumuladas.");
        } catch (Exception e) {
            System.out.println("Aviso " + fuente + ": " + e.getMessage());
        }
    }

    private static void registrarCarrera(LinkedHashMap mapaUnico,
                                         HashMap nombresVistos,
                                         String titulo,
                                         String href,
                                         String fuente,
                                         String municipio,
                                         LocalDate fechaDetectada,
                                         String modalidad) {
        registrarCarrera(mapaUnico, nombresVistos, titulo, href, fuente, municipio, fechaDetectada, modalidad, null);
    }

    private static void registrarCarrera(LinkedHashMap mapaUnico,
                                         HashMap nombresVistos,
                                         String titulo,
                                         String href,
                                         String fuente,
                                         String municipio,
                                         LocalDate fechaDetectada,
                                         String modalidad,
                                         String imagen) {
        municipio = corregirMunicipioEvento(titulo, municipio);
        if (mapaUnico.containsKey(href)) {
            // Si dos calendarios publican el mismo enlace, conservar la ficha y completar ciudad/cartel
            // cuando la segunda fuente aporta información más precisa.
            HashMap anterior = (HashMap) mapaUnico.get(href);
            if (municipio != null && !municipio.equals("Región de Murcia")) {
                anterior.put("municipio", municipio);
                anterior.put("ciudad", municipio);
                anterior.put("lugar", municipio);
            }
            if ((anterior.get("imagen") == null || String.valueOf(anterior.get("imagen")).isEmpty())
                    && imagen != null && (imagen.startsWith("https://") || imagen.startsWith("http://"))) {
                anterior.put("imagen", imagen);
            }
            if (fechaDetectada != null) {
                anterior.put("fecha", fechaDetectada.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
                anterior.put("orden", fechaDetectada.toEpochDay());
            }
            return;
        }

        // Deduplicar por nombre + fecha + municipio. El nombre por sí solo no identifica
        // una prueba: puede repetirse en distintas ediciones, localidades o disciplinas.
        String claveNombre = normalizarTexto(titulo).replaceAll("[^a-z0-9]", "");
        String claveFecha = fechaDetectada != null ? fechaDetectada.toString() : "sin-fecha";
        String claveMunicipio = normalizarTexto(municipio).replaceAll("[^a-z0-9]", "");
        // La modalidad forma parte de la identidad: una carrera, un duatlón y una
        // prueba de natación pueden compartir nombre, fecha y municipio sin ser duplicados.
        String claveModalidad = normalizarTexto(modalidad).replaceAll("[^a-z0-9]", "");
        String claveEvento = claveNombre + "|" + claveFecha + "|" + claveMunicipio + "|" + claveModalidad;
        HashMap eventoPrevio = (HashMap) nombresVistos.get(claveEvento);
        if (eventoPrevio != null) {
            // Si otra fuente aporta el cartel o una sede más precisa, completar la ficha existente.
            if ((eventoPrevio.get("imagen") == null || String.valueOf(eventoPrevio.get("imagen")).isEmpty())
                    && imagen != null && (imagen.startsWith("https://") || imagen.startsWith("http://"))) {
                eventoPrevio.put("imagen", imagen);
            }
            if ((eventoPrevio.get("municipio") == null || "Región de Murcia".equals(eventoPrevio.get("municipio")))
                    && municipio != null && !"Región de Murcia".equals(municipio)) {
                eventoPrevio.put("municipio", municipio);
                eventoPrevio.put("ciudad", municipio);
                eventoPrevio.put("lugar", municipio);
            }
            return;
        }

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
        c.put("ciudad", municipio.equals("Región de Murcia") ? "" : municipio);
        String lugarVisible = municipio.equals("Región de Murcia") ? "Lugar por confirmar" : municipio;
        if (normalizarTexto(titulo).equals("control absoluto y control pruebas combinadas")) {
            // FAMU/Alcanza Tu Meta publican expresamente la sede como "A designar".
            lugarVisible = "Sede pendiente de asignación por FAMU";
        }
        c.put("lugar", lugarVisible);
        c.put("fecha", fechaFormateada);
        c.put("orden", ordenTimestamp);
        c.put("modalidad", modalidad);
        if (imagen != null && (imagen.startsWith("https://") || imagen.startsWith("http://"))) {
            c.put("imagen", imagen);
        }
        c.put("actualizado_el", new Date().toString());
        nombresVistos.put(claveEvento, c);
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

    private static int detectarAnioCalendario(String texto, int defecto) {
        Matcher matcher = Pattern.compile("\\b(20\\d{2})\\b").matcher(texto == null ? "" : texto);
        while (matcher.find()) {
            int anio = Integer.parseInt(matcher.group(1));
            if (anio >= defecto) return anio;
        }
        return defecto;
    }

    private static LocalDate parsearFecha(String texto, LocalDate hoy) {
        if (texto == null) return null;

        // Formatos de las fichas FAMU: 15NOV'26, 5/6SEP'26, etc.
        Matcher compacta = Pattern.compile("(?i)\\b(\\d{1,2})(?:/\\d{1,2})?\\s*(ene|feb|mar|abr|may|jun|jul|ago|sep|sept|oct|nov|dic)(?:[´’'\\s]*(20\\d{2}|\\d{2}))?\\b").matcher(texto);
        while (compacta.find()) {
            try {
                int dia = Integer.parseInt(compacta.group(1));
                String mesTexto = compacta.group(2).toLowerCase(Locale.ROOT);
                int mes = (Integer) MESES.get(mesTexto);
                String anioTexto = compacta.group(3);
                int anio = anioTexto == null ? hoy.getYear() : Integer.parseInt(anioTexto);
                if (anio < 100) anio += 2000;
                if (anioTexto == null && mes < hoy.getMonthValue()) anio++;
                return LocalDate.of(anio, mes, dia);
            } catch (Exception ignored) { }
        }

        Matcher rango = Pattern.compile("\\b(\\d{1,2})\\s*[-–]\\s*(\\d{1,2})[./](\\d{1,2})[./](20\\d{2}|\\d{2})\\b").matcher(texto);
        while (rango.find()) {
            try {
                int anio = Integer.parseInt(rango.group(4));
                if (anio < 100) anio += 2000;
                int diaInicio = Integer.parseInt(rango.group(1));
                int diaFin = Integer.parseInt(rango.group(2));
                int mes = Integer.parseInt(rango.group(3));
                LocalDate inicio = LocalDate.of(anio, mes, diaInicio);
                LocalDate fin = LocalDate.of(anio, mes, diaFin);
                return inicio.isBefore(hoy) && !fin.isBefore(hoy) ? fin : inicio;
            } catch (Exception ignored) { }
        }

        Matcher m1 = Pattern.compile("\\b(\\d{1,2})[./\\-](\\d{1,2})[./\\-](20\\d{2}|\\d{2})\\b").matcher(texto);
        while (m1.find()) {
            try {
                int anio = Integer.parseInt(m1.group(3));
                if (anio < 100) anio += 2000;
                return LocalDate.of(anio, Integer.parseInt(m1.group(2)), Integer.parseInt(m1.group(1)));
            } catch (Exception ignored) { }
        }

        Matcher m2 = Pattern.compile("\\b(\\d{1,2})\\s+(?:de\\s+)?([a-zA-Záéíóú]+)(?:\\s+(?:de\\s+)?(20\\d{2}))?\\b", Pattern.CASE_INSENSITIVE).matcher(texto);
        while (m2.find()) {
            try {
                String mesStr = normalizarTexto(m2.group(2)).replace(" ", "");
                if (MESES.containsKey(mesStr)) {
                    int mes = (Integer) MESES.get(mesStr);
                    int anio = m2.group(3) != null ? Integer.parseInt(m2.group(3)) : hoy.getYear();
                    if (m2.group(3) == null && mes < hoy.getMonthValue()) anio++;
                    return LocalDate.of(anio, mes, Integer.parseInt(m2.group(1)));
                }
            } catch (Exception ignored) { }
        }
        return null;
    }

    private static Element obtenerContenedorFicha(Element a) {
        Element actual = a.parent();
        Element mejorCandidato = a.parent();
        for (int i = 0; i < 8 && actual != null; i++) {
            String tag = actual.tagName();
            String clase = actual.className().toLowerCase(Locale.ROOT);
            String texto = actual.text().trim();
            int titulos = actual.select("h1, h2, h3, h4, h5, .titulo, .title, .event-title, .entry-title, .elementor-heading-title").size();

            if (tag.equals("tr") || tag.equals("article") || tag.equals("li") ||
                clase.matches(".*(card|event|carrera|item|prueba|row|box).*")) {
                return actual;
            }

            // FAMU utiliza contenedores WordPress/Elementor: un bloque corto con un solo
            // encabezado suele corresponder a la ficha que contiene el enlace de reglamento.
            if (titulos == 1 && texto.length() <= 900) {
                mejorCandidato = actual;
            }
            actual = actual.parent();
        }
        return mejorCandidato;
    }

    private static String extraerTituloReal(Element a, Element contenedor, String textoEnlace) {
        // Priorizar el encabezado de la ficha frente al texto del botón/enlace.
        if (contenedor != null) {
            for (Element heading : contenedor.select("h1, h2, h3, h4, h5, .titulo, .title, .event-title, .entry-title, .elementor-heading-title, td:first-child")) {
                String candidate = heading.text().trim();
                if (esTituloValido(candidate) && !esTituloPocoDescriptivo(candidate)) return candidate;
            }
        }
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
            for (Element heading : contenedor.select("h1, h2, h3, h4, h5, .titulo, .title, .event-title, .entry-title, .elementor-heading-title, strong, td:first-child")) {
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
        if (limpio.length() < 6 || limpio.length() > 180 || esTituloPocoDescriptivo(limpio)) return false;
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

    // Solo acepta campos HTML que representan explícitamente la sede o localidad.
    // No analiza el texto completo de la tarjeta: puede contener nombres de otras ciudades.
    private static String detectarMunicipioFicha(Element ficha) {
        if (ficha == null) return "Región de Murcia";
        for (Element e : ficha.select("[itemprop=addressLocality], .event-location, .event-venue, .venue, .location, .place, [class*=location], [class*=venue]")) {
            String candidate = e.text().trim();
            if (candidate.isEmpty()) continue;
            String municipio = detectarMunicipio(candidate);
            if (!municipio.equals("Región de Murcia")) return municipio;
        }
        Matcher label = Pattern.compile("(?i)(?:lugar|localidad|municipio|sede|ubicaci[oó]n)\\s*[:\\-]\\s*([^|•;]{3,100})").matcher(ficha.text());
        while (label.find()) {
            String municipio = detectarMunicipio(label.group(1));
            if (!municipio.equals("Región de Murcia")) return municipio;
        }
        return "Región de Murcia";
    }

    // Correcciones respaldadas por la ficha oficial del evento; se aplican en cada sincronización.
    private static String corregirMunicipioEvento(String titulo, String municipio) {
        String nombre = normalizarTexto(titulo);
        if (nombre.contains("sendero azul") && nombre.contains("alamillo")) return "Mazarrón";
        return municipio == null || municipio.trim().isEmpty() ? "Región de Murcia" : municipio;
    }

    // En la ficha oficial se priorizan datos estructurados y campos de ubicación etiquetados.
    private static String obtenerMunicipioDetalle(String url) {
        try {
            Document doc = Jsoup.connect(url).userAgent("Mozilla/5.0 (compatible; MurciaRun/1.0)").timeout(9000).get();
            for (Element e : doc.select("[itemprop=addressLocality], [itemprop=address], [itemprop=location], .event-location, .event-venue, .venue, .location, .place, [class*=location], [class*=venue]")) {
                String municipio = detectarMunicipio(e.text());
                if (!municipio.equals("Región de Murcia")) return municipio;
            }
            for (Element meta : doc.select("meta[property*=location], meta[name*=location]")) {
                String municipio = detectarMunicipio(meta.attr("content"));
                if (!municipio.equals("Región de Murcia")) return municipio;
            }
            String html = doc.html();
            Matcher jsonLd = Pattern.compile("(?i)\"addressLocality\"\\s*:\\s*\"([^\"]+)\"").matcher(html);
            while (jsonLd.find()) {
                String municipio = detectarMunicipio(jsonLd.group(1));
                if (!municipio.equals("Región de Murcia")) return municipio;
            }
            Matcher label = Pattern.compile("(?i)(?:lugar|localidad|municipio|sede|ubicaci[oó]n|ciudad|venue|location)\\s*[:\\-]?\\s*([^<\\n|•;]{2,120})").matcher(html);
            while (label.find()) {
                String municipio = detectarMunicipio(label.group(1).replaceAll("<[^>]+>", " "));
                if (!municipio.equals("Región de Murcia")) return municipio;
            }

            // Último recurso: texto visible del contenido principal, sin menús, cabeceras,
            // pies de página ni bloques de navegación que contaminan la búsqueda de ciudades.
            Document limpio = doc.clone();
            limpio.select("header, nav, footer, aside, script, style, noscript, .site-header, .site-footer, .elementor-location-header, .elementor-location-footer, .menu, .cookie, .cookies").remove();
            Element principal = limpio.selectFirst("main, #main, #content, .site-main, .entry-content, .event-detail, .event-content, article");
            String textoPrincipal = principal != null ? principal.text() : (limpio.body() != null ? limpio.body().text() : "");
            Matcher etiquetaVisible = Pattern.compile("(?i)(?:localidad|municipio|localizaci[oó]n|ubicaci[oó]n|sede|ciudad|lugar(?: de salida| de la prueba| del evento)?|venue|location)\\s*[:\\-]?\\s*([^|•;]{2,140})").matcher(textoPrincipal);
            while (etiquetaVisible.find()) {
                String municipio = detectarMunicipio(etiquetaVisible.group(1));
                if (!municipio.equals("Región de Murcia")) return municipio;
            }
            // No se busca un municipio en todo el contenido: podría aparecer en una noticia,
            // pie de página o referencia a otra prueba. Si no hay un campo de sede fiable,
            // dejamos la localidad pendiente en lugar de inventarla.
        } catch (Exception ignored) { }
        return "Región de Murcia";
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
        alias.put("los alcazares", "Los Alcázares");
        alias.put("garres y lages", "Murcia");
        alias.put("calabardina", "Águilas");
        alias.put("los arejos", "Águilas");
        alias.put("cuesta de gos", "Águilas");
        alias.put("cope", "Águilas");
        alias.put("puerto de mazarron", "Mazarrón");
        alias.put("puerto mazarron", "Mazarrón");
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
        alias.put("santo angel", "Murcia");
        alias.put("guadalupe", "Murcia");
        alias.put("torreguil", "Murcia");
        alias.put("el alamillo", "Mazarrón");

        List claves = new ArrayList(alias.keySet());
        claves.sort((a, b) -> ((String) b).length() - ((String) a).length());
        for (Object obj : claves) {
            String clave = (String) obj;
            // Murcia se deja para el final: en "Lorca, Murcia" es la provincia, no la localidad.
            if (clave.equals("murcia")) continue;
            if (normalizado.contains(" " + clave + " ")) return (String) alias.get(clave);
        }
        if (normalizado.contains(" murcia ") && !normalizado.contains(" region de murcia ")) return "Murcia";
        return "Región de Murcia";
    }

    private static String detectarModalidad(String titulo, String defecto) {
        String lower = normalizarTexto(titulo);
        if (lower.contains("hyrox") || lower.contains("hyroxx")) return "HYROX";
        if (lower.contains("crossfit") || lower.contains("crosstraining") || lower.contains("throwdown") || lower.contains("wod")) return "CrossFit";
        if (lower.contains("hybrid") || lower.contains("hibrida") || lower.contains("hibrido") || lower.contains("fitness race")) return "Híbrida";
        if (lower.contains("triatl")) return "Triatlón";
        if (lower.contains("duatl")) return "Duatlón";
        if (lower.contains("acuatl")) return "Acuatlón";
        if (lower.contains("trail") || lower.contains("montana") || lower.contains("cxm") || lower.contains("carrera por montana")) return "Trail";
        if (lower.contains("natacion") || lower.contains("travesia") || lower.contains("aguas abiertas")) return "Natación";
        if (lower.contains("atletismo") || lower.contains("pista")) return "Atletismo";
        return defecto;
    }
}