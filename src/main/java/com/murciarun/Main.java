package com.murciarun;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.SetOptions;
import com.google.firebase.cloud.FirestoreClient;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;

public class Main {

    public static void main(String[] args) {
        try {
            System.out.println("🚀 Conectando con Firebase...");

            InputStream serviceAccount = new FileInputStream("serviceAccountKey.json");

            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(serviceAccount))
                    .build();

            if (FirebaseApp.getApps().isEmpty()) {
                FirebaseApp.initializeApp(options);
            }

            Firestore db = FirestoreClient.getFirestore();

            System.out.println("🔍 Iniciando rastreo multi-portal en la Región de Murcia...");
            ArrayList carreras = extraerTodasLasCarreras();

            System.out.println("💾 Guardando " + carreras.size() + " competiciones en Firebase...");
            for (Object obj : carreras) {
                HashMap carrera = (HashMap) obj;
                String urlInscripcion = (String) carrera.get("url_inscripcion");

                if (urlInscripcion != null && !urlInscripcion.isEmpty()) {
                    // ID único basado en la URL para evitar duplicados
                    String docId = "carrera_" + Math.abs(urlInscripcion.hashCode());

                    db.collection("carreras")
                            .document(docId)
                            .set(carrera, SetOptions.merge())
                            .get();
                }
            }

            System.out.println("✅ ¡Proceso finalizado con éxito! Todas las webs han sido sincronizadas.");

        } catch (Exception e) {
            System.err.println("❌ Error general: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static ArrayList extraerTodasLasCarreras() {
        ArrayList lista = new ArrayList();

        // 1. Alcanza Tu Meta
        try {
            Document doc = Jsoup.connect("https://www.alcanzatumeta.es/carreras.php")
                    .userAgent("Mozilla/5.0").timeout(10000).get();
            for (Element el : doc.select(".evento-card, .carrera-item, article")) {
                String nombre = el.select(".titulo, h3, h2").text().trim();
                String link = el.select("a").attr("abs:href");
                if (!link.isEmpty()) {
                    HashMap c = new HashMap();
                    c.put("nombre", nombre.isEmpty() ? "Carrera Alcanza Tu Meta" : nombre);
                    c.put("url_inscripcion", link);
                    c.put("fuente", "Alcanza Tu Meta");
                    c.put("municipio", "Región de Murcia");
                    c.put("modalidad", "Asfalto");
                    c.put("actualizado_el", new Date().toString());
                    lista.add(c);
                }
            }
        } catch (Exception e) {
            System.out.println("⚠️ Aviso AlcanzaTuMeta: " + e.getMessage());
        }

        // 2. FAMU (Federación de Atletismo de la Región de Murcia)
        try {
            Document doc = Jsoup.connect("https://www.famu.es/")
                    .userAgent("Mozilla/5.0").timeout(10000).get();
            for (Element el : doc.select("a")) {
                String href = el.attr("abs:href");
                String text = el.text().trim();
                if ((href.contains("calendario") || href.contains("competicion") || href.contains("carrera")) && text.length() > 4) {
                    HashMap c = new HashMap();
                    c.put("nombre", text);
                    c.put("url_inscripcion", href);
                    c.put("fuente", "FAMU");
                    c.put("municipio", "Región de Murcia");
                    c.put("modalidad", "Asfalto");
                    c.put("actualizado_el", new Date().toString());
                    lista.add(c);
                }
            }
        } catch (Exception e) {
            System.out.println("⚠️ Aviso FAMU: " + e.getMessage());
        }

        // 3. Asuspuestos
        try {
            Document doc = Jsoup.connect("https://www.asuspuestos.es/")
                    .userAgent("Mozilla/5.0").timeout(10000).get();
            for (Element el : doc.select("a")) {
                String href = el.attr("abs:href");
                String text = el.text().trim();
                if ((href.contains("carrera") || href.contains("evento") || href.contains("inscripcion")) && text.length() > 5) {
                    HashMap c = new HashMap();
                    c.put("nombre", text);
                    c.put("url_inscripcion", href);
                    c.put("fuente", "Asuspuestos");
                    c.put("municipio", "Región de Murcia");
                    c.put("modalidad", "Asfalto");
                    c.put("actualizado_el", new Date().toString());
                    lista.add(c);
                }
            }
        } catch (Exception e) {
            System.out.println("⚠️ Aviso Asuspuestos: " + e.getMessage());
        }

        // 4. TriMurcia (Federación de Triatlón)
        try {
            Document doc = Jsoup.connect("https://trimurcia.es/")
                    .userAgent("Mozilla/5.0").timeout(10000).get();
            for (Element el : doc.select("a")) {
                String href = el.attr("abs:href");
                String text = el.text().trim();
                if ((href.contains("calendario") || href.contains("prueba") || href.contains("inscripcion")) && text.length() > 4) {
                    HashMap c = new HashMap();
                    c.put("nombre", text);
                    c.put("url_inscripcion", href);
                    c.put("fuente", "TriMurcia");
                    c.put("municipio", "Región de Murcia");
                    c.put("modalidad", "Triatlón");
                    c.put("actualizado_el", new Date().toString());
                    lista.add(c);
                }
            }
        } catch (Exception e) {
            System.out.println("⚠️ Aviso TriMurcia: " + e.getMessage());
        }

        // 5. Line de Salida
        try {
            Document doc = Jsoup.connect("https://www.lineadesalida.net/")
                    .userAgent("Mozilla/5.0").timeout(10000).get();
            for (Element el : doc.select("a")) {
                String href = el.attr("abs:href");
                String text = el.text().trim();
                if (!href.isEmpty() && text.length() > 5) {
                    HashMap c = new HashMap();
                    c.put("nombre", text);
                    c.put("url_inscripcion", href);
                    c.put("fuente", "Line de Salida");
                    c.put("municipio", "Región de Murcia");
                    c.put("modalidad", "Asfalto");
                    c.put("actualizado_el", new Date().toString());
                    lista.add(c);
                }
            }
        } catch (Exception e) {
            System.out.println("⚠️ Aviso LineDeSalida: " + e.getMessage());
        }

        // 6. Cruzando la Meta
        try {
            Document doc = Jsoup.connect("https://www.alcanzatumeta.es/")
                    .userAgent("Mozilla/5.0").timeout(10000).get();
            for (Element el : doc.select("a")) {
                String href = el.attr("abs:href");
                String text = el.text().trim();
                if (!href.isEmpty() && text.length() > 5 && (href.contains("prueba") || href.contains("carrera"))) {
                    HashMap c = new HashMap();
                    c.put("nombre", text);
                    c.put("url_inscripcion", href);
                    c.put("fuente", "Cruzando la Meta");
                    c.put("municipio", "Región de Murcia");
                    c.put("modalidad", "Asfalto");
                    c.put("actualizado_el", new Date().toString());
                    lista.add(c);
                }
            }
        } catch (Exception e) {
            System.out.println("⚠️ Aviso CruzandoLaMeta: " + e.getMessage());
        }

        // 7. Dorsal21
        try {
            Document doc = Jsoup.connect("https://www.dorsal21.com/")
                    .userAgent("Mozilla/5.0").timeout(10000).get();
            for (Element el : doc.select("a")) {
                String href = el.attr("abs:href");
                String text = el.text().trim();
                if ((href.contains("evento") || href.contains("carrera")) && text.length() > 4) {
                    HashMap c = new HashMap();
                    c.put("nombre", text);
                    c.put("url_inscripcion", href);
                    c.put("fuente", "Dorsal21");
                    c.put("municipio", "Región de Murcia");
                    c.put("modalidad", "Asfalto");
                    c.put("actualizado_el", new Date().toString());
                    lista.add(c);
                }
            }
        } catch (Exception e) {
            System.out.println("⚠️ Aviso Dorsal21: " + e.getMessage());
        }

        return lista;
    }
}