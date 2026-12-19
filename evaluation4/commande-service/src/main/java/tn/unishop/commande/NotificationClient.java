package tn.unishop.commande;

import tn.unishop.commun.HttpJson;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/** Client REST de notification-service (délai court : la notification n'est pas critique). */
public class NotificationClient {
    private final HttpJson http;

    public NotificationClient(String url) {
        this.http = new HttpJson("notification-service", url, Duration.ofSeconds(3));
    }

    /**
     * POST /api/notifications → 202. Lève une ApiException si le service est arrêté ou en erreur.
     * Contrat du message : { commandeId, client{nom,email}, montantTotal, lignes[] }.
     */
    public void envoyer(Map<String, Object> commande) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("type", "COMMANDE_ENREGISTREE");
        message.put("commandeId", commande.get("id"));
        message.put("client", commande.get("client"));
        message.put("montantTotal", commande.get("montantTotal"));
        message.put("lignes", commande.get("lignes"));
        http.post("/api/notifications", message).ouLeverErreur("notification-service");
    }

    public boolean vivant() { return http.vivant(); }
}
