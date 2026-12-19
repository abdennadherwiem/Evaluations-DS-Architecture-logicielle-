package tn.unishop.commun;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.logging.Logger;

/**
 * Client REST synchrone utilisé pour les appels ENTRE microservices.
 * - délais courts (connexion 2 s, réponse 5 s) : un service lent ne bloque pas les autres indéfiniment ;
 * - transmet l'identifiant de corrélation ;
 * - transforme une absence de réponse en ServiceIndisponibleException (503).
 */
public final class HttpJson {
    private static final Logger LOG = Logger.getLogger(HttpJson.class.getName());

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(2))
            .proxy(HttpClient.Builder.NO_PROXY)
            .build();

    private final String service;     // nom du service appelé (pour les messages)
    private final String urlDeBase;   // ex. http://localhost:8586/catalogue-service
    private final Duration delai;

    public HttpJson(String service, String urlDeBase, Duration delai) {
        this.service = service;
        this.urlDeBase = urlDeBase.endsWith("/") ? urlDeBase.substring(0, urlDeBase.length() - 1) : urlDeBase;
        this.delai = delai;
    }

    public HttpJson(String service, String urlDeBase) {
        this(service, urlDeBase, Duration.ofSeconds(5));
    }

    public String getService() { return service; }
    public String getUrlDeBase() { return urlDeBase; }

    /** Réponse brute d'un autre service. */
    public static final class Reponse {
        public final int status;
        public final String texte;
        public final HttpResponse<byte[]> brute;

        Reponse(HttpResponse<byte[]> r) {
            this.brute = r;
            this.status = r.statusCode();
            this.texte = new String(r.body(), StandardCharsets.UTF_8);
        }

        public Object json() {
            return texte.isBlank() ? null : Json.parse(texte);
        }

        public boolean succes() { return status >= 200 && status < 300; }

        /** Si l'autre service a répondu une erreur, on la propage telle quelle (même code, même message). */
        @SuppressWarnings("unchecked")
        public Reponse ouLeverErreur(String service) {
            if (succes()) return this;
            String message = "Erreur " + status + " de " + service;
            java.util.List<String> details = java.util.List.of();
            try {
                Object j = json();
                if (j instanceof java.util.Map) {
                    java.util.Map<String, Object> m = (java.util.Map<String, Object>) j;
                    if (m.get("erreur") != null) message = String.valueOf(m.get("erreur"));
                    if (m.get("details") instanceof java.util.List) {
                        details = new java.util.ArrayList<>();
                        for (Object o : (java.util.List<Object>) m.get("details")) details.add(String.valueOf(o));
                    }
                }
            } catch (RuntimeException ignore) { }
            throw new ApiException(status == 503 ? 503 : status >= 500 ? 502 : status, message, details);
        }
    }

    public Reponse get(String chemin) {
        return envoyer("GET", chemin, null);
    }

    public Reponse post(String chemin, Object corps) {
        return envoyer("POST", chemin, corps == null ? "" : Json.stringify(corps));
    }

    public Reponse delete(String chemin) {
        return envoyer("DELETE", chemin, null);
    }

    /** Appel générique (utilisé tel quel par la passerelle pour relayer une requête). */
    public Reponse envoyer(String methode, String chemin, String corpsJson) {
        String url = urlDeBase + chemin;
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                .timeout(delai)
                .header("Accept", "application/json")
                .header(Correlation.ENTETE, Correlation.courante());
        if (corpsJson != null) {
            b.header("Content-Type", "application/json; charset=UTF-8")
             .method(methode, HttpRequest.BodyPublishers.ofString(corpsJson, StandardCharsets.UTF_8));
        } else {
            b.method(methode, HttpRequest.BodyPublishers.noBody());
        }
        long t0 = System.currentTimeMillis();
        try {
            HttpResponse<byte[]> r = CLIENT.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
            LOG.info("  → appel " + service + " : " + methode + " " + chemin + " → " + r.statusCode()
                    + " (" + (System.currentTimeMillis() - t0) + " ms, corr=" + Correlation.courante() + ")");
            // Une erreur qui n'est pas du JSON ne vient pas du microservice lui-même : c'est le serveur
            // (ex. Tomcat répond 404 en HTML quand l'application est arrêtée / non déployée).
            boolean json = r.headers().firstValue("Content-Type").orElse("").contains("json");
            if (!json && (r.statusCode() == 404 || r.statusCode() >= 500)) {
                LOG.warning("  → appel " + service + " : application non déployée ou arrêtée (HTTP " + r.statusCode() + ")");
                throw new ServiceIndisponibleException(service, "Application arrêtée ou non déployée (HTTP " + r.statusCode() + " du serveur)");
            }
            return new Reponse(r);
        } catch (HttpTimeoutException e) {
            LOG.warning("  → appel " + service + " : délai dépassé (" + url + ")");
            throw new ServiceIndisponibleException(service, "Délai de réponse dépassé");
        } catch (ConnectException e) {
            LOG.warning("  → appel " + service + " : connexion refusée (" + url + ")");
            throw new ServiceIndisponibleException(service, "Connexion refusée");
        } catch (IOException e) {
            LOG.warning("  → appel " + service + " : " + e);
            throw new ServiceIndisponibleException(service, e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceIndisponibleException(service, "Appel interrompu");
        }
    }

    /** Petit test de vie (GET /api/health avec un délai court). */
    public boolean vivant() {
        try {
            HttpRequest r = HttpRequest.newBuilder(URI.create(urlDeBase + "/api/health"))
                    .timeout(Duration.ofSeconds(2)).header(Correlation.ENTETE, Correlation.courante()).GET().build();
            return CLIENT.send(r, HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
