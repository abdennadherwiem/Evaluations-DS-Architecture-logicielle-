package tn.unishop.commande;

import tn.unishop.commun.HttpJson;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Client REST de catalogue-service.
 * commande-service ne lit JAMAIS la table Produit : il passe toujours par l'API du catalogue.
 */
public class CatalogueClient {
    private final HttpJson http;

    public CatalogueClient(String url) {
        this.http = new HttpJson("catalogue-service", url);
    }

    /** POST /api/reservations → réservation (id, lignes avec nom et prix figés, montantTotal). Erreurs 400/404/409 propagées. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> reserver(List<int[]> lignes) {
        List<Map<String, Object>> l = new ArrayList<>();
        for (int[] x : lignes) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("produitId", x[0]);
            m.put("quantite", x[1]);
            l.add(m);
        }
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("lignes", l);
        return (Map<String, Object>) http.post("/api/reservations", corps).ouLeverErreur("catalogue-service").json();
    }

    /** POST /api/reservations/{id}/confirmation */
    public void confirmer(int reservationId, int commandeId) {
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("commandeId", commandeId);
        http.post("/api/reservations/" + reservationId + "/confirmation", corps).ouLeverErreur("catalogue-service");
    }

    /** DELETE /api/reservations/{id} — compensation : le stock est rendu. */
    public void annuler(int reservationId) {
        http.delete("/api/reservations/" + reservationId).ouLeverErreur("catalogue-service");
    }

    public boolean vivant() { return http.vivant(); }
}
