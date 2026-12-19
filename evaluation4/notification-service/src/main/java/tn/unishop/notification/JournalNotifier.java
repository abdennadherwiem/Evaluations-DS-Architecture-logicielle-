package tn.unishop.notification;

import tn.unishop.commun.Correlation;

import java.util.Map;
import java.util.logging.Logger;

/** Canal par défaut : la confirmation est écrite dans le journal Tomcat (catalina.log). */
public class JournalNotifier implements Notifier {
    private static final Logger LOG = Logger.getLogger(JournalNotifier.class.getName());

    @Override
    @SuppressWarnings("unchecked")
    public void envoyer(Map<String, Object> m) {
        Map<String, Object> client = (Map<String, Object>) m.get("client");
        LOG.info("[NOTIFICATION] Confirmation de la commande n° " + ApiFormat.entier(m.get("commandeId"))
                + " pour " + client.get("nom") + " <" + client.get("email") + ">, total "
                + ApiFormat.montant(m.get("montantTotal")) + " TND (corr=" + Correlation.courante() + ")");
    }

    @Override
    public String canal() { return "JOURNAL"; }
}
