package tn.unishop.integration;

import tn.unishop.api.ApiRouter;
import tn.unishop.api.Json;
import tn.unishop.support.Fixtures;
import tn.unishop.support.ServeurHttpDeTest;
import tn.unishop.support.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import static tn.unishop.support.Assert.*;

/**
 * Scénario complet par de vraies requêtes HTTP, et vérification de l'effet
 * sur chaque composant (repository produits, repository commandes, notification).
 */
public class ApiHttpIntegrationTest {

    private Fixtures f;
    private ServeurHttpDeTest serveur;
    private final HttpClient http = HttpClient.newHttpClient();

    void avant() throws Exception {
        f = new Fixtures();
        serveur = new ServeurHttpDeTest(new ApiRouter(f.app));
    }

    void apres() {
        serveur.close();
    }

    private HttpResponse<String> get(String chemin) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(serveur.base() + chemin)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String chemin, String json) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(serveur.base() + chemin))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test("Scénario client : catalogue → détail → commande → consultation (HTTP réel)")
    @SuppressWarnings("unchecked")
    void scenario() throws Exception {
        HttpResponse<String> catalogue = get("/produits");
        assertEquals(200, catalogue.statusCode());
        assertContains(catalogue.headers().firstValue("Content-Type").orElse(""), "application/json");
        assertEquals(4, ((List<Object>) Json.parse(catalogue.body())).size());

        assertEquals(200, get("/produits/4").statusCode());

        HttpResponse<String> cmd = post("/commandes",
                "{\"nom\":\"Hélène\",\"email\":\"helene@exemple.tn\",\"produitId\":4,\"quantite\":2}");
        assertEquals(201, cmd.statusCode());
        assertEquals("/api/commandes/1", cmd.headers().firstValue("Location").orElse(null));
        Map<String, Object> corps = (Map<String, Object>) Json.parse(cmd.body());
        Map<String, Object> commande = (Map<String, Object>) corps.get("commande");
        assertEquals("Hélène", ((Map<String, Object>) commande.get("client")).get("nom"));
        assertEquals(239.0, commande.get("montantTotal"));

        assertEquals(200, get("/commandes/1").statusCode());
        assertEquals(1, ((List<Object>) Json.parse(get("/commandes?email=helene%40exemple.tn").body())).size());
    }

    @Test("Échanges entre composants : le POST décrémente le stock et déclenche la notification")
    void echangesComposants() throws Exception {
        post("/commandes", "{\"nom\":\"Amina\",\"email\":\"amina@exemple.tn\",\"produitId\":3,\"quantite\":5}");
        assertEquals(20, f.produits.trouverParId(3).get().getStock());
        assertEquals(1, f.commandes.trouverToutes().size());
        assertEquals(1, f.notification.recues.size());
        assertContains(get("/produits/3").body(), "\"stock\":20");
    }

    @Test("Codes d'erreur via HTTP : 400, 404, 405, 409")
    void erreurs() throws Exception {
        assertEquals(400, post("/commandes", "{\"nom\":\"\"}").statusCode());
        assertEquals(404, get("/produits/999").statusCode());
        assertEquals(405, http.send(HttpRequest.newBuilder(URI.create(serveur.base() + "/produits"))
                .DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(409, post("/commandes",
                "{\"nom\":\"A\",\"email\":\"a@b.tn\",\"produitId\":1,\"quantite\":99}").statusCode());
    }
}
