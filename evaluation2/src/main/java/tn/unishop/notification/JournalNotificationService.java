package tn.unishop.notification;

import tn.unishop.model.Commande;

import java.util.logging.Logger;

/** Notification simulée : écrit la confirmation dans les logs (Tomcat : logs/catalina.*.log). */
public class JournalNotificationService implements NotificationService {

    private static final Logger LOG = Logger.getLogger(JournalNotificationService.class.getName());

    @Override
    public void envoyerConfirmation(Commande commande) {
        LOG.info("[NOTIFICATION] Confirmation de la commande n° " + commande.getId() + " pour "
                + commande.getClient().getNom() + " <" + commande.getClient().getEmail() + ">, total "
                + commande.getMontantTotal() + " TND");
    }

    @Override
    public String canal() {
        return "JOURNAL";
    }
}
