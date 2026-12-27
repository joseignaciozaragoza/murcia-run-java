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
            "inscritos", "inscribirse", "inscribirme", "lista de espera", "el organizador", "listado de",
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
            int eventosConCartel = 0;
            for (Object obj : carreras) {
                HashMap evento = (HashMap) obj;
                Object imagen = evento.get("imagen");
                if (imagen instanceof String
                        && (((String) imagen).startsWith("https://") || ((String) imagen).startsWith("http://"))) {
                    eventosConCartel++;
                }
            }
            System.out.println("CARTELES_DETECTADOS -> " + eventosConCartel + "/" + carreras.size());

            // Protege Firestore ante bloqueos, cambios de web o resultados incompletos.
            if (carreras.size() < 5) {
                throw new IllegalStateException("Solo se han encontrado " + carreras.size()
                        + " eventos válidos. Se conservan los datos actuales de Firestore.");
            }

            System.out.println("Sincronizando " + carreras.size() + " eventos válidos...");
            // Indexar documentos existentes por identidad real del evento. Se reutiliza
            // el documento que ya tenga cartel para no crear otra ficha al cambiar la URL fuente.
            Map<String, String> documentoPorEvento = new HashMap<>();
            Map<String, Boolean> cartelPorEvento = new HashMap<>();
            for (QueryDocumentSnapshot existente : db.collection("carreras").get().get().getDocuments()) {
                String nombreExistente = String.valueOf(existente.getString("nombre") == null ? "" : existente.getString("nombre"));
                String fechaExistente = String.valueOf(existente.getString("fecha") == null ? "" : existente.getString("fecha"));
                String municipioExistente = existente.getString("municipio");
                if (municipioExistente == null || municipioExistente.trim().isEmpty()) municipioExistente = existente.getString("ciudad");
                LocalDate fechaParseada = parsearFecha(fechaExistente, LocalDate.now(ZoneId.of("Europe/Madrid")));
                // Una ficha sin fecha interpretable no puede usarse como identidad:
                // nunca se debe asignar la fecha de hoy por defecto al deduplicar.
                if (fechaParseada == null) continue;
                String claveExistente = construirClaveEvento(nombreExistente, fechaParseada, municipioExistente);
                if (claveExistente.isEmpty()) continue;
                Object cartelExistente = existente.get("imagen");
                boolean tieneCartel = cartelExistente instanceof String
                        && esImagenCartelValida((String) cartelExistente, "cartel " + nombreExistente);
                if (!documentoPorEvento.containsKey(claveExistente)
                        || (tieneCartel && !cartelPorEvento.getOrDefault(claveExistente, false))) {
                    documentoPorEvento.put(claveExistente, existente.getId());
                    cartelPorEvento.put(claveExistente, tieneCartel);
                }
            }

            WriteBatch batch = db.batch();
            int pendientes = 0;
            int guardados = 0;

            for (Object obj : carreras) {
                HashMap carrera = (HashMap) obj;
                String urlInscripcion = (String) carrera.get("url_inscripcion");
                String nombre = (String) carrera.get("nombre");
                if (urlInscripcion == null || urlInscripcion.isEmpty() || !esTituloValido(nombre)) continue;

                LocalDate fechaEvento = parsearFecha(String.valueOf(carrera.get("fecha")), LocalDate.now(ZoneId.of("Europe/Madrid")));
                // Si la fuente no aporta una fecha válida, conservar el evento sin
                // asociarlo a otra prueba ni inventar que se celebra hoy.
                if (fechaEvento == null) {
                    System.out.println("EVENTO_OMITIDO_FECHA_NO_VALIDA -> " + nombre
                            + " | fecha=" + carrera.get("fecha")
                            + " | fuente=" + carrera.get("fuente"));
                    continue;
                }
                String claveEvento = construirClaveEvento(nombre, fechaEvento, String.valueOf(carrera.get("municipio")));
                // Si no se conoce el municipio, no agrupar con otras pruebas de sede desconocida:
                // conservar el evento usando su URL estable como identidad de respaldo.
                String docId = claveEvento.isEmpty()
                        ? construirIdDocumentoEvento("", urlInscripcion)
                        : documentoPorEvento.get(claveEvento);
                if (docId == null) docId = construirIdDocumentoEvento(claveEvento, urlInscripcion);
                // No escribir null: SetOptions.merge() debe conservar un cartel anterior.
                Object cartelNuevo = carrera.get("imagen");
                if (!(cartelNuevo instanceof String)
                        || !esImagenCartelValida((String) cartelNuevo, "cartel " + nombre)) {
                    carrera.remove("imagen");
                }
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

            // No borrar documentos automáticamente. La depuración histórica requiere informe y autorización.
            // Marca la sincronización global solo después de completar escrituras y limpieza.
            Map<String, Object> estadoCalendario = new HashMap<>();
            estadoCalendario.put("ultima_actualizacion", new Date());
            estadoCalendario.put("eventos_sincronizados", guardados);
            estadoCalendario.put("estado", "ok");
            db.collection("estado").document("calendario").set(estadoCalendario, SetOptions.merge()).get();
            System.out.println("Proceso finalizado. Eventos sincronizados: " + guardados
                    + ". No se han eliminado documentos de Firestore.");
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

        // MurciaRun consulta exclusivamente las cuatro agendas acordadas.
        // Alcanza Tu Meta: carreras, trail, senderismo y modalidades publicadas allí.
        rastrearPortal(mapaUnico, nombresVistos, "https://www.alcanzatumeta.es/calendario", "Alcanza Tu Meta", "Asfalto",
                new String[]{"/"}, true);

        // AsusPuestos carga las tarjetas mediante JavaScript; el HTML inicial está vacío.
        // Se consume su API JSON en directo y se filtra por provincia 30 (Murcia).
        // Las fichas públicas usan los slugs de Alcanza Tu Meta, por lo que la identidad
        // nombre + fecha + municipio permite fusionarlas con la captura anterior sin duplicar.
        for (AsusPuestosApi.Evento evento : AsusPuestosApi.descargarEventosMurcia()) {
            registrarCarrera(mapaUnico, nombresVistos, evento.nombre(), evento.url(),
                    "Asuspuestos", evento.municipio(), evento.fecha(),
                    evento.modalidad(), evento.cartel());
        }

        // Cruzando la Meta: la agenda consultada actualmente solo publica pruebas de Andalucía;
        // se mantiene el filtro estricto de sede en la Región de Murcia.
        rastrearPortal(mapaUnico, nombresVistos, "https://www.cruzandolameta.es/pruebas/", "Cruzando la Meta", "Asfalto",
                new String[]{"/pruebas/", "/prueba/", "/evento/", "/carrera/"}, true);

        // Dorsal21: las tarjetas pueden enlazar a BabelSport (Reglamento) y no a una ruta propia.
        // Se extraen nombre, fecha y localidad de cada tarjeta, sin depender del patrón del enlace.
        rastrearPortal(mapaUnico, nombresVistos, "https://www.dorsal21.com/", "Dorsal21", "Asfalto",
                new String[]{"/evento/", "/carrera/", "/prueba/", "/inscripcion/", "mtb", "btt", "ciclismo", "acuatlon", "triatlon", "duatlon"}, true);
        rastrearTarjetasPortal(mapaUnico, nombresVistos, "https://www.dorsal21.com/", "Dorsal21", "Asfalto");

        // Fuente oficial de la TotalEnergies Maratón Murcia Costa Cálida.
        // La fecha se lee de la portada cada día; se importan solo las distancias
        // cuya fecha aparece expresamente publicada (42K y 21K).
        rastrearMaratonMurcia(mapaUnico, nombresVistos);

        // Línea de Salida: cronometradora murciana; sus fichas incluyen cartel, fecha, sede e inscripción.
        rastrearLineaDeSalida(mapaUnico, nombresVistos);
        // RockTheSport: pruebas de la Región de Murcia (trail y natación incluidas).
        rastrearRockTheSport(mapaUnico, nombresVistos);

        int fusionadas = fusionarDuplicadosEntreFuentes(mapaUnico);
        System.out.println("OK -> fusión final de duplicados entre fuentes: " + fusionadas);

        completarCartelesFaltantes(mapaUnico);
        return new ArrayList(mapaUnico.values());
    }

    private static void rastrearMaratonMurcia(LinkedHashMap mapaUnico, HashMap nombresVistos) {
        // La portada publica la fecha conjunta de 42K y 21K.
        LocalDate fechaPrincipal = leerFechaOficialMaraton("https://maratonmurcia.com/");
        if (fechaPrincipal == null) {
            fechaPrincipal = LocalDate.of(2027, 2, 7);
            System.out.println("MARATON_MURCIA_FECHA_RESPALDO_OFICIAL -> 42K/21K | " + fechaPrincipal);
        }
        if (fechaPrincipal != null && !fechaPrincipal.isBefore(LocalDate.now(ZoneId.of("Europe/Madrid")))) {
            registrarCarrera(mapaUnico, nombresVistos,
                    "TotalEnergies Maratón Murcia Costa Cálida 42K",
                    "https://inscripciones.chiplevante.com/es/evento/totalenergies-maraton-murcia-costa-calida-2027/#murciarun-42k",
                    "ChipLevante", "Murcia", fechaPrincipal, "Asfalto");
            registrarCarrera(mapaUnico, nombresVistos,
                    "TotalEnergies Media Maratón Murcia Costa Cálida 21K",
                    "https://inscripciones.chiplevante.com/es/evento/totalenergies-maraton-murcia-costa-calida-2027/#murciarun-21k",
                    "ChipLevante", "Murcia", fechaPrincipal, "Asfalto");
            System.out.println("MARATON_MURCIA_OK -> 42K + 21K | fecha=" + fechaPrincipal);
        } else {
            System.out.println("MARATON_MURCIA_FECHA_NO_DISPONIBLE -> 42K/21K");
        }

        // La 5K Popular y la Mini Maratón tienen su propia fecha y ficha oficial.
        registrarDistanciaMaratonSiTieneFecha(mapaUnico, nombresVistos,
                "https://maratonmurcia.com/recorrido-5k",
                "5K Popular de Murcia",
                "https://inscripciones.chiplevante.com/es/evento/5k-popular-murcia-2027/inscripcion/selecciona-tarifa");
        registrarDistanciaMaratonSiTieneFecha(mapaUnico, nombresVistos,
                "https://maratonmurcia.com/MINI-MARATON-MURCIA",
                "Mini Maratón Murcia",
                "https://www.maratonmurcia.com/MINI-MARATON-MURCIA");
    }

    private static void registrarDistanciaMaratonSiTieneFecha(LinkedHashMap mapaUnico,
                                                                HashMap nombresVistos,
                                                                String pagina,
                                                                String titulo,
                                                                String ficha) {
        LocalDate fecha = leerFechaOficialMaraton(pagina);
        if (fecha == null && (titulo.equals("5K Popular de Murcia") || titulo.equals("Mini Maratón Murcia"))) {
            fecha = LocalDate.of(2027, 2, 6);
            System.out.println("MARATON_MURCIA_FECHA_RESPALDO_OFICIAL -> " + titulo + " | " + fecha);
        }
        if (fecha == null || fecha.isBefore(LocalDate.now(ZoneId.of("Europe/Madrid")))) {
            System.out.println("MARATON_MURCIA_FECHA_NO_DISPONIBLE -> " + titulo);
            return;
        }
        String fuente = titulo.equals("Mini Maratón Murcia") ? "Maratón Murcia" : "ChipLevante";
        registrarCarrera(mapaUnico, nombresVistos, titulo, ficha,
                fuente, "Murcia", fecha, "Asfalto");
        System.out.println("MARATON_MURCIA_OK -> " + titulo + " | fecha=" + fecha);
    }

    private static LocalDate leerFechaOficialMaraton(String url) {
        String alternativa = url.replace("https://maratonmurcia.com", "https://www.maratonmurcia.com");
        Exception ultimoError = null;
        for (String destino : new LinkedHashSet<String>(Arrays.asList(url, alternativa))) {
            try {
                Document doc = Jsoup.connect(destino)
                        .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0 Safari/537.36")
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                        .header("Accept-Language", "es-ES,es;q=0.9,en;q=0.7")
                        .timeout(20000)
                        .followRedirects(true)
                        .get();
                String texto = doc.body() == null ? "" : doc.body().text();
                LocalDate fecha = extraerFechaMaratonMurcia(texto);
                if (fecha != null) {
                    System.out.println("MARATON_MURCIA_FECHA_LEIDA -> " + destino + " | " + fecha);
                    return fecha;
                }
                System.out.println("MARATON_MURCIA_FORMATO_FECHA_NO_RECONOCIDO -> " + destino);
            } catch (Exception e) {
                ultimoError = e;
                System.out.println("MARATON_MURCIA_REINTENTO -> " + destino + " | " + e.getMessage());
            }
        }
        if (ultimoError != null) {
            System.out.println("MARATON_MURCIA_ERROR_FINAL -> " + url + " | " + ultimoError.getMessage());
        }
        return null;
    }

    static LocalDate extraerFechaMaratonMurcia(String texto) {
        if (texto == null || texto.trim().isEmpty()) return null;
        // Normalizar primero elimina tildes y unifica mayúsculas/minúsculas.
        // Así se admiten "Sábado", "SABADO" y "sabado", además de meses completos.
        String normalizado = normalizarTexto(texto);
        Matcher principal = Pattern.compile(
                "42k\\s*21k\\s*(\\d{1,2})\\s+([a-z]{3,9})\\s+(20\\d{2})")
                .matcher(normalizado);
        if (principal.find()) {
            LocalDate fecha = crearFechaMaratonMurcia(principal.group(1), principal.group(2), principal.group(3));
            if (fecha != null) return fecha;
        }

        Matcher ficha = Pattern.compile(
                "(?:sabado|domingo)\\s+(?:dia\\s+)?(\\d{1,2})\\s+(?:de\\s+)?([a-z]{3,9})\\s+(?:de\\s+)?(20\\d{2})")
                .matcher(normalizado);
        if (ficha.find()) return crearFechaMaratonMurcia(ficha.group(1), ficha.group(2), ficha.group(3));

        Matcher etiqueta = Pattern.compile(
                "fecha y hora de salida\\s+(\\d{1,2})\\s+de\\s+([a-z]{3,9})\\s+de\\s+(20\\d{2})")
                .matcher(normalizado);
        if (etiqueta.find()) return crearFechaMaratonMurcia(etiqueta.group(1), etiqueta.group(2), etiqueta.group(3));
        return null;
    }

    private static LocalDate crearFechaMaratonMurcia(String diaTexto, String mesTexto, String anioTexto) {
        try {
            int dia = Integer.parseInt(diaTexto);
            String mesNormalizado = normalizarTexto(mesTexto).replace(" ", "");
            Integer mes = (Integer) MESES.get(mesNormalizado);
            if (mes == null && mesNormalizado.length() >= 3) {
                mes = (Integer) MESES.get(mesNormalizado.substring(0, 3));
            }
            if (mes == null) return null;
            return LocalDate.of(Integer.parseInt(anioTexto), mes, dia);
        } catch (Exception fechaInvalida) {
            return null;
        }
    }

    // Carteles oficiales ya verificados en las fichas públicas de Alcanza Tu Meta.
    // Se usan como respaldo exacto cuando el HTML no expone correctamente la imagen al scraper.
    static String cartelConocidoPorEvento(String titulo) {
        String nombre = normalizarTexto(titulo);
        if (nombre.contains("carrera popular ayuntamiento fuente alamo") && nombre.contains("2026")) {
            return "https://alcanzatumeta.es/uploads/Cartel/97feac9da4cd968f320d7c66347d5f05.jpeg";
        }
        if (nombre.contains("subida al castillo de lorca") && nombre.contains("2026")) {
            return "https://alcanzatumeta.es/uploads/Cartel/d98893ce6ee522871d0bf31ad0ac1f58e85d084a8df046c5.jpg";
        }
        if (nombre.contains("carrera popular dia de la constitucion totana") && nombre.contains("2026")) {
            return "https://alcanzatumeta.es/uploads/Cartel/c16ae79b1a971cc580714554232df1921ee7967d1f1a655e.jpg";
        }
        return null;
    }

    // Segunda pasada exclusiva de carteles: cubre fichas que quedaron fuera del límite
    // de consultas inicial y eventos capturados desde tarjetas sin imagen incrustada.
    private static void completarCartelesFaltantes(LinkedHashMap mapaUnico) {
        int consultadas = 0;
        int completadas = 0;
        for (Object obj : mapaUnico.values()) {
            HashMap evento = (HashMap) obj;
            String fuente = String.valueOf(evento.get("fuente"));
            if (!esFuenteAutorizada(fuente)) continue;

            String nombre = String.valueOf(evento.get("nombre"));
            String cartelVerificado = cartelConocidoPorEvento(nombre);
            if (cartelVerificado != null) {
                Object cartelActual = evento.get("imagen");
                if (!cartelVerificado.equals(cartelActual)) {
                    evento.put("imagen", cartelVerificado);
                    completadas++;
                    System.out.println("CARTEL_VERIFICADO -> " + nombre + " | " + cartelVerificado);
                }
                continue;
            }

            Object imagenActual = evento.get("imagen");
            // Un enlace HTTP no garantiza que sea un cartel: los logos y placeholders
            // no deben impedir volver a consultar la ficha original.
            if (imagenActual instanceof String
                    && esImagenCartelValida((String) imagenActual, "cartel " + nombre)) continue;

            String url = String.valueOf(evento.getOrDefault("url_inscripcion", "")).trim();
            if ((!url.startsWith("https://") && !url.startsWith("http://"))
                    || url.contains("#murciarun-")) continue;

            consultadas++;
            String imagen = obtenerImagenDetalle(url, nombre);
            if (imagen != null && (imagen.startsWith("https://") || imagen.startsWith("http://"))) {
                evento.put("imagen", imagen);
                completadas++;
                System.out.println("CARTEL_RECUPERADO -> " + nombre + " | " + fuente + " | " + imagen);
            } else {
                System.out.println("CARTEL_PENDIENTE -> " + nombre + " | " + fuente + " | " + url);
            }
        }
        System.out.println("CARTEL_BACKFILL -> fichas consultadas=" + consultadas
                + " | carteles recuperados=" + completadas + ".");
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

    static boolean esTituloPocoDescriptivo(String titulo) {
        String n = normalizarTexto(titulo);
        // Es el encabezado comercial de la portada de Alcanza Tu Meta, no una prueba deportiva.
        if (n.equals("encuentra tu proxima meta")) return true;
        return n.matches("(hibrida|hibrido|hybrid|fitness race|crossfit|hyrox|hyroxx)\\s*(\\d{1,2}\\s*(ene|feb|mar|abr|may|jun|jul|ago|sep|oct|nov|dic).*)?")
                || n.matches("(evento|prueba|competicion)\\s*\\d*");
    }

    private static String obtenerImagenDetalle(String url, String tituloEsperado) {
        try {
            Document doc = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (compatible; MurciaRun/1.0)")
                    .timeout(12000).get();

            // Primero se intenta obtener el cartel de la ficha de la prueba.
            String imagen = extraerImagenDePagina(doc, tituloEsperado);
            if (imagen != null) return imagen;

            // Si la ficha no tiene cartel, se siguen únicamente enlaces de inscripción
            // visibles y claramente identificados. La imagen solo se acepta si la
            // página de inscripción identifica el mismo evento.
            LinkedHashSet<String> enlacesInscripcion = new LinkedHashSet<>();
            for (Element a : doc.select("a[href]")) {
                String texto = normalizarTexto(a.text() + " " + a.attr("aria-label") + " " + a.attr("title"));
                String href = a.absUrl("href");
                String hrefNormalizado = normalizarTexto(href);
                boolean esInscripcion = texto.contains("inscripcion") || texto.contains("inscribete")
                        || texto.contains("inscribirme") || texto.contains("apuntate")
                        || texto.contains("registro") || hrefNormalizado.contains("inscripcion")
                        || hrefNormalizado.contains("inscrib") || hrefNormalizado.contains("registration");
                if (!esInscripcion || href.isEmpty() || href.equals(url)) continue;
                if (!href.startsWith("http://") && !href.startsWith("https://")) continue;
                enlacesInscripcion.add(href);
                if (enlacesInscripcion.size() >= 4) break;
            }

            for (String enlace : enlacesInscripcion) {
                try {
                    Document paginaInscripcion = Jsoup.connect(enlace)
                            .userAgent("Mozilla/5.0 (compatible; MurciaRun/1.0)")
                            .timeout(10000).get();
                    imagen = extraerImagenDePagina(paginaInscripcion, tituloEsperado);
                    if (imagen != null) {
                        System.out.println("CARTEL_INSCRIPCION -> " + tituloEsperado + " | " + enlace);
                        return imagen;
                    }
                } catch (Exception ignorado) {
                    // Una plataforma externa puede bloquear el rastreo; se prueban las demás.
                }
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private static String extraerImagenDePagina(Document doc, String tituloEsperado) {
        // Algunas fichas publican un título genérico en Open Graph, pero el H1 sí identifica
        // la prueba. Comprobar todos los títulos antes de aceptar imágenes de la página.
        boolean coincideFicha = false;
        for (Element metaTitulo : doc.select("meta[property=og:title], meta[name=twitter:title]")) {
            if (coincideTituloEvento(tituloEsperado, metaTitulo.attr("content"))) {
                coincideFicha = true;
                break;
            }
        }
        if (!coincideFicha) {
            Element h1 = doc.selectFirst("h1");
            if (h1 != null) coincideFicha = coincideTituloEvento(tituloEsperado, h1.text());
        }
        if (!coincideFicha) coincideFicha = coincideTituloEvento(tituloEsperado, doc.title());
        if (!coincideFicha) return null;

        // Primero, metadatos sociales específicos de la ficha.
        for (Element meta : doc.select(
                "meta[property=og:image], meta[property=og:image:secure_url], " +
                "meta[name=twitter:image], meta[name=twitter:image:src], " +
                "meta[itemprop=image], link[rel=image_src]")) {
            String raw = meta.hasAttr("content") ? meta.attr("content") : meta.attr("href");
            String image = resolverUrlImagen(doc.location(), raw);
            String contexto = meta.attr("alt") + " " + meta.attr("title") + " " + raw;
            if (esImagenCartelValida(image, contexto)) return image;
        }

        // Algunas webs enlazan el cartel a tamaño completo desde un botón o una miniatura
        // y dejan la URL real en el href, fuera del src de la etiqueta img.
        for (Element enlace : doc.select("a[href]")) {
            String raw = enlace.attr("href");
            String contexto = enlace.text() + " " + enlace.className() + " "
                    + enlace.attr("aria-label") + " " + enlace.attr("title") + " "
                    + enlace.select("img").attr("alt") + " " + raw;
            String normalizado = normalizarTexto(contexto + " " + raw);
            boolean rutaCartel = normalizado.contains("cartel") || normalizado.contains("poster");
            String image = resolverUrlImagen(doc.location(), raw);
            boolean enlaceImagenConMiniatura = enlace.select("img").size() > 0 && esRutaImagen(image);
            if (esImagenCartelValida(image, contexto) && (rutaCartel || enlaceImagenConMiniatura)) {
                return image;
            }
        }

        // No todas las plataformas usan article/main ni los mismos atributos de carga
        // diferida. Revisar las imágenes de la ficha y sus variantes responsive.
        LinkedHashSet<Element> imagenes = new LinkedHashSet<>();
        imagenes.addAll(doc.select(
                "article img, main img, figure img, .entry-content img, .event-content img, " +
                ".event-detail img, .event-description img, .elementor-widget-theme-post-content img, " +
                "[itemprop=articleBody] img, .event img, .race img, .poster img, img"));
        String imagenAlternativa = null;
        for (Element img : imagenes) {
            String raw = img.attr("data-src");
            if (raw.isEmpty()) raw = img.attr("data-lazy-src");
            if (raw.isEmpty()) raw = img.attr("data-original");
            if (raw.isEmpty()) raw = img.attr("data-full-src");
            if (raw.isEmpty()) raw = img.attr("data-zoom-image");
            if (raw.isEmpty()) raw = img.attr("data-srcset");
            if (raw.isEmpty()) raw = img.attr("data-lazy-srcset");
            if (raw.isEmpty()) raw = img.attr("src");
            if (raw.isEmpty()) raw = extraerUrlSrcset(img.attr("srcset"));
            if (raw.isEmpty()) raw = extraerUrlSrcset(img.attr("data-srcset"));
            String image = resolverUrlImagen(doc.location(), raw);
            String contexto = img.attr("alt") + " " + img.attr("title") + " "
                    + img.attr("class") + " " + img.attr("id") + " "
                    + img.parent().attr("class") + " " + img.parent().attr("title") + " " + image;
            if (!esImagenCartelValida(image, contexto)) continue;

            int width = parsearDimensionImagen(img.attr("width"));
            int height = parsearDimensionImagen(img.attr("height"));
            String contextoNormalizado = normalizarTexto(contexto);
            boolean identificadaComoCartel = contextoNormalizado.contains("cartel")
                    || contextoNormalizado.contains("poster")
                    || contextoNormalizado.contains("imagen del evento")
                    || contextoNormalizado.contains("imagen prueba")
                    || normalizarTexto(image).contains("uploads cartel")
                    || normalizarTexto(image).contains("/cartel/");
            if ((width > 0 && width < 160) || (height > 0 && height < 160)) continue;
            if (identificadaComoCartel) return image;

            boolean dentroDelContenido = img.parents().select(
                    "article, main, figure, .entry-content, .event-content, .event-detail, " +
                    ".event-description, [itemprop=articleBody], .poster, .event-image, .event-poster").size() > 0;
            if (!dentroDelContenido) continue;
            if ((width > 0 && width < 240) || (height > 0 && height < 220)) continue;
            if (imagenAlternativa == null) imagenAlternativa = image;
        }
        return imagenAlternativa;
    }

    private static boolean esRutaImagen(String url) {
        if (url == null) return false;
        String ruta = url.toLowerCase(Locale.ROOT).split("[?#]", 2)[0];
        return ruta.matches(".*\\.(jpg|jpeg|png|webp|avif|gif|bmp)$");
    }

    private static String resolverUrlImagen(String base, String candidata) {
        if (candidata == null) return null;
        String valor = candidata.trim().replace("&amp;", "&");
        if (valor.isEmpty() || valor.startsWith("data:") || valor.startsWith("blob:")) return null;
        try {
            if (valor.startsWith("//")) valor = "https:" + valor;
            else if (!valor.startsWith("http://") && !valor.startsWith("https://")) {
                valor = java.net.URI.create(base).resolve(valor).toString();
            }
            if (!valor.startsWith("http://") && !valor.startsWith("https://")) return null;
            return valor;
        } catch (Exception e) {
            return null;
        }
    }

    // Sustituye una imagen antigua solo cuando no es un cartel válido y la nueva sí lo es.
    // Nunca degrada un cartel válido a un logotipo, avatar o placeholder.
    static boolean debeReemplazarCartel(String actual, String candidato, String titulo) {
        String contexto = "cartel " + (titulo == null ? "" : titulo);
        return esImagenCartelValida(candidato, contexto)
                && !esImagenCartelValida(actual, contexto);
    }

    private static final Pattern PATRON_IMAGEN_NO_CARTEL = Pattern.compile(
            "(^|[^a-z0-9])(logo|logos|logotipo|avatar|favicon|placeholder|sprite|icono|iconos)([^a-z0-9]|$)");

    static boolean esImagenCartelValida(String image, String contexto) {
        if (image == null || (!image.startsWith("https://") && !image.startsWith("http://"))) return false;
        String ruta = image.toLowerCase(Locale.ROOT).split("[?#]", 2)[0];
        // No considerar como cartel los logotipos de marca compartidos por el portal.
        if (ruta.contains("/images/marcas/") || ruta.endsWith("/asuspuestos.png")) return false;
        if (ruta.endsWith(".svg") || ruta.endsWith(".ico")) return false;
        // Se mira solo la ruta de la imagen y por palabras completas: antes se buscaba "logo"
        // como subcadena en la URL y en el nombre del evento y se descartaban carteles válidos
        // (p. ej. "catálogo", "diálogo").
        String sinEsquema = ruta.replaceFirst("^https?://[^/]+", "");
        if (PATRON_IMAGEN_NO_CARTEL.matcher(sinEsquema).find()) return false;
        return true;
    }

    private static int parsearDimensionImagen(String valor) {
        if (valor == null) return 0;
        Matcher matcher = Pattern.compile("\\d{2,5}").matcher(valor);
        if (!matcher.find()) return 0;
        try { return Integer.parseInt(matcher.group()); }
        catch (Exception e) { return 0; }
    }


    private static String extraerUrlSrcset(String srcset) {
        if (srcset == null || srcset.trim().isEmpty()) return "";
        String elegida = "";
        for (String opcion : srcset.split(",")) {
            String[] partes = opcion.trim().split("\\s+");
            if (partes.length > 0 && !partes[0].trim().isEmpty()) elegida = partes[0].trim();
        }
        return elegida;
    }

    private static boolean coincideTituloEvento(String esperado, String publicado) {
        String e = normalizarTexto(esperado);
        String p = normalizarTexto(publicado);
        if (e.length() < 6 || p.length() < 6) return false;
        if (p.contains(e) || e.contains(p)) return true;
        Set<String> stop = new HashSet<>(Arrays.asList("de", "del", "la", "el", "los", "las", "y", "en", "por", "para", "2026", "2027"));
        Set<String> palabras = new HashSet<>(Arrays.asList(e.split(" ")));
        palabras.removeAll(stop);
        Set<String> publicadas = new HashSet<>(Arrays.asList(p.split(" ")));
        publicadas.removeAll(stop);
        if (palabras.isEmpty()) return false;
        int esperadas = palabras.size();
        palabras.retainAll(publicadas);
        int coincidencias = palabras.size();
        return coincidencias >= Math.min(2, esperadas)
                && ((double) coincidencias / esperadas) >= 0.6;
    }


    // ------------------------------------------------------------------
    // Línea de Salida (https://lineadesalida.net/proximas-carreras)
    // ------------------------------------------------------------------
    static final class TarjetaLinea {
        final String titulo, url, municipio, imagen, modalidad;
        final LocalDate fecha;
        TarjetaLinea(String titulo, String url, String municipio, LocalDate fecha, String imagen, String modalidad) {
            this.titulo = titulo; this.url = url; this.municipio = municipio;
            this.fecha = fecha; this.imagen = imagen; this.modalidad = modalidad;
        }
    }

    private static final Pattern URL_FONDO_TARJETA = Pattern.compile("url\\(\\s*['\"]?([^'\")\\s]+)");
    // Disciplinas que MurciaRun no publica (marcha nórdica, baños de invierno).
    private static final Pattern EXCLUIR_LINEA_SALIDA = Pattern.compile("\\b(nordic|nordica|bano)\\b");
    // Sedes que Línea de Salida publica pero que están fuera de la Región de Murcia.
    private static final List<String> SEDES_FUERA_DE_MURCIA = Arrays.asList(
            "campoamor", "orihuela", "orihuela costa", "pilar de la horadada", "torrevieja",
            "san miguel de salinas", "alicante", "elche", "almoradi", "guardamar", "albacete");
    // La tarjeta muestra la pedanía o el barrio; se traduce al municipio para no duplicar
    // pruebas que otras fuentes publican con el municipio.
    private static final Map<String, String> MUNICIPIO_POR_LOCALIDAD = new HashMap<String, String>() {{
        put("vista alegre", "Cartagena");
        put("alumbres", "Cartagena");
        put("bolnuevo", "Mazarrón");
    }};

    static List<TarjetaLinea> leerTarjetasLineaDeSalida(Document doc, LocalDate hoy) {
        List<TarjetaLinea> resultado = new ArrayList<>();
        Set<String> vistas = new HashSet<>();
        // La portada repite cada prueba (carrusel móvil y rejilla): se deduplica por enlace.
        for (Element tarjeta : doc.select("div.card:has(a[href^=\"/carreras/\"])")) {
            Element enlace = tarjeta.selectFirst("a[href^=\"/carreras/\"]");
            Element h3 = tarjeta.selectFirst("h3");
            if (enlace == null || h3 == null) continue;
            String url = enlace.absUrl("href");
            if (url.isEmpty() || !vistas.add(url)) continue;

            String titulo = limpiarTituloCarrera(h3.text());
            if (!esTituloValido(titulo)) continue;
            String tituloNormalizado = normalizarTexto(titulo);
            if (EXCLUIR_LINEA_SALIDA.matcher(tituloNormalizado).find()) continue;

            Element iconoLugar = tarjeta.selectFirst("i.bi-geo-alt-fill");
            String lugar = iconoLugar != null && iconoLugar.parent() != null ? iconoLugar.parent().text().trim() : "";
            String lugarNormalizado = normalizarTexto(lugar);
            if (SEDES_FUERA_DE_MURCIA.contains(lugarNormalizado)) continue;
            String municipio = MUNICIPIO_POR_LOCALIDAD.getOrDefault(lugarNormalizado, lugar);
            if (municipio.isEmpty()) municipio = "Región de Murcia";

            Element iconoFecha = tarjeta.selectFirst("i.bi-calendar-week");
            String textoFecha = iconoFecha != null && iconoFecha.parent() != null ? iconoFecha.parent().text() : "";
            Matcher fechaM = Pattern.compile("(\\d{2})/(\\d{2})/(\\d{4})").matcher(textoFecha);
            if (!fechaM.find()) continue;
            LocalDate fecha;
            try {
                fecha = LocalDate.of(Integer.parseInt(fechaM.group(3)), Integer.parseInt(fechaM.group(2)),
                        Integer.parseInt(fechaM.group(1)));
            } catch (Exception e) { continue; }
            if (fecha.isBefore(hoy)) continue;

            Matcher fondo = URL_FONDO_TARJETA.matcher(tarjeta.attr("style"));
            String imagen = fondo.find() ? fondo.group(1) : null;
            // Sin cartel, la web muestra una imagen de relleno ("cartel_proximamente.png"): no es un cartel.
            if (imagen != null && (imagen.toLowerCase(Locale.ROOT).contains("proximamente")
                    || !esImagenCartelValida(imagen, "cartel " + titulo))) imagen = null;

            resultado.add(new TarjetaLinea(titulo, url, municipio, fecha, imagen,
                    detectarModalidad(titulo, "Asfalto")));
        }
        return resultado;
    }

    private static final Set<String> PALABRAS_VACIAS_TITULO = new HashSet<>(Arrays.asList(
            "de", "del", "la", "el", "los", "las", "y", "e", "en", "a", "al", "por", "para", "con",
            "edicion", "ed", "carrera", "popular", "solidaria", "solidario"));

    static Set<String> palabrasSignificativas(String titulo) {
        Set<String> palabras = new HashSet<>();
        for (String t : normalizarTexto(titulo).split("[^a-z0-9]+")) {
            if (t.length() < 2 || PALABRAS_VACIAS_TITULO.contains(t)
                    || t.matches("[ivxlcdm]+") || t.matches("\\d{1,4}")) continue;
            palabras.add(t);
        }
        return palabras;
    }

    // Misma prueba publicada por dos fuentes con nombres algo distintos ("34 Edición Media Maratón ..."
    // frente a "Media Maratón ..."). La fecha la comprueba quien llama.
    static boolean esMismaCarrera(String tituloA, String municipioA, String tituloB, String municipioB) {
        Set<String> a = palabrasSignificativas(tituloA);
        Set<String> b = palabrasSignificativas(tituloB);
        if (a.isEmpty() || b.isEmpty()) return false;
        Set<String> comunes = new HashSet<>(a);
        comunes.retainAll(b);
        Set<String> union = new HashSet<>(a);
        union.addAll(b);
        double jaccard = (double) comunes.size() / union.size();
        if (jaccard < 0.6) return false;
        String mA = normalizarTexto(municipioA), mB = normalizarTexto(municipioB);
        boolean genericoA = mA.isEmpty() || mA.equals("region de murcia");
        boolean genericoB = mB.isEmpty() || mB.equals("region de murcia");
        // Sin sede fiable, solo se fusionan nombres prácticamente idénticos.
        if (genericoA || genericoB) return jaccard >= 0.75;
        // Dos pruebas con el mismo nombre en municipios distintos (p. ej. "San Silvestre") son distintas.
        return mA.equals(mB) || mA.contains(mB) || mB.contains(mA)
                || normalizarTexto(tituloB).contains(mA) || normalizarTexto(tituloA).contains(mB);
    }

    // BabelSport publica la misma ficha con y sin "/Reglamento/": es una única prueba.
    static String normalizarUrlFicha(String href) {
        if (href == null) return null;
        return href.replaceFirst("(?i)^(https?://[^/]*babelsport\\.com/evento/[^/]+)/reglamento/?$", "$1/");
    }

    // Dos fichas con modalidades distintas (p. ej. "Trail" y "Kid Cross" el mismo día y en el mismo
    // pueblo) son pruebas distintas aunque compartan organizador y parte del nombre.
    static boolean modalidadesCompatibles(String a, String b) {
        String x = normalizarTexto(a), y = normalizarTexto(b);
        return x.isEmpty() || y.isEmpty() || x.equals(y);
    }

    private static HashMap buscarEventoEquivalente(LinkedHashMap mapaUnico, String titulo,
                                                   LocalDate fecha, String municipio, String modalidad) {
        String fechaTexto = fecha.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        for (Object obj : mapaUnico.values()) {
            HashMap existente = (HashMap) obj;
            if (!fechaTexto.equals(String.valueOf(existente.get("fecha")))) continue;
            if (!modalidadesCompatibles(modalidad, String.valueOf(existente.get("modalidad")))) continue;
            if (esMismaCarrera(titulo, municipio, String.valueOf(existente.get("nombre")),
                    String.valueOf(existente.get("municipio")))) return existente;
        }
        return null;
    }

    // Pasada final: la misma prueba publicada por dos agendas con nombres distintos se conserva una vez
    // (se mantiene la ficha de la fuente que se rastrea antes) y se completa su cartel si faltaba.
    private static int fusionarDuplicadosEntreFuentes(LinkedHashMap mapaUnico) {
        LinkedHashMap resultado = new LinkedHashMap();
        int fusionadas = 0;
        for (Object entrada : mapaUnico.entrySet()) {
            Map.Entry e = (Map.Entry) entrada;
            HashMap evento = (HashMap) e.getValue();
            HashMap previo = null;
            String fechaTexto = String.valueOf(evento.get("fecha"));
            for (Object o : resultado.values()) {
                HashMap k = (HashMap) o;
                if (!fechaTexto.equals(String.valueOf(k.get("fecha")))) continue;
                if (fechaTexto.equals("Fecha por confirmar")) continue;
                if (!modalidadesCompatibles(String.valueOf(evento.get("modalidad")), String.valueOf(k.get("modalidad")))) continue;
                if (esMismaCarrera(String.valueOf(evento.get("nombre")), String.valueOf(evento.get("municipio")),
                        String.valueOf(k.get("nombre")), String.valueOf(k.get("municipio")))) { previo = k; break; }
            }
            if (previo == null) {
                resultado.put(e.getKey(), evento);
                continue;
            }
            fusionadas++;
            Object cartelPrevio = previo.get("imagen");
            Object cartelNuevo = evento.get("imagen");
            if (cartelNuevo instanceof String && debeReemplazarCartel(
                    cartelPrevio instanceof String ? (String) cartelPrevio : null,
                    (String) cartelNuevo, String.valueOf(previo.get("nombre")))) {
                previo.put("imagen", cartelNuevo);
            }
            System.out.println("DUPLICADO_FINAL -> " + evento.get("nombre") + " [" + evento.get("fuente")
                    + "] | " + fechaTexto + " | ya existe como: " + previo.get("nombre") + " [" + previo.get("fuente") + "]");
        }
        mapaUnico.clear();
        mapaUnico.putAll(resultado);
        return fusionadas;
    }

    private static void rastrearLineaDeSalida(LinkedHashMap mapaUnico, HashMap nombresVistos) {
        String url = "https://lineadesalida.net/proximas-carreras";
        LocalDate hoy = LocalDate.now(ZoneId.of("Europe/Madrid"));
        int antes = mapaUnico.size();
        int duplicadas = 0;
        try {
            Document doc = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (compatible; MurciaRun/1.0)")
                    .timeout(18000)
                    .get();
            for (TarjetaLinea t : leerTarjetasLineaDeSalida(doc, hoy)) {
                HashMap equivalente = buscarEventoEquivalente(mapaUnico, t.titulo, t.fecha, t.municipio, t.modalidad);
                if (equivalente != null) {
                    duplicadas++;
                    Object cartelActual = equivalente.get("imagen");
                    String cartelActualTexto = cartelActual instanceof String ? (String) cartelActual : null;
                    if (t.imagen != null && debeReemplazarCartel(cartelActualTexto, t.imagen, t.titulo)) {
                        equivalente.put("imagen", t.imagen);
                    }
                    System.out.println("DUPLICADO_FUENTE -> " + t.titulo + " | " + t.fecha
                            + " | ya existe como: " + equivalente.get("nombre") + " [" + equivalente.get("fuente") + "]");
                    continue;
                }
                registrarCarrera(mapaUnico, nombresVistos, t.titulo, t.url, "Línea de Salida",
                        t.municipio, t.fecha, t.modalidad, t.imagen);
            }
            System.out.println("OK -> Línea de Salida añadió " + (mapaUnico.size() - antes)
                    + " carreras (" + duplicadas + " ya estaban en otras fuentes).");
        } catch (Exception e) {
            System.out.println("Aviso Línea de Salida: " + e.getMessage());
        }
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
                        municipio, fecha, modalidad, null);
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
                String destino = enlace != null ? enlace.attr("abs:href") : url;
                String imagen = null;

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
            // Un mismo cartel encontrado en un contenedor compartido solo puede asignarse
            // a una prueba; las siguientes quedan sin imagen y muestran el icono de modalidad.
            HashSet<String> cartelesFMRMAsignados = new HashSet<>();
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
                            destino = url + "#evento-" + nombreNormalizado.replace(" ", "-");
                        }
                        // Solo aceptar la imagen Open Graph de la ficha individual, nunca del bloque.
                        String imagen = enlaceEvento != null ? obtenerImagenDetalle(destino, nombre) : null;
                        if (imagen != null && !cartelesFMRMAsignados.add(imagen)) imagen = null;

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

    // ------------------------------------------------------------------
    // RockTheSport (https://web.rockthesport.com/es/location/espana/murcia)
    // Solo se leen páginas HTML públicas; su robots.txt prohíbe /api/ y esas rutas no se usan.
    // ------------------------------------------------------------------
    static final class TarjetaRockTheSport {
        final String titulo, url, municipio, lugar, deporte, modalidad;
        final LocalDate fecha;
        TarjetaRockTheSport(String titulo, String url, String lugar, String municipio, LocalDate fecha,
                            String deporte, String modalidad) {
            this.titulo = titulo; this.url = url; this.lugar = lugar; this.municipio = municipio;
            this.fecha = fecha; this.deporte = deporte; this.modalidad = modalidad;
        }
    }

    // "Calle X, 13, Cabo De Palos, Murcia" -> Cartagena; "Águilas, Murcia" -> Águilas.
    static String municipioDesdeDireccion(String lugar) {
        if (lugar == null || lugar.trim().isEmpty()) return "Región de Murcia";
        List<String> partes = new ArrayList<>();
        for (String parte : lugar.split(",")) {
            if (!parte.trim().isEmpty()) partes.add(parte.trim());
        }
        // El último "Murcia" repetido es la provincia, no el municipio.
        while (partes.size() > 1 && normalizarTexto(partes.get(partes.size() - 1)).equals("murcia")) {
            partes.remove(partes.size() - 1);
        }
        for (int i = partes.size() - 1; i >= 0; i--) {
            String detectado = detectarMunicipio(partes.get(i));
            if (!"Región de Murcia".equals(detectado)) return detectado;
        }
        // "Murcia, Murcia": municipio y provincia; un "Murcia" suelto es ambiguo y se deja genérico.
        if (partes.size() == 1 && normalizarTexto(partes.get(0)).equals("murcia") && lugar.split(",").length > 1) return "Murcia";
        return "Región de Murcia";
    }

    static String modalidadRockTheSport(String deporte, String titulo) {
        String d = normalizarTexto(deporte);
        if (d.contains("trail")) return "Trail";
        if (d.contains("natacion") || d.contains("aguas abiertas")) return "Natación";
        if (d.contains("triatlon")) return "Triatlón";
        if (d.contains("duatlon")) return "Duatlón";
        if (d.contains("acuatlon")) return "Acuatlón";
        if (d.contains("mtb") || d.contains("btt") || d.contains("mountain")) return "MTB";
        if (d.contains("ciclismo") || d.contains("ciclo")) return "Ciclismo de carretera";
        if (d.contains("senderismo")) return "Senderismo";
        if (d.equals("running") || d.contains("carrera") || d.contains("atletismo")) return detectarModalidad(titulo, "Asfalto");
        return detectarModalidad(titulo, "Asfalto");
    }

    static List<TarjetaRockTheSport> leerTarjetasRockTheSport(Document doc, LocalDate hoy) {
        List<TarjetaRockTheSport> resultado = new ArrayList<>();
        Set<String> vistas = new HashSet<>();
        Pattern patronFecha = Pattern.compile("(\\d{1,2})/(\\d{1,2})/(\\d{4})");
        for (Element tarjeta : doc.select("a.card[href^=\"/es/event/\"]")) {
            String url = tarjeta.absUrl("href");
            if (url.isEmpty() || !vistas.add(url)) continue;
            Element h3 = tarjeta.selectFirst("h3");
            if (h3 == null) continue;
            String titulo = limpiarTituloCarrera(h3.text());
            if (!esTituloValido(titulo)) continue;
            String estado = normalizarTexto(tarjeta.select("span.uppercase").text());
            if (estado.contains("cancel") || estado.contains("suspend")) continue;

            // Tres datos en este orden: fecha, lugar y deporte.
            LocalDate fecha = null;
            String lugar = "";
            String deporte = "";
            Element datos = tarjeta.selectFirst("div.flex-wrap:not(.border-t)");
            if (datos == null) continue;
            List<String> textos = new ArrayList<>();
            for (Element dato : datos.children()) {
                String texto = dato.text().trim();
                if (!texto.isEmpty()) textos.add(texto);
            }
            for (int i = 0; i < textos.size(); i++) {
                Matcher m = patronFecha.matcher(textos.get(i));
                if (m.find()) {
                    try {
                        fecha = LocalDate.of(Integer.parseInt(m.group(3)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(1)));
                    } catch (Exception e) { fecha = null; }
                    if (i + 1 < textos.size()) lugar = textos.get(i + 1);
                    break;
                }
            }
            // Los deportes van en un bloque propio al pie de la tarjeta (p. ej. "Trail", "Natación").
            deporte = tarjeta.select("div.border-t span").text().trim();
            if (fecha == null || fecha.isBefore(hoy)) continue;
            String lugarNormalizado = normalizarTexto(lugar);
            boolean fuera = false;
            for (String sede : SEDES_FUERA_DE_MURCIA) {
                if (lugarNormalizado.contains(sede)) { fuera = true; break; }
            }
            if (fuera) continue;
            resultado.add(new TarjetaRockTheSport(titulo, url, lugar, municipioDesdeDireccion(lugar), fecha,
                    deporte, modalidadRockTheSport(deporte, titulo)));
        }
        return resultado;
    }

    // El cartel es la imagen og:image de la ficha. Next.js la sirve redimensionada
    // (/_next/image?url=ORIGINAL&w=1200): se guarda la URL original, que es estable.
    static String cartelDesdeMetaRockTheSport(Document ficha) {
        Element meta = ficha.selectFirst("meta[property=og:image]");
        if (meta == null) return null;
        String imagen = meta.attr("content").trim();
        if (imagen.isEmpty()) return null;
        Matcher original = Pattern.compile("[?&]url=([^&]+)").matcher(imagen);
        if (imagen.contains("/_next/image") && original.find()) {
            try {
                imagen = java.net.URLDecoder.decode(original.group(1), "UTF-8");
            } catch (Exception e) {
                return null;
            }
        }
        return esImagenCartelValida(imagen, "cartel") ? imagen : null;
    }

    private static void rastrearRockTheSport(LinkedHashMap mapaUnico, HashMap nombresVistos) {
        String url = "https://web.rockthesport.com/es/location/espana/murcia";
        LocalDate hoy = LocalDate.now(ZoneId.of("Europe/Madrid"));
        int antes = mapaUnico.size();
        int duplicadas = 0;
        try {
            Document doc = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (compatible; MurciaRun/1.0)")
                    .timeout(18000)
                    .get();
            for (TarjetaRockTheSport t : leerTarjetasRockTheSport(doc, hoy)) {
                String cartel = null;
                try {
                    cartel = cartelDesdeMetaRockTheSport(Jsoup.connect(t.url)
                            .userAgent("Mozilla/5.0 (compatible; MurciaRun/1.0)")
                            .timeout(15000)
                            .get());
                } catch (Exception e) {
                    System.out.println("Aviso RockTheSport: sin cartel para " + t.titulo + " (" + e.getMessage() + ")");
                }
                HashMap equivalente = buscarEventoEquivalente(mapaUnico, t.titulo, t.fecha, t.municipio, t.modalidad);
                if (equivalente != null) {
                    duplicadas++;
                    Object cartelActual = equivalente.get("imagen");
                    if (cartel != null && debeReemplazarCartel(cartelActual instanceof String ? (String) cartelActual : null, cartel, t.titulo)) {
                        equivalente.put("imagen", cartel);
                    }
                    System.out.println("DUPLICADO_FUENTE -> " + t.titulo + " | " + t.fecha
                            + " | ya existe como: " + equivalente.get("nombre") + " [" + equivalente.get("fuente") + "]");
                    continue;
                }
                registrarCarrera(mapaUnico, nombresVistos, t.titulo, t.url, "RockTheSport",
                        t.municipio, t.fecha, t.modalidad, cartel);
            }
            System.out.println("OK -> RockTheSport añadió " + (mapaUnico.size() - antes)
                    + " carreras (" + duplicadas + " ya estaban en otras fuentes).");
        } catch (Exception e) {
            System.out.println("Aviso RockTheSport: " + e.getMessage());
        }
    }


    private static boolean esDatoVecinoTarjeta(String texto) {
        if (texto == null) return false;
        String limpio = texto.replaceAll("\\s+", " ").trim();
        if (limpio.isEmpty() || limpio.length() > 80) return false;
        String normalizado = normalizarTexto(limpio);
        return !normalizado.matches(".*\\b(carrera|cross|trail|maraton|marcha|ruta|subida|milla|recorre|evento|prueba|competicion)\\b.*");
    }

    private static String obtenerContextoTarjetaVecinos(Element encabezado) {
        StringBuilder contexto = new StringBuilder();
        Element actual = encabezado;
        for (int nivel = 0; nivel < 5 && actual != null; nivel++) {
            String texto = actual.text().replaceAll("\\s+", " ").trim();
            if (!texto.isEmpty() && texto.length() <= 700) contexto.append(" ").append(texto);

            Element previo = actual.previousElementSibling();
            for (int i = 0; i < 2 && previo != null; i++, previo = previo.previousElementSibling()) {
                if (esDatoVecinoTarjeta(previo.text())) contexto.append(" ").append(previo.text());
            }
            Element siguiente = actual.nextElementSibling();
            for (int i = 0; i < 2 && siguiente != null; i++, siguiente = siguiente.nextElementSibling()) {
                if (esDatoVecinoTarjeta(siguiente.text())) contexto.append(" ").append(siguiente.text());
            }
            actual = actual.parent();
        }
        return normalizarFechaEnTexto(contexto.toString());
    }

    private static String normalizarFechaEnTexto(String texto) {
        if (texto == null) return "";
        return texto
                .replaceAll("(?i)\\b(lun|mar|mi[eé]|jue|vie|s[áa]b|dom)(\\d{1,2})\\b", "$1 $2")
                .replaceAll("(?i)\\b(lunes|martes|miercoles|miércoles|jueves|viernes|sabado|sábado|domingo)(\\d{1,2})\\b", "$1 $2")
                .replaceAll("\\s+", " ").trim();
    }

    // Lee tarjetas de agendas que publican sus eventos como bloques visuales y no
    // enlazan el título con una URL que cumpla los patrones clásicos del rastreador.
    private static void rastrearTarjetasPortal(LinkedHashMap mapaUnico,
                                                HashMap nombresVistos,
                                                String urlPortal,
                                                String fuente,
                                                String modalidadPorDefecto) {
        try {
            Document doc = Jsoup.connect(urlPortal)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36")
                    .timeout(18000)
                    .get();
            LocalDate hoy = LocalDate.now(ZoneId.of("Europe/Madrid"));
            List<Element> encabezados = doc.select("h1, h2, h3, h4, [class*=event-title], [class*=race-title]");
            LinkedHashSet<String> procesados = new LinkedHashSet<>();
            int tarjetasDetectadas = 0;
            int candidatos = 0;
            int nuevos = 0;
            int repetidos = 0;

            for (Element encabezado : encabezados) {
                String titulo = limpiarTituloCarrera(encabezado.text());
                if (!esTituloValido(titulo)) continue;

                Element tarjeta = null;
                String contextoAlternativo = null;
                String municipioAlternativo = null;
                Element actual = encabezado;
                for (int nivel = 0; nivel < 9 && actual != null; nivel++) {
                    actual = actual.parent();
                    if (actual == null) break;
                    String textoTarjeta = normalizarFechaEnTexto(actual.text());
                    if (textoTarjeta.length() < 20 || textoTarjeta.length() > 1800) continue;
                    LocalDate fechaCandidata = parsearFecha(textoTarjeta, hoy);
                    if (fechaCandidata == null) continue;
                    String municipioCandidato = detectarMunicipioFicha(actual);
                    if (!municipioCandidato.equals("Región de Murcia")) {
                        tarjeta = actual;
                        break;
                    }
                }
                // En la primera ficha de Dorsal21, fecha y localidad se publican como
                // elementos hermanos del título, no dentro del mismo contenedor.
                if (tarjeta == null && fuente.equals("Dorsal21")) {
                    String vecinos = obtenerContextoTarjetaVecinos(encabezado);
                    LocalDate fechaVecinos = parsearFecha(vecinos, hoy);
                    String municipioVecinos = detectarMunicipioUnicoEnTexto(vecinos);
                    if (fechaVecinos != null && !municipioVecinos.equals("Región de Murcia")) {
                        tarjeta = encabezado.parent() != null ? encabezado.parent() : encabezado;
                        contextoAlternativo = vecinos;
                        municipioAlternativo = municipioVecinos;
                    }
                }
                if (tarjeta == null) continue;

                tarjetasDetectadas++;
                String textoCompleto = contextoAlternativo != null
                        ? contextoAlternativo : normalizarFechaEnTexto(tarjeta.text());
                LocalDate fecha = parsearFecha(textoCompleto, hoy);
                String municipio = municipioAlternativo != null
                        ? municipioAlternativo : detectarMunicipioFicha(tarjeta);
                if (fecha == null || fecha.isBefore(hoy) || municipio.equals("Región de Murcia")) continue;

                String clave = normalizarTexto(titulo) + "|" + fecha + "|" + normalizarTexto(municipio);
                if (!procesados.add(clave)) continue;

                String href = buscarEnlaceFichaTarjeta(tarjeta, urlPortal, fuente);
                if (href == null || href.trim().isEmpty()) {
                    href = urlPortal + (urlPortal.endsWith("/") ? "" : "/")
                            + "#murciarun-" + normalizarTexto(titulo).replace(" ", "-") + "-" + fecha;
                }

                String modalidad = detectarModalidad(titulo, modalidadPorDefecto);
                String imagen = extraerImagenTarjeta(tarjeta, titulo);
                int antes = mapaUnico.size();
                registrarCarrera(mapaUnico, nombresVistos, titulo, href, fuente,
                        municipio, fecha, modalidad, imagen);
                candidatos++;
                if (mapaUnico.size() > antes) nuevos++;
                else repetidos++;
            }

            System.out.println("OK -> " + fuente + " (tarjetas) | encabezados=" + encabezados.size()
                    + " | tarjetas detectadas=" + tarjetasDetectadas
                    + " | candidatos válidos=" + candidatos
                    + " | nuevos=" + nuevos
                    + " | repetidos=" + repetidos + ".");
        } catch (Exception e) {
            System.out.println("Aviso " + fuente + " (tarjetas): " + e.getMessage());
        }
    }

    private static String buscarEnlaceFichaTarjeta(Element tarjeta, String urlPortal, String fuente) {
        String preferido = null;
        String alternativo = null;
        for (Element enlace : tarjeta.select("a[href]")) {
            String href = enlace.absUrl("href").trim();
            if (!href.startsWith("http://") && !href.startsWith("https://")) continue;
            String lower = href.toLowerCase(Locale.ROOT);
            String texto = normalizarTexto(enlace.text() + " " + enlace.attr("aria-label") + " " + enlace.attr("title"));
            if (lower.contains("facebook.com") || lower.contains("instagram.com")
                    || lower.contains("whatsapp.com") || lower.contains("mailto:")
                    || lower.endsWith(".pdf") || lower.contains("inscritos")
                    || lower.contains("consultador") || lower.contains("resultado")
                    || lower.contains("clasificacion") || lower.contains("privacidad")
                    || lower.contains("cookies") || lower.contains("soporte")) continue;
            if (href.equals(urlPortal)) continue;

            boolean fichaBabel = lower.contains("babelsport.com/evento/");
            boolean fichaAlcanza = lower.contains("alcanzatumeta.es/")
                    && !lower.contains("/inscritos") && !lower.contains("/consultador")
                    && !lower.contains("/resultados");
            boolean textoFicha = texto.contains("ficha") || texto.contains("reglamento")
                    || texto.contains("ver evento") || texto.contains("mas informacion");
            if (fichaBabel || fichaAlcanza || textoFicha) {
                preferido = href;
                if (fichaBabel || fichaAlcanza) break;
            } else if (alternativo == null && (texto.contains("inscrib") || texto.contains("registro"))) {
                alternativo = href;
            }
        }
        return preferido != null ? preferido : alternativo;
    }

    private static String extraerImagenTarjeta(Element tarjeta, String titulo) {
        if (tarjeta == null || !coincideTituloEvento(titulo, tarjeta.text())) return null;
        for (Element img : tarjeta.select("img")) {
            String raw = img.attr("data-src");
            if (raw.isEmpty()) raw = img.attr("data-lazy-src");
            if (raw.isEmpty()) raw = img.attr("data-original");
            if (raw.isEmpty()) raw = img.attr("src");
            if (raw.isEmpty() && !img.attr("srcset").isEmpty()) {
                raw = img.attr("srcset").split(",")[0].trim().split("\\s+")[0];
            }
            String image = resolverUrlImagen(tarjeta.baseUri(), raw);
            String contexto = img.attr("alt") + " " + img.attr("title") + " " + img.className();
            if (esImagenCartelValida(image, contexto)) return image;
        }
        return null;
    }

    // Canonicaliza únicamente las fichas públicas de Alcanza Tu Meta.
    // Las rutas internas (/panelmanager/...) y subpáginas (/inscripcion-previa)
    // no representan eventos independientes y se descartan.
    static String normalizarUrlAlcanzaTuMeta(String href) {
        if (href == null || href.trim().isEmpty()) return null;
        try {
            java.net.URI uri = java.net.URI.create(href.trim());
            String host = uri.getHost();
            if (host == null || (!host.equalsIgnoreCase("www.alcanzatumeta.es")
                    && !host.equalsIgnoreCase("alcanzatumeta.es"))) return null;
            String ruta = uri.getRawPath() == null ? "" : uri.getRawPath();
            while (ruta.length() > 1 && ruta.endsWith("/")) {
                ruta = ruta.substring(0, ruta.length() - 1);
            }
            if (ruta.isEmpty() || ruta.equals("/")) return null;
            // Solo se acepta el slug público de primer nivel.
            if (ruta.substring(1).contains("/")) return null;
            String slug = ruta.substring(1);
            if (slug.equalsIgnoreCase("calendario") || slug.equalsIgnoreCase("resultados")
                    || slug.equalsIgnoreCase("panelmanager")
                    || slug.toLowerCase(Locale.ROOT).contains("inscripcion-previa")) return null;
            // Se eliminan host alternativo, query de seguimiento y barra final.
            return "https://www.alcanzatumeta.es/" + slug;
        } catch (Exception urlInvalida) {
            return null;
        }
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
            int candidatosValidos = 0;
            int nuevos = 0;
            int duplicados = 0;
            int fichasAlcanzaVerificadas = 0;
            Set<String> urlsAlcanzaProcesadas = new HashSet<>();

            for (Element a : doc.select("a[href]")) {
                String href = a.attr("abs:href").trim();
                if (!href.startsWith("http") || href.equals(urlPortal) || href.contains("#")) continue;

                if (fuente.equals("Alcanza Tu Meta")) {
                    href = normalizarUrlAlcanzaTuMeta(href);
                    if (href == null) continue;
                }
                String hrefLower = href.toLowerCase(Locale.ROOT);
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
                // El calendario repite varios enlaces de cada ficha (cartel, ficha, botones).
                // Solo procesar una vez cada URL de evento para evitar duplicados y consultas repetidas.
                if (fuente.equals("Alcanza Tu Meta")
                        && (!urlsAlcanzaProcesadas.add(href) || mapaUnico.containsKey(href))) continue;

                String textoEnlace = a.text().trim();
                Element contenedor = obtenerContenedorFicha(a);
                String textoCompleto = contenedor != null ? contenedor.text().trim() : textoEnlace;

                String tituloRaw = extraerTituloReal(a, contenedor, textoEnlace);
                String titulo = limpiarTituloCarrera(tituloRaw);
                // La ficha FAMU usa este texto genérico en el encabezado, pero el enlace identifica la prueba.
                if (normalizarTexto(titulo).equals("competicion federada oficial")
                        && href.toLowerCase(Locale.ROOT).contains("control-absoluto-y-control-pruebas-combinadas")) {
                    titulo = "Control Absoluto y Control Pruebas Combinadas";
                }
                if (!esTituloValido(titulo) || esTituloPocoDescriptivo(titulo)) {
                    String tituloDetalle = obtenerTituloDetalle(href);
                    if (esTituloValido(tituloDetalle)) titulo = limpiarTituloCarrera(tituloDetalle);
                }
                if (!esTituloValido(titulo)) continue;

                // Dorsal21 publica sus pruebas en tarjetas y enlaza las fichas de BabelSport;
                // el título del botón puede ser genérico, así que se confirma en la ficha enlazada.
                if (fuente.equals("Dorsal21")) {
                    String tituloDetalle = obtenerTituloDetalle(href);
                    if (esTituloValido(tituloDetalle)) titulo = limpiarTituloCarrera(tituloDetalle);
                }

                if (titulo.contains("2024") || titulo.contains("2025")) continue;

                String contextoBusqueda = titulo + " " + textoCompleto;
                // La tarjeta es solo contexto auxiliar: puede contener varias pruebas y sus sedes.
                String municipio = detectarMunicipioFicha(contenedor);
                LocalDate fechaDetectada = parsearFecha(contextoBusqueda, hoy);

                if (fuente.equals("Alcanza Tu Meta")) {
                    // En esta fuente, verificar fecha y localidad siempre en la página individual.
                    // Nunca aceptar la fecha o ciudad de un contenedor compartido del calendario.
                    if (fichasAlcanzaVerificadas >= 80) continue;
                    fichasAlcanzaVerificadas++;
                    String textoDetalle = obtenerTextoDetalle(href);
                    if (textoDetalle.isEmpty()) {
                        System.out.println("ALCANZA_EVENTO_OMITIDO_SIN_FICHA -> " + titulo);
                        continue;
                    }
                    // La fecha de la tarjeta del calendario es la oficial. Leerla del texto de la ficha
                    // devolvía a veces otra fecha (cierre de inscripciones, entrega de dorsales...).
                    LocalDate fechaTarjeta = fechaTarjetaAlcanza(a);
                    LocalDate fechaDetalle = fechaTarjeta != null ? fechaTarjeta : parsearFecha(textoDetalle, hoy);
                    String municipioDetalle = obtenerMunicipioDetalle(href);
                    if (fechaDetalle == null || fechaDetalle.isBefore(hoy)
                            || municipioDetalle.equals("Región de Murcia")) {
                        System.out.println("ALCANZA_EVENTO_OMITIDO_NO_VERIFICADO -> " + titulo
                                + " | fecha=" + fechaDetalle + " | municipio=" + municipioDetalle);
                        continue;
                    }
                    fechaDetectada = fechaDetalle;
                    municipio = municipioDetalle;
                } else if ((fechaDetectada == null || municipio.equals("Región de Murcia")
                        || fuente.equals("Dorsal21")) && detallesConsultados < 80) {
                    String textoDetalle = obtenerTextoDetalle(href);
                    if (!textoDetalle.isEmpty()) {
                        detallesConsultados++;
                        LocalDate fechaDetalle = parsearFecha(textoDetalle, hoy);
                        if (fechaDetalle != null && (fechaDetectada == null || fuente.equals("Dorsal21"))) fechaDetectada = fechaDetalle;
                    }
                    if (municipio.equals("Región de Murcia") || fuente.equals("Dorsal21")) {
                        municipio = obtenerMunicipioDetalle(href);
                    }
                }

                // HYROX: no convertir eslóganes, páginas corporativas o enlaces de marca en competiciones.
                if (fuente.equals("HYROX España") &&
                        (!normalizarTexto(titulo).contains("hyrox") || fechaDetectada == null || municipio.equals("Región de Murcia"))) continue;

                // Solo se guardan sedes identificadas como municipios/localidades murcianas.
                // Una mención a "(Murcia)" como provincia no convierte una sede externa en local.
                if (exigirMunicipioMurcia && municipio.equals("Región de Murcia")) {
                    continue;
                }

                if (fechaDetectada != null && fechaDetectada.isBefore(hoy)) {
                    continue;
                }

                // La modalidad se decide por el título, no por el texto de una tarjeta compartida.
                String modalidad = detectarModalidad(titulo, modalidadPorDefecto);
                if (fuente.equals("Alcanza Tu Meta")) modalidad = modalidadTarjetaAlcanza(a, modalidad);
                String imagen = null;
                // Mantener la recuperación de carteles sin reutilizar imágenes de contenedores generales.
                if (detallesConsultados < 45) {
                    imagen = obtenerImagenDetalle(href, titulo);
                    detallesConsultados++;
                }
                int totalAntesDeRegistrar = mapaUnico.size();
                registrarCarrera(mapaUnico, nombresVistos, titulo, href, fuente, municipio, fechaDetectada, modalidad, imagen);
                candidatosValidos++;
                if (mapaUnico.size() > totalAntesDeRegistrar) nuevos++;
                else duplicados++;
            }
            System.out.println("OK -> " + fuente + " | candidatos válidos=" + candidatosValidos
                    + " | nuevos=" + nuevos + " | duplicados=" + duplicados
                    + " | total acumulado=" + mapaUnico.size() + ".");
        } catch (Exception e) {
            System.out.println("Aviso " + fuente + ": " + e.getMessage());
        }
    }


    // Tarjeta del calendario de Alcanza Tu Meta: <article class="atmc-card" data-modality="...">
    // con <time datetime="AAAA-MM-DD">. Ambos datos los publica la propia organización.
    // Las pruebas destacadas aparecen también en un carrusel superior (section.atmc-hero) fuera de
    // la tarjeta: si el enlace no está dentro de una, se busca la tarjeta que enlaza a la misma ficha.
    static Element tarjetaAlcanza(Element enlace) {
        if (enlace == null) return null;
        Element tarjeta = enlace.closest("article.atmc-card");
        if (tarjeta != null) return tarjeta;
        String destino = enlace.absUrl("href");
        if (destino.isEmpty() || enlace.ownerDocument() == null) return null;
        for (Element candidato : enlace.ownerDocument().select("article.atmc-card a[href]")) {
            if (destino.equals(candidato.absUrl("href"))) return candidato.closest("article.atmc-card");
        }
        return null;
    }

    static LocalDate fechaTarjetaAlcanza(Element enlace) {
        Element tarjeta = tarjetaAlcanza(enlace);
        if (tarjeta == null) return null;
        Element tiempo = tarjeta.selectFirst("time[datetime]");
        if (tiempo == null) return null;
        try {
            return LocalDate.parse(tiempo.attr("datetime").trim());
        } catch (Exception e) {
            return null;
        }
    }

    static String modalidadTarjetaAlcanza(Element enlace, String porTitulo) {
        Element tarjeta = tarjetaAlcanza(enlace);
        if (tarjeta == null) return porTitulo;
        switch (normalizarTexto(tarjeta.attr("data-modality"))) {
            case "trail running": return "Trail";
            case "senderismo": return "Senderismo";
            case "campo a traves": return "Campo a través";
            case "running":
                // Running puede ser también una prueba multideporte o de agua si el título lo dice.
                if (Arrays.asList("Triatlón", "Duatlón", "Acuatlón", "Natación").contains(porTitulo)) return porTitulo;
                return "Asfalto";
            default: return porTitulo;
        }
    }

    // Identidad compartida para deduplicación y persistencia: nombre + fecha + municipio.
    static String construirClaveEvento(String nombre, LocalDate fecha, String municipio) {
        if (nombre == null || fecha == null || municipio == null || municipio.trim().isEmpty()
                || normalizarTexto(municipio).equals("region de murcia")) return "";
        String nombreClave = claveNombreEvento(nombre);
        String municipioCanonico = detectarMunicipio(municipio);
        if (municipioCanonico == null || municipioCanonico.equals("Región de Murcia")) return "";
        String municipioClave = normalizarTexto(municipioCanonico).replaceAll("[^a-z0-9]", "");
        if (nombreClave.length() < 5 || municipioClave.isEmpty()) return "";
        return nombreClave + "|" + fecha + "|" + municipioClave;
    }


    // Identidad usada durante el rastreo. Con sede confirmada comparte la clave
    // nombre+fecha+municipio de Firestore; sin sede, solo deduplica la misma URL.
    static String construirClaveRegistro(String nombre, LocalDate fecha, String municipio, String href) {
        String claveEvento = construirClaveEvento(nombre, fecha, municipio);
        if (!claveEvento.isEmpty()) return "evento|" + claveEvento;
        if (href == null || href.trim().isEmpty()) return "";
        try {
            java.net.URI uri = java.net.URI.create(href.trim()).normalize();
            String host = uri.getHost();
            if (host == null) return "";
            String ruta = uri.getRawPath() == null ? "" : uri.getRawPath();
            while (ruta.length() > 1 && ruta.endsWith("/")) {
                ruta = ruta.substring(0, ruta.length() - 1);
            }
            return "url|" + host.toLowerCase(Locale.ROOT) + ruta;
        } catch (Exception urlInvalida) {
            return "";
        }
    }

    // Identificador determinista. Sin municipio fiable, la URL evita falsos duplicados
    // entre eventos distintos que comparten nombre y fecha pero tienen sede pendiente.
    static String construirIdDocumentoEvento(String claveEvento, String urlInscripcion) {
        if (claveEvento == null || claveEvento.isEmpty()) {
            if (urlInscripcion == null || urlInscripcion.trim().isEmpty()) return "";
            return "fuente_" + Integer.toUnsignedString(urlInscripcion.hashCode());
        }
        String idDeterminista = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(claveEvento.getBytes(StandardCharsets.UTF_8));
        return "evento_" + idDeterminista;
    }

    // Ignora el ordinal de edición y el año al comparar nombres de pruebas con
    // el mismo día y localidad (p. ej. "40 Subida..." frente a "XLVIII Subida...").
    static String claveNombreEvento(String titulo) {
        String nombre = normalizarTexto(titulo).replaceAll("\\b20\\d{2}\\b", " ").trim();
        nombre = nombre.replaceFirst("^(?:[ivxlcdm]{1,8}|\\d{1,3})\\s+(?=(?:carrera|cross|subida|media|maraton|trail|milla|san|ruta|vuelta|desafio|marcha|caminata|duatlon|triatlon|acuatlon|ciclismo|mtb|btt|hyrox|crossfit|10k|5k|21k|atletismo|natacion)\\b)", "");
        return nombre.replaceAll("[^a-z0-9]", "");
    }

    static boolean esEventoConocidoFueraDeMurcia(String titulo) {
        String nombre = normalizarTexto(titulo);
        return nombre.equals("carrera de navidad de callosa de segura 2026")
                || nombre.equals("xiii carrera de navidad vera 2026")
                || nombre.equals("i carrera popular san jeromin de benferri 2026")
                || nombre.equals("carrera y marcha de navidad san miguel de salinas 2026")
                || nombre.equals("gran premio de campo a traves villa de dolores")
                || (nombre.contains("san silvestre pilarena") && nombre.contains("2026"))
                || nombre.equals("xii carrera del pavo y papa noel");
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
        if (esEventoConocidoFueraDeMurcia(titulo)) {
            System.out.println("EVENTO_FUERA_DE_MURCIA_OMITIDO -> " + titulo);
            return;
        }
        href = normalizarUrlFicha(href);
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
            // La misma URL identifica la misma ficha; completar el cartel si otra lectura lo aporta.
            Object imagenAnterior = anterior.get("imagen");
            String imagenAnteriorTexto = imagenAnterior instanceof String ? (String) imagenAnterior : null;
            if (debeReemplazarCartel(imagenAnteriorTexto, imagen, titulo)) {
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
        // Reutilizar exactamente la misma identidad canónica que la persistencia.
        // Si falta una sede fiable, usar la URL como respaldo: dos pruebas sin municipio
        // no deben fusionarse solo porque compartan nombre y fecha.
        String claveEvento = construirClaveRegistro(titulo, fechaDetectada, municipio, href);
        if (claveEvento.isEmpty()) return;
        HashMap eventoPrevio = (HashMap) nombresVistos.get(claveEvento);
        if (eventoPrevio != null) {
            // Registrar discrepancias para revisión; no cambiar modalidad silenciosamente.
            String modalidadAnterior = String.valueOf(eventoPrevio.getOrDefault("modalidad", ""));
            if (modalidad != null && !modalidad.trim().isEmpty()
                    && !modalidadAnterior.trim().isEmpty()
                    && !normalizarTexto(modalidad).equals(normalizarTexto(modalidadAnterior))) {
                System.out.println("CONFLICTO_MODALIDAD_EVENTO -> " + titulo
                        + " | fecha=" + fechaDetectada
                        + " | municipio=" + municipio
                        + " | modalidades=" + modalidadAnterior + " / " + modalidad
                        + " | fuente=" + fuente + " | url=" + href);
            }
            // Coincidencia exacta de nombre, fecha y sede: completar solo los datos que falten.
            if ((eventoPrevio.get("municipio") == null || "Región de Murcia".equals(eventoPrevio.get("municipio")))
                    && municipio != null && !"Región de Murcia".equals(municipio)) {
                eventoPrevio.put("municipio", municipio);
                eventoPrevio.put("ciudad", municipio);
                eventoPrevio.put("lugar", municipio);
            }
            Object imagenAnterior = eventoPrevio.get("imagen");
            String imagenAnteriorTexto = imagenAnterior instanceof String ? (String) imagenAnterior : null;
            if (debeReemplazarCartel(imagenAnteriorTexto, imagen, titulo)) {
                eventoPrevio.put("imagen", imagen);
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
        // Si esta fuente no aporta cartel, omitir el campo: nunca borrar una imagen válida existente.
        if (imagen != null && (imagen.startsWith("https://") || imagen.startsWith("http://"))) {
            c.put("imagen", imagen);
        }
        c.put("actualizado_el", new Date().toInstant().toString());
        nombresVistos.put(claveEvento, c);
        mapaUnico.put(href, c);
    }

    private static String limpiarTituloCarrera(String raw) {
        if (raw == null) return "";
        String t = raw.replaceAll("\\s+", " ").trim();
        t = t.replaceFirst("(?i)^cartel\\s+de\\s+", "");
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

    static LocalDate parsearFecha(String texto, LocalDate hoy) {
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
        Element mejorCandidato = null;
        for (int i = 0; i < 8 && actual != null; i++) {
            String tag = actual.tagName();
            String clase = actual.className().toLowerCase(Locale.ROOT);
            String texto = actual.text().trim();
            int titulos = actual.select("h1, h2, h3, h4, h5, .titulo, .title, .event-title, .entry-title, .elementor-heading-title, td:first-child").size();
            boolean pareceTarjeta = tag.equals("tr") || tag.equals("article") || tag.equals("li")
                    || clase.matches(".*(card|event|carrera|item|prueba|row|box).*");

            // No subir hasta una fila/columna general que agrupe varias pruebas.
            if (pareceTarjeta && titulos == 1 && texto.length() <= 1400) return actual;
            if (titulos == 1 && texto.length() <= 900) mejorCandidato = actual;
            actual = actual.parent();
        }
        // Sin una tarjeta inequívoca, extraer el título del enlace y validar la ficha individual.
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

    private static boolean esFuenteAutorizada(String fuente) {
        String normalizada = normalizarTexto(fuente);
        return normalizada.equals("alcanza tu meta")
                || normalizada.equals("asuspuestos")
                || normalizada.equals("cruzando la meta")
                || normalizada.equals("dorsal21")
                || normalizada.equals("chiplevante")
                || normalizada.equals("maraton murcia")
                || normalizada.equals("linea de salida")
                || normalizada.equals("rockthesport");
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
                "pruebas deportivas", "eventos deportivos", "calendario deportivo",
                "competicion federada oficial"));
        return !genericos.contains(lower);
    }

    static String normalizarTexto(String texto) {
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
        Matcher label = Pattern.compile("(?i)(?:d[oó]nde|lugar|localidad|municipio|sede|ubicaci[oó]n)\\s*[:\\-]?\\s+([^|•;]{3,100})").matcher(ficha.text());
        while (label.find()) {
            String municipio = detectarMunicipio(label.group(1));
            if (!municipio.equals("Región de Murcia")) return municipio;
        }
        // En Dorsal21 y otras fuentes, la localidad puede aparecer como texto simple
        // dentro de la tarjeta, sin una clase HTML de ubicación. Limitar la búsqueda
        // a la tarjeta evita confundirla con localidades de otras pruebas de la página.
        String municipioEnTarjeta = detectarMunicipioUnicoEnTexto(ficha.text());
        if (!municipioEnTarjeta.equals("Región de Murcia")) return municipioEnTarjeta;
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
            Matcher label = Pattern.compile("(?i)(?:d[oó]nde|lugar|localidad|municipio|sede|ubicaci[oó]n|ciudad|venue|location)\\s*[:\\-]?\\s*([^<\\n|•;]{2,120})").matcher(html);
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
            Matcher etiquetaVisible = Pattern.compile("(?i)(?:d[oó]nde|localidad|municipio|localizaci[oó]n|ubicaci[oó]n|sede|ciudad|lugar(?: de salida| de la prueba| del evento)?|venue|location)\\s*[:\\-]?\\s*([^|•;]{2,140})").matcher(textoPrincipal);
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

    // Si un bloque contiene más de una localidad distinta, no asignar la primera por azar.
    static String detectarMunicipioUnicoEnTexto(String texto) {
        if (texto == null || texto.trim().isEmpty()) return "Región de Murcia";
        String normalizado = " " + normalizarTexto(texto) + " ";
        LinkedHashSet<String> encontrados = new LinkedHashSet<>();
        for (Object objeto : MUNICIPIOS_MURCIA) {
            String localidad = String.valueOf(objeto);
            String clave = normalizarTexto(localidad);
            if (clave.isEmpty() || !normalizado.contains(" " + clave + " ")) continue;
            String canonico = detectarMunicipio(localidad);
            if (canonico != null && !canonico.equals("Región de Murcia")) encontrados.add(canonico);
        }
        // "Murcia" puede aparecer como provincia junto a un municipio concreto.
        if (encontrados.size() > 1) encontrados.remove("Murcia");
        return encontrados.size() == 1 ? encontrados.iterator().next() : "Región de Murcia";
    }

    static String detectarMunicipio(String texto) {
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
        alias.put("algar el", "Cartagena");
        alias.put("san gines", "Murcia");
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
        // Barrios y pedanías que aparecen como sede en los cuatro calendarios.
        alias.put("gea y truyols", "Murcia");
        alias.put("santa cruz", "Murcia");
        alias.put("zeneta", "Murcia");
        alias.put("espinardo", "Murcia");
        alias.put("barqueros", "Murcia");
        alias.put("puente tocinos", "Murcia");
        alias.put("patino", "Murcia");
        alias.put("sangonera la verde", "Murcia");
        alias.put("torreaguera", "Murcia");
        alias.put("torreaguera", "Murcia");
        alias.put("canadas de san pedro", "Murcia");
        alias.put("alquerias", "Murcia");
        alias.put("beniajan", "Murcia");
        alias.put("los garres", "Murcia");
        alias.put("la arboleja", "Murcia");
        alias.put("la nora", "Murcia");
        alias.put("cabezo de torres", "Murcia");
        alias.put("el raal", "Murcia");
        alias.put("nonduermas", "Murcia");
        alias.put("santiago de la ribera", "San Javier");
        alias.put("pozo ale do", "San Javier");
        alias.put("pozo aledo", "San Javier");

        List claves = new ArrayList(alias.keySet());
        claves.sort((a, b) -> ((String) b).length() - ((String) a).length());
        for (Object obj : claves) {
            String clave = (String) obj;
            // Murcia se deja para el final: en "Lorca, Murcia" es la provincia, no la localidad.
            if (clave.equals("murcia")) continue;
            if (normalizado.contains(" " + clave + " ")) return (String) alias.get(clave);
        }
        // No asignar Murcia a municipios de Alicante/Almería que solo indiquen la provincia.
        if (normalizado.equals("murcia") || normalizado.startsWith("murcia ")) return "Murcia";
        return "Región de Murcia";
    }

    private static final Object[][] REGLAS_MODALIDAD = {
        {"Acuatlón", Pattern.compile("\\b(acuatl\\w*|aquathlon|aquatlon)\\b")},
        {"Triatlón", Pattern.compile("\\b(triatl\\w*|triathlon)\\b")},
        {"Duatlón", Pattern.compile("\\b(duatl\\w*|duathlon)\\b")},
        // "travesía" a secas es habitual en senderismo, trail y BTT: solo cuenta con "a nado".
        {"Natación", Pattern.compile("\\b(natacion|swimrun|aguas abiertas|travesia a nado|travesia nado|a nado)\\b")},
        {"CrossFit", Pattern.compile("\\b(crossfit|crosstraining|throwdown|wod)\\b")},
        {"HYROX", Pattern.compile("\\b(hyrox|hyroxx)\\b")},
        {"MTB", Pattern.compile("\\b(mtb|btt|xcm|xco|mountain bike|bicicleta de montana)\\b")},
        // "carretera" ya no basta: muchas carreras a pie salen "por carretera".
        {"Ciclismo de carretera", Pattern.compile("\\b(ciclismo|ciclista|ciclistas|cicloturista|cicloturistas|ciclocross|ciclosportiva|criterium|vuelta ciclista|gran fondo)\\b")},
        {"Trail", Pattern.compile("\\b(trail|montana|cxm|kilometro vertical|kv)\\b")},
        {"Campo a través", Pattern.compile("\\b(campo a traves|cross country|cross)\\b")},
        {"Senderismo", Pattern.compile("\\b(senderismo|ruta senderista|marcha senderista|caminata)\\b")},
        {"Atletismo", Pattern.compile("\\b(atletismo|pista)\\b")}
    };
    // Disciplinas que el texto completo de la tarjeta puede fijar sin ambigüedad.
    private static final Set<String> MODALIDADES_FIABLES_EN_TEXTO = new HashSet<>(
            Arrays.asList("Acuatlón", "Triatlón", "Duatlón", "Natación"));

    private static String clasificarModalidad(String normalizado, boolean soloFiables) {
        for (Object[] regla : REGLAS_MODALIDAD) {
            String modalidad = (String) regla[0];
            if (soloFiables && !MODALIDADES_FIABLES_EN_TEXTO.contains(modalidad)) continue;
            if (((Pattern) regla[1]).matcher(normalizado).find()) return modalidad;
        }
        return null;
    }

    // La modalidad se decide exclusivamente por el título de la prueba.
    // El texto adicional puede contener otras competiciones, patrocinadores o eslóganes.
    static String detectarModalidad(String titulo, String textoAdicional, String defecto) {
        String porTitulo = clasificarModalidad(normalizarTexto(titulo), false);
        return porTitulo != null ? porTitulo : defecto;
    }

    static String detectarModalidad(String titulo, String defecto) {
        return detectarModalidad(titulo, "", defecto);
    }
}