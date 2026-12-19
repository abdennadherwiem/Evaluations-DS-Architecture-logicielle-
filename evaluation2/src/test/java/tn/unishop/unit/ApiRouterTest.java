package tn.unishop.unit;

import tn.unishop.api.ApiRequest;
import tn.unishop.api.ApiResponse;
import tn.unishop.api.ApiRouter;
import tn.unishop.api.Json;
import tn.unishop.support.Fixtures;
import tn.unishop.support.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static tn.unishop.support.Assert.*;

/** Routes, codes HTTP et format JSON de l'API, testés sans serveur. */
public class ApiRouterTest {

    private Fixtures f;
    private ApiRouter api;

    void avant() {
        f = new Fixtures();
        api = new ApiRouter(f.app);
    }

    private ApiResponse appel(String methode, String chemin, String corps) {
        return api.traiter(new ApiRequest(methode, chemin, Collections.emptyMap(), corps));
    }

    private ApiResponse appel(String methode, String chemin, Map<String, String> params) {
        return api.traiter(new ApiRequest(methode, chemin, params, null));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> objet(ApiResponse r) {
        return (Map<String, Object>) Json.parse(r.corpsJson());
    }

    @Test("GET /health → 200 UP")
    void health() {
        ApiResponse r = appel("GET", "/health", (String) null);
        assertEquals(200, r.getStatus());
        assertEquals("UP", objet(r).get("status"));
    }

    @Test("GET /produits et /produits?q= → 200")
    void produits() {
        assertEquals(4, ((List<?>) Json.parse(appel("GET", "/produits", (String) null).corpsJson())).size());
        ApiResponse r = appel("GET", "/produits", Collections.singletonMap("q", "audio"));
        assertEquals(1, ((List<?>) Json.parse(r.corpsJson())).size());
    }

    @Test("GET /produits/1 → 200 ; /produits/99 → 404 ; /produits/abc → 400")
    void produit() {
        assertEquals(200, appel("GET", "/produits/1", (String) null).getStatus());
        assertEquals(404, appel("GET", "/produits/99", (String) null).getStatus());
        assertEquals(400, appel("GET", "/produits/abc", (String) null).getStatus());
    }

    @Test("POST /commandes (format simple) → 201 + Location")
    void postSimple() {
        ApiResponse r = appel("POST", "/commandes",
                "{\"nom\":\"Amina\",\"email\":\"amina@exemple.tn\",\"produitId\":2,\"quantite\":3}");
        assertEquals(201, r.getStatus());
        assertEquals("/api/commandes/1", r.getEntetes().get("Location"));
        assertContains(r.corpsJson(), "\"montantTotal\":149.70");
    }

    @Test("POST /commandes (format lignes) → 201, 2 lignes")
    void postLignes() {
        ApiResponse r = appel("POST", "/commandes", "{\"nom\":\"Karim\",\"email\":\"karim@exemple.tn\","
                + "\"lignes\":[{\"produitId\":1,\"quantite\":1},{\"produitId\":3,\"quantite\":2}]}");
        assertEquals(201, r.getStatus());
        assertContains(r.corpsJson(), "\"montantTotal\":2037.00");
    }

    @Test("POST /commandes stock insuffisant → 409 Conflict")
    void conflit() {
        ApiResponse r = appel("POST", "/commandes",
                "{\"nom\":\"A\",\"email\":\"a@b.tn\",\"produitId\":1,\"quantite\":50}");
        assertEquals(409, r.getStatus());
        assertContains(r.corpsJson(), "Stock insuffisant");
    }

    @Test("POST /commandes invalide → 400 + détails ; JSON cassé → 400")
    void invalide() {
        ApiResponse r = appel("POST", "/commandes", "{\"nom\":\"\",\"email\":\"x\",\"produitId\":\"1\",\"quantite\":1.5}");
        assertEquals(400, r.getStatus());
        assertContains(r.corpsJson(), "doit être un nombre");
        assertEquals(400, appel("POST", "/commandes", "{\"nom\": ").getStatus());
    }

    @Test("GET /commandes, /commandes/{id}, ?email= après création")
    void lecture() {
        appel("POST", "/commandes", "{\"nom\":\"Amina\",\"email\":\"amina@exemple.tn\",\"produitId\":2,\"quantite\":1}");
        assertEquals(1, ((List<?>) Json.parse(appel("GET", "/commandes", (String) null).corpsJson())).size());
        assertEquals(200, appel("GET", "/commandes/1", (String) null).getStatus());
        assertEquals(404, appel("GET", "/commandes/2", (String) null).getStatus());
        ApiResponse r = appel("GET", "/commandes", Collections.singletonMap("email", "AMINA@exemple.tn"));
        assertEquals(1, ((List<?>) Json.parse(r.corpsJson())).size());
    }

    @Test("Méthode interdite → 405 + Allow ; route inconnue → 404")
    void erreursHttp() {
        ApiResponse r = appel("DELETE", "/produits/1", (String) null);
        assertEquals(405, r.getStatus());
        assertEquals("GET", r.getEntetes().get("Allow"));
        assertEquals(404, appel("GET", "/clients", (String) null).getStatus());
        assertEquals(404, appel("GET", "/produits/1/avis", (String) null).getStatus());
    }
}
