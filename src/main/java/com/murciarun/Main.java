package com.murciarun;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.SetOptions;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.cloud.FirestoreClient;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.io.FileInputStream;
import java.io.InputStream;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Main {

    private static final List<String> MUNICIPIOS_MURCIA = Arrays.asList(
            "Ãguilas", "Aguilas", "Lorca", "Cartagena", "Murcia", "Molina de Segura",
            "Alcantarilla", "MazarrÃ³n", "Mazarron", "Cieza", "Yecla", "Jumilla",
            "Totana", "Caravaca de la Cruz", "Caravaca", "San Javier", "San Pedro del Pinatar",
            "Torre-Pacheco", "Torre Pacheco", "Las Torres de Cotillas", "Alhama de Murcia",
            "Alhama", "La UniÃ³n", "La Union", "Archena", "Mula", "Fuente Ãlamo",
            "Santomera", "Los AlcÃ¡zares", "Los Alcazares", "Puerto Lumbreras",
            "CehegÃ­n", "Cehegin", "AbarÃ¡n", "Abaran", "Bullas", "Beniel", "Calasparra",
            "Fortuna", "Moratalla", "Blanca", "Librilla", "Pliego", "Ricote", "OjÃ³s", "Ulea",
            "Cabo de Palos", "La Manga", "El Algar", "Pozo Estrecho", "RoldÃ¡n", "Sucina"
    );

    private static final List<String> TEXTOS_BASURA = Arrays.asList(
            "inscrÃ­bete", "inscribete", "inscribirme", "inscripciÃ³n", "inscripcion",
            "reglamento", "resultados", "clasificaciones", "ver mÃ¡s", "leer mÃ¡s",
            "entradas recientes", "calendario", "inicio", "contacto", "aviso legal",
            "polÃ­tica de privacidad", "cookies", "noticias", "mÃ¡s info", "mas info"
    );

    public static void main(String[] args) {
        try {
            System.out.println("ðŸš€ Conectando con Firebase...");
            InputStream serviceAccount = new FileInputStream("serviceAccountKey.json");

            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(serviceAccount))
                    .build();

            if (FirebaseApp.getApps().isEmpty()) {
                FirebaseApp.initializeApp(options);
            }

            Firestore db = FirestoreClient.getFirestore();

            System.out.println("ðŸ§¹ Limpiando registros antiguos o basura en Firestore...");
            for (QueryDocumentSnapshot doc : db.collection("carreras").get().get().getDocuments()) {
                doc.getReference().delete().get();
            }

            System.out.println("ðŸ” Iniciando rastreo multi-portal en la RegiÃ³n de Murcia...");
            List> carreras = extraerTodasLasCarreras();

            System.out.println("ðŸ’¾ Guardando " + carreras.size() + " competiciones limpias en Firebase...");
            for (Map<String, Object> carrera : carreras) {
                String urlInscripcion = (String) carrera.get("url_inscripcion");
                if (urlInscripcion != null && !urlInscripcion.isEmpty()) {
                    String docId = "carrera_" + Math.abs(urlInscripcion.hashCode());
                    db.collection("carreras")
                            .document(docId)
                            .set(carrera, SetOptions.merge())
                            .get();
                }
            }

            System.out.println("âœ… Â¡Proceso finalizado con Ã©xito! Total sincronizado: " + carreras.size());

        } catch (Exception e) {
            System.err.println("âŒ Error general: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static List> extraerTodasLasCarreras() {
        Map<String, Map<String, Object>> mapaUnico = new LinkedHashMap<>();

        rastrearPortal(mapaUnico, "https://www.alcanzatumeta.es/carreras.php", "Alcanza Tu Meta", "Asfalto",
                new String[]{"/evento", "/carrera", "id="});

        rastrearPortal(mapaUnico, "https://www.cruzandolameta.es/carreras/", "Cruzando la Meta", "Asfalto",
                new String[]{"/ver/", "/carrera/", "/evento/"});

        rastrearPortal(mapaUnico, "https://www.dorsal21.com/eventos/", "Dorsal21", "Asfalto",
                new String[]{"/evento/", "/carrera/"});

        rastrearPortal(mapaUnico, "https://www.famu.es/calendario/", "FAMU", "Asfalto",
                new String[]{"/competicion", "/evento", "/calendario/", "2026", "2027"});

        rastrearPortal(mapaUnico, "https://www.asuspuestos.com/eventos", "Asuspuestos", "Asfalto",
                new String[]{"/evento/", "/carrera/"});

        rastrearPortal(mapaUnico, "https://trimurcia.es/calendario/", "TriMurcia", "TriatlÃ³n",
                new String[]{"/evento/", "/prueba/", "/competicion/", "triatlon", "duatlon"});

        rastrearPortal(mapaUnico, "https://www.lineadesalida.net/", "LÃ­nea de Salida", "Asfalto",
                new String[]{"/carrera/", "/evento/", "/inscripcion/"});

        return new ArrayList<>(mapaUnico.values());
    }

    private static void rastrearPortal(Map<String, Map<String, Object>> mapaUnico,
                                       String urlPortal,
                                       String fuente,
                                       String modalidadPorDefecto,
                                       String[] patronesUrl) {
        try {
            Document doc = Jsoup.connect(urlPortal)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .timeout(15000)
                    .get();

            for (Element a : doc.select("a[href]")) {
                String href = a.attr("abs:href").trim();
                if (!href.startsWith("http") || href.equals(urlPortal) || href.contains("#")) continue;

                boolean coincidePatron = false;
                for (String p : patronesUrl) {
                    if (href.toLowerCase().contains(p)) {
                        coincidePatron = true;
                        break;
                    }
                }
                if (!coincidePatron) continue;

                String textoEnlace = a.text().trim();
                Element contenedor = obtenerContenedorFicha(a);
                String textoCompleto = contenedor != null ? contenedor.text().trim() : textoEnlace;

                String titulo = extraerTituloReal(a, contenedor, textoEnlace);
                if (!esTituloValido(titulo)) continue;

                String municipio = detectarMunicipio(titulo + " " + textoCompleto);
                String fecha = detectarFecha(titulo + " " + textoCompleto);
                String modalidad = detectarModalidad(titulo, modalidadPorDefecto);

                if (!mapaUnico.containsKey(href)) {
                    Map<String, Object> c = new HashMap<>();
                    c.put("nombre", titulo);
                    c.put("url_inscripcion", href);
                    c.put("url", href);
                    c.put("fuente", fuente);
                    c.put("municipio", municipio);
                    c.put("fecha", fecha);
                    c.put("modalidad", modalidad);
                    c.put("actualizado_el", new Date().toString());
                    mapaUnico.put(href, c);
                }
            }
            System.out.println("âœ” " + fuente + " procesado.");
        } catch (Exception e) {
            System.out.println("âš ï¸ Aviso " + fuente + ": " + e.getMessage());
        }
    }

    private static Element obtenerContenedorFicha(Element a) {
        Element actual = a.parent();
        for (int i = 0; i < 4 && actual != null; i++) {
            String tag = actual.tagName();
            if (tag.equals("tr") || tag.equals("article") || tag.equals("li") ||
                actual.className().toLowerCase().matches(".*(card|event|carrera|item|prueba|row).*")) {
                return actual;
            }
            actual = actual.parent();
        }
        return a.parent();
    }

    private static String extraerTituloReal(Element a, Element contenedor, String textoEnlace) {
        String lower = textoEnlace.toLowerCase();
        boolean esBotonGenerico = TEXTOS_BASURA.stream().anyMatch(b -> lower.equals(b) || lower.startsWith(b));

        if (!esBotonGenerico && textoEnlace.length() >= 6) {
            return limpiarTexto(textoEnlace);
        }

        if (contenedor != null) {
            for (Element heading : contenedor.select("h1, h2, h3, h4, .titulo, .title, strong, td:first-child")) {
                String cand = heading.text().trim();
                String candLower = cand.toLowerCase();
                if (cand.length() >= 6 && TEXTOS_BASURA.stream().noneMatch(candLower::equals)) {
                    return limpiarTexto(cand);
                }
            }
        }
        return "";
    }

    private static boolean esTituloValido(String titulo) {
        if (titulo == null || titulo.length() < 6) return false;
        String lower = titulo.toLowerCase().trim();
        for (String basura : TEXTOS_BASURA) {
            if (lower.equals(basura) || lower.startsWith(basura + " ")) return false;
        }
        return true;
    }

    private static String limpiarTexto(String texto) {
        return texto.replaceAll("\\s+", " ").trim();
    }

    private static String detectarMunicipio(String texto) {
        for (String muni : MUNICIPIOS_MURCIA) {
            Pattern p = Pattern.compile("\\b" + Pattern.quote(muni) + "\\b", Pattern.CASE_INSENSITIVE);
            if (p.matcher(texto).find()) {
                if (muni.equalsIgnoreCase("Aguilas")) return "Ãguilas";
                if (muni.equalsIgnoreCase("Mazarron")) return "MazarrÃ³n";
                if (muni.equalsIgnoreCase("La Union")) return "La UniÃ³n";
                if (muni.equalsIgnoreCase("Cehegin")) return "CehegÃ­n";
                if (muni.equalsIgnoreCase("Abaran")) return "AbarÃ¡n";
                if (muni.equalsIgnoreCase("Los Alcazares")) return "Los AlcÃ¡zares";
                return muni;
            }
        }
        return "RegiÃ³n de Murcia";
    }

    private static String detectarFecha(String texto) {
        Matcher m1 = Pattern.compile("\\b(\\d{1,2}[/\\-]\\d{1,2}[/\\-]\\d{2,4})\\b").matcher(texto);
        if (m1.find()) return m1.group(1);

        Matcher m2 = Pattern.compile("\\b(\\d{1,2}\\s+(?:de\\s+)?(?:ene|feb|mar|abr|may|jun|jul|ago|sep|oct|nov|dic)[a-z]*(?:\\s+(?:de\\s+)?\\d{4})?)\\b", Pattern.CASE_INSENSITIVE).matcher(texto);
        if (m2.find()) return m2.group(1);

        return "Fecha por confirmar";
    }

    private static String detectarModalidad(String titulo, String defecto) {
        String lower = titulo.toLowerCase();
        if (lower.contains("triatl")) return "TriatlÃ³n";
        if (lower.contains("duatl")) return "DuatlÃ³n";
        if (lower.contains("trail") || lower.contains("montaÃ±a") || lower.contains("cxm")) return "Trail";
        return defecto;
    }
}
