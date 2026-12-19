package tn.unishop.orchestration;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Faux service UniShop pour les tests : même contrat REST que l'API de l'évaluation 2
 * (mêmes URL, mêmes champs JSON, mêmes codes HTTP), sans Tomcat ni MySQL.
 *
 * Produits : 1 Ordinateur portable 1899.00 (stock 12) · 2 Souris sans fil 49.90 (40)
 *            3 Clavier USB 69.00 (25) : POST renvoie 409 (stock vendu entre-temps)
 *            4 Casque audio 119.50 (18) · 99 : inexistant (404) · 500 : service en panne (503)
 * POST /commandes avec un e-mail sans « @ » → 400.
 */
public class FauxServeurUniShop {

    record Produit(long id, String nom, double prix, long stock) { }

    private static final Map<Long, Produit> PRODUITS = Map.of(
            1L, new Produit(1, "Ordinateur portable", 1899.00, 12),
            2L, new Produit(2, "Souris sans fil", 49.90, 40),
            3L, new Produit(3, "Clavier USB", 69.00, 25),
            4L, new Produit(4, "Casque audio", 119.50, 18));

    private final HttpServer serveur;
    private final AtomicInteger sequence = new AtomicInteger();
    private final Map<Long, Double> commandes = new ConcurrentHashMap<>();
    final AtomicInteger postsRecus = new AtomicInteger();

    public FauxServeurUniShop() throws IOException {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/UniShopV2/api", this::traiter);
        serveur.start();
    }

    public String url() {
        return "http://127.0.0.1:" + serveur.getAddress().getPort() + "/UniShopV2/api";
    }

    public void arreter() { serveur.stop(0); }

    private void traiter(HttpExchange ex) throws IOException {
        String chemin = ex.getRequestURI().getPath().substring("/UniShopV2/api".length());
        String methode = ex.getRequestMethod();
        try {
            if (chemin.startsWith("/produits/") && methode.equals("GET")) {
                long id = Long.parseLong(chemin.substring("/produits/".length()));
                if (id == 500) { repondre(ex, 503, erreur(503, "Base de données indisponible")); return; }
                Produit p = PRODUITS.get(id);
                if (p == null) { repondre(ex, 404, erreur(404, "Produit introuvable : " + id)); return; }
                repondre(ex, 200, String.format(Locale.ROOT,
                        "{\"id\":%d,\"nom\":\"%s\",\"description\":\"...\",\"prix\":%.2f,\"categorie\":\"Test\",\"stock\":%d,\"disponible\":true}",
                        p.id(), p.nom(), p.prix(), p.stock()));
            } else if (chemin.equals("/commandes") && methode.equals("POST")) {
                postsRecus.incrementAndGet();
                String corps = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                long produitId = nombre(corps, "produitId");
                long quantite = nombre(corps, "quantite");
                String email = texte(corps, "email");
                Produit p = PRODUITS.get(produitId);
                if (email == null || !email.contains("@")) {
                    repondre(ex, 400, "{\"status\":400,\"erreur\":\"Requête invalide\",\"details\":[\"L'adresse e-mail est invalide\"]}");
                } else if (p == null) {
                    repondre(ex, 404, erreur(404, "Produit introuvable : " + produitId));
                } else if (produitId == 3 || quantite > p.stock()) {
                    repondre(ex, 409, erreur(409, "Stock insuffisant pour " + p.nom()));
                } else {
                    long id = sequence.incrementAndGet();
                    double total = Math.round(p.prix() * quantite * 100.0) / 100.0;
                    commandes.put(id, total);
                    repondre(ex, 201, String.format(Locale.ROOT,
                            "{\"commande\":{\"id\":%d,\"client\":{\"id\":%d,\"nom\":\"x\",\"email\":\"%s\"},\"statut\":\"EN_ATTENTE\",\"montantTotal\":%.2f,\"lignes\":[]},"
                                    + "\"notification\":{\"envoyee\":true,\"message\":\"Confirmation envoyée (JOURNAL)\"}}",
                            id, id, email, total));
                }
            } else if (chemin.startsWith("/commandes/") && methode.equals("GET")) {
                long id = Long.parseLong(chemin.substring("/commandes/".length()));
                Double total = commandes.get(id);
                if (total == null) { repondre(ex, 404, erreur(404, "Commande introuvable : " + id)); return; }
                repondre(ex, 200, String.format(Locale.ROOT,
                        "{\"id\":%d,\"statut\":\"EN_ATTENTE\",\"montantTotal\":%.2f,\"lignes\":[]}", id, total));
            } else {
                repondre(ex, 404, erreur(404, "Route inconnue"));
            }
        } catch (RuntimeException e) {
            repondre(ex, 500, erreur(500, e.toString()));
        }
    }

    private static String erreur(int status, String message) {
        return "{\"status\":" + status + ",\"erreur\":\"" + message + "\"}";
    }

    private static long nombre(String json, String champ) {
        Matcher m = Pattern.compile("\"" + champ + "\"\\s*:\\s*(-?\\d+)").matcher(json);
        return m.find() ? Long.parseLong(m.group(1)) : 0;
    }

    private static String texte(String json, String champ) {
        Matcher m = Pattern.compile("\"" + champ + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    private static void repondre(HttpExchange ex, int status, String json) throws IOException {
        byte[] b = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json;charset=UTF-8");
        ex.sendResponseHeaders(status, b.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(b); }
    }
}
