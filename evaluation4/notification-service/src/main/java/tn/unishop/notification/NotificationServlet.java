package tn.unishop.notification;

import jakarta.servlet.annotation.WebServlet;
import tn.unishop.commun.ApiException;
import tn.unishop.commun.ApiRequest;
import tn.unishop.commun.ApiResponse;
import tn.unishop.commun.Configuration;
import tn.unishop.commun.Correlation;
import tn.unishop.commun.RestServlet;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;

/**
 * Microservice NOTIFICATION — domaine « communication avec le client ».
 * Ne possède aucune donnée métier : il reçoit un message et l'envoie (journal ou e-mail).
 *
 *   GET  /api/health
 *   POST /api/notifications   (appelé par commande-service) → 202 Accepted
 *   GET  /api/notifications   historique des 100 derniers envois (preuve des échanges)
 */
@WebServlet(urlPatterns = "/api/*", loadOnStartup = 1)
public class NotificationServlet extends RestServlet {
    private static final long serialVersionUID = 1L;
    private static final int HISTORIQUE_MAX = 100;

    private transient Notifier notifier;
    private final Deque<Map<String, Object>> historique = new ConcurrentLinkedDeque<>();
    private final AtomicInteger compteur = new AtomicInteger();

    @Override
    public void init() {
        Configuration cfg = new Configuration("service.properties", "mail.properties");
        String user = cfg.lire("mail.username");
        String pass = cfg.lire("mail.password");
        if (user != null && pass != null) {
            notifier = new EmailNotifier(cfg.lire("mail.host", "smtp.gmail.com"),
                    Integer.parseInt(cfg.lire("mail.port", "587")), user, pass);
        } else {
            notifier = new JournalNotifier();
        }
        log().info("[notification-service] démarré — canal : " + notifier.canal());
    }

    @Override
    protected String nomService() { return "notification-service"; }

    @Override
    protected ApiResponse traiter(ApiRequest req) {
        String[] s = req.segments();
        String ressource = s.length == 0 ? "" : s[0];
        if ("health".equals(ressource)) {
            req.autoriser("GET");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("status", "UP");
            m.put("service", nomService());
            m.put("domaine", "Notifications clients");
            m.put("canal", notifier.canal());
            m.put("envois", compteur.get());
            return new ApiResponse(200, m);
        }
        if ("notifications".equals(ressource) && s.length == 1) {
            req.autoriser("GET", "POST");
            if ("GET".equals(req.getMethode())) return new ApiResponse(200, new ArrayList<>(historique));
            return envoyer(req.corpsObjet());
        }
        throw new ApiException(404, "Route inconnue : /api" + req.getChemin());
    }

    @SuppressWarnings("unchecked")
    private ApiResponse envoyer(Map<String, Object> m) {
        List<String> err = new ArrayList<>();
        if (!(m.get("commandeId") instanceof Number)) err.add("commandeId obligatoire");
        Object c = m.get("client");
        if (!(c instanceof Map) || ((Map<String, Object>) c).get("email") == null) err.add("client.email obligatoire");
        if (!err.isEmpty()) throw new ApiException(400, "Requête invalide", err);

        Map<String, Object> envoi = new LinkedHashMap<>();
        envoi.put("id", compteur.incrementAndGet());
        envoi.put("commandeId", ((Number) m.get("commandeId")).intValue());
        envoi.put("destinataire", ((Map<String, Object>) c).get("email"));
        envoi.put("canal", notifier.canal());
        envoi.put("date", LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString());
        envoi.put("correlationId", Correlation.courante());
        try {
            notifier.envoyer(m);
            envoi.put("statut", "ENVOYEE");
        } catch (Exception | LinkageError e) {
            log().log(Level.WARNING, "[notification-service] échec d'envoi pour la commande " + m.get("commandeId"), e);
            envoi.put("statut", "ECHEC");
            envoi.put("erreur", e.getClass().getSimpleName());
        }
        historique.addFirst(envoi);
        while (historique.size() > HISTORIQUE_MAX) historique.removeLast();
        if ("ECHEC".equals(envoi.get("statut"))) {
            throw new ApiException(502, "Envoi de la notification impossible", String.valueOf(envoi.get("erreur")));
        }
        return new ApiResponse(202, envoi);
    }
}
