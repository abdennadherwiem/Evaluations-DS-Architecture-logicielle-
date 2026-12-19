package tn.unishop.gateway;

import tn.unishop.commun.Configuration;
import tn.unishop.commun.HttpJson;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Registre des microservices connus de la passerelle et table de routage.
 * (Équivalent minimal d'un « service registry » : les adresses viennent de la configuration.)
 */
public final class Services {
    public static final String ATTRIBUT = "unishop.services";

    public final HttpJson catalogue;
    public final HttpJson commande;
    public final HttpJson notification;

    /** Première partie du chemin /api/… → microservice responsable. */
    private final Map<String, HttpJson> routes = new LinkedHashMap<>();

    public Services(Configuration cfg) {
        catalogue = new HttpJson("catalogue-service", cfg.lire("catalogue.url", "http://localhost:8586/catalogue-service"));
        commande = new HttpJson("commande-service", cfg.lire("commande.url", "http://localhost:8586/commande-service"));
        notification = new HttpJson("notification-service", cfg.lire("notification.url", "http://localhost:8586/notification-service"));
        routes.put("produits", catalogue);
        routes.put("categories", catalogue);
        routes.put("commandes", commande);
        routes.put("notifications", notification);
        // /api/reservations n'est PAS publié : c'est une interface interne entre commande-service et catalogue-service.
    }

    public HttpJson route(String premierSegment) {
        return routes.get(premierSegment);
    }

    public Map<String, HttpJson> tous() {
        Map<String, HttpJson> m = new LinkedHashMap<>();
        m.put("catalogue-service", catalogue);
        m.put("commande-service", commande);
        m.put("notification-service", notification);
        return m;
    }

    public Map<String, String> tableDeRoutage() {
        Map<String, String> m = new LinkedHashMap<>();
        routes.forEach((k, v) -> m.put("/api/" + k + "/**", v.getService() + "  (" + v.getUrlDeBase() + ")"));
        return m;
    }
}
