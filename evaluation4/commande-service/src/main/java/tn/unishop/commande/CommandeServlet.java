package tn.unishop.commande;

import jakarta.servlet.annotation.WebServlet;
import tn.unishop.commun.ApiException;
import tn.unishop.commun.ApiRequest;
import tn.unishop.commun.ApiResponse;
import tn.unishop.commun.Configuration;
import tn.unishop.commun.Db;
import tn.unishop.commun.RestServlet;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Microservice COMMANDE — domaine « clients et commandes ».
 *
 *   GET  /api/health                 état du service, de sa base et des services dont il dépend
 *   POST /api/commandes              passer une commande (1 ou plusieurs produits) → 201 + Location
 *   GET  /api/commandes[?email=…]    lister
 *   GET  /api/commandes/{id}         détail
 */
@WebServlet(urlPatterns = "/api/*", loadOnStartup = 1)
public class CommandeServlet extends RestServlet {
    private static final long serialVersionUID = 1L;

    private transient Db db;
    private transient CatalogueClient catalogue;
    private transient NotificationClient notification;
    private transient CommandeService service;

    @Override
    public void init() {
        Configuration cfg = new Configuration("service.properties");
        db = new Db(cfg);
        catalogue = new CatalogueClient(cfg.lire("catalogue.url", "http://localhost:8586/catalogue-service"));
        notification = new NotificationClient(cfg.lire("notification.url", "http://localhost:8586/notification-service"));
        service = new CommandeService(new CommandeRepository(db), catalogue, notification);
        log().info("[commande-service] démarré — base : " + db.getUrl() + " ; catalogue : "
                + cfg.lire("catalogue.url", "?") + " ; notification : " + cfg.lire("notification.url", "?"));
    }

    @Override
    protected String nomService() { return "commande-service"; }

    @Override
    protected ApiResponse traiter(ApiRequest req) {
        String[] s = req.segments();
        String ressource = s.length == 0 ? "" : s[0];
        if ("health".equals(ressource)) {
            req.autoriser("GET");
            boolean base = db.disponible();
            Map<String, Object> deps = new LinkedHashMap<>();
            deps.put("catalogue-service", catalogue.vivant() ? "UP" : "DOWN");
            deps.put("notification-service", notification.vivant() ? "UP" : "DOWN");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("status", base ? "UP" : "DOWN");
            m.put("service", nomService());
            m.put("domaine", "Clients et commandes");
            m.put("base", base ? "commande_db : OK" : "commande_db : injoignable");
            m.put("dependances", deps);
            return new ApiResponse(base ? 200 : 503, m);
        }
        if ("commandes".equals(ressource)) {
            if (s.length == 1) {
                req.autoriser("GET", "POST");
                if ("GET".equals(req.getMethode())) return new ApiResponse(200, service.lister(req.parametre("email")));
                Map<String, Object> r = service.passerCommande(req.corpsObjet());
                Object id = ((Map<?, ?>) r.get("commande")).get("id");
                return new ApiResponse(201, r).entete("Location", "/api/commandes/" + id);
            }
            if (s.length == 2) {
                req.autoriser("GET");
                return new ApiResponse(200, service.trouver(entierPositif(s[1], "commande")));
            }
        }
        throw new ApiException(404, "Route inconnue : /api" + req.getChemin());
    }
}
