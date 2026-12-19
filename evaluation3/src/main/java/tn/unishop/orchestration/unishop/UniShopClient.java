package tn.unishop.orchestration.unishop;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Client des services REST de UniShop (évaluation 2), utilisé par les Service Tasks Java.
 * Les autres appels du processus passent par le connecteur http-connector de Camunda.
 *
 * Il ne contient AUCUNE règle métier : il envoie la requête HTTP et rend le code + le corps JSON.
 * Le choix de ce qu'il faut faire selon le code (201, 409...) appartient au processus.
 */
public class UniShopClient {

    /** Réponse brute d'un service UniShop. */
    public record Reponse(int status, String corps) {
        public boolean succes() { return status >= 200 && status < 300; }
    }

    private final String baseUrl;
    private final Duration timeout;
    private final HttpClient http;

    public UniShopClient(String baseUrl, int timeoutSecondes) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.timeout = Duration.ofSeconds(timeoutSecondes);
        this.http = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    public String getBaseUrl() { return baseUrl; }

    /** POST /api/commandes : passe une commande d'un produit. */
    public Reponse creerCommande(String nom, String email, long produitId, long quantite) throws IOException {
        String json = "{\"nom\":" + chaine(nom)
                + ",\"email\":" + chaine(email)
                + ",\"produitId\":" + produitId
                + ",\"quantite\":" + quantite + "}";
        return envoyer(HttpRequest.newBuilder(URI.create(baseUrl + "/commandes"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8)));
    }

    /** GET /api/commandes/{id} */
    public Reponse trouverCommande(long id) throws IOException {
        return envoyer(HttpRequest.newBuilder(URI.create(baseUrl + "/commandes/" + id)).GET());
    }

    /** GET /api/produits/{id} */
    public Reponse trouverProduit(long id) throws IOException {
        return envoyer(HttpRequest.newBuilder(URI.create(baseUrl + "/produits/" + id)).GET());
    }

    /** GET /api/health */
    public Reponse sante() throws IOException {
        return envoyer(HttpRequest.newBuilder(URI.create(baseUrl + "/health")).GET());
    }

    private Reponse envoyer(HttpRequest.Builder requete) throws IOException {
        try {
            HttpResponse<String> r = http.send(
                    requete.timeout(timeout).header("Accept", "application/json").build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new Reponse(r.statusCode(), r.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Appel UniShop interrompu", e);
        }
    }

    /** Chaîne JSON échappée (ou null). */
    static String chaine(String s) {
        if (s == null) return "null";
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> {
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
                }
            }
        }
        return b.append('"').toString();
    }
}
