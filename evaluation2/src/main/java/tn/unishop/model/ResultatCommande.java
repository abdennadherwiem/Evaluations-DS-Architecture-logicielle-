package tn.unishop.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** Résultat du traitement d'une commande : la commande enregistrée + l'état de la notification. */
public final class ResultatCommande {
    private final Commande commande;
    private final boolean notificationEnvoyee;
    private final String messageNotification;

    public ResultatCommande(Commande commande, boolean notificationEnvoyee, String messageNotification) {
        this.commande = commande;
        this.notificationEnvoyee = notificationEnvoyee;
        this.messageNotification = messageNotification;
    }

    public Commande getCommande() { return commande; }
    public boolean isNotificationEnvoyee() { return notificationEnvoyee; }
    public String getMessageNotification() { return messageNotification; }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("commande", commande.toMap());
        Map<String, Object> n = new LinkedHashMap<>();
        n.put("envoyee", notificationEnvoyee);
        n.put("message", messageNotification);
        m.put("notification", n);
        return m;
    }
}
