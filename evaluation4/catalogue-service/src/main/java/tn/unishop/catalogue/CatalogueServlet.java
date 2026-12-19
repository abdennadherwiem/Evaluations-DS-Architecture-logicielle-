package tn.unishop.catalogue;

import jakarta.servlet.annotation.WebServlet;
import tn.unishop.commun.ApiException;
import tn.unishop.commun.ApiRequest;
import tn.unishop.commun.ApiResponse;
import tn.unishop.commun.Configuration;
import tn.unishop.commun.Db;
import tn.unishop.commun.RestServlet;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Microservice CATALOGUE — domaine « produits et stock ».
 *
 *   GET    /api/health
 *   GET    /api/produits[?q=terme]          catalogue / recherche
 *   GET    /api/produits/{id}
 *   GET    /api/categories
 *   POST   /api/reservations                réserver le stock (appelé par commande-service)
 *   GET    /api/reservations/{id}
 *   POST   /api/reservations/{id}/confirmation   la commande est enregistrée
 *   DELETE /api/reservations/{id}           compensation : rendre le stock
 */
@WebServlet(urlPatterns = "/api/*", loadOnStartup = 1)
public class CatalogueServlet extends RestServlet {
    private static final long serialVersionUID = 1L;

    private transient Db db;
    private transient CatalogueRepository repo;

    @Override
    public void init() {
        db = new Db(new Configuration("service.properties"));
        repo = new CatalogueRepository(db);
        log().info("[catalogue-service] démarré — base : " + db.getUrl());
    }

    @Override
    protected String nomService() { return "catalogue-service"; }

    @Override
    protected ApiResponse traiter(ApiRequest req) {
        String[] s = req.segments();
        String ressource = s.length == 0 ? "" : s[0];
        switch (ressource) {
            case "health": {
                req.autoriser("GET");
                Map<String, Object> m = new LinkedHashMap<>();
                boolean base = db.disponible();
                m.put("status", base ? "UP" : "DOWN");
                m.put("service", nomService());
                m.put("domaine", "Produits, catégories, stock");
                m.put("base", base ? "catalogue_db : OK" : "catalogue_db : injoignable");
                return new ApiResponse(base ? 200 : 503, m);
            }
            case "categories":
                req.autoriser("GET");
                return new ApiResponse(200, repo.categories());
            case "produits":
                req.autoriser("GET");
                if (s.length == 1) {
                    String q = req.parametre("q");
                    if (q != null && q.trim().length() > 80) throw new ApiException(400, "Requête invalide", "Terme de recherche trop long");
                    return new ApiResponse(200, repo.produits(q));
                }
                if (s.length == 2) return new ApiResponse(200, repo.produit(entierPositif(s[1], "produit")));
                break;
            case "reservations":
                if (s.length == 1) {
                    req.autoriser("POST");
                    Map<String, Object> r = repo.reserver(lignes(req.corpsObjet()));
                    return new ApiResponse(201, r).entete("Location", "/api/reservations/" + r.get("id"));
                }
                int id = entierPositif(s[1], "réservation");
                if (s.length == 2) {
                    req.autoriser("GET", "DELETE");
                    return new ApiResponse(200, "GET".equals(req.getMethode()) ? repo.reservation(id) : repo.annuler(id));
                }
                if (s.length == 3 && "confirmation".equals(s[2])) {
                    req.autoriser("POST");
                    List<String> err = new ArrayList<>();
                    Object cmd = req.getCorps() == null || req.getCorps().isBlank() ? null : req.corpsObjet().get("commandeId");
                    Integer commandeId = entierJson(cmd, "commandeId", err);
                    if (!err.isEmpty()) throw new ApiException(400, "Requête invalide", err);
                    return new ApiResponse(200, repo.confirmer(id, commandeId));
                }
                break;
            default:
        }
        throw new ApiException(404, "Route inconnue : /api" + req.getChemin());
    }

    /** { "lignes": [ { "produitId": 1, "quantite": 2 }, … ] } */
    @SuppressWarnings("unchecked")
    private static List<int[]> lignes(Map<String, Object> corps) {
        List<String> err = new ArrayList<>();
        List<int[]> res = new ArrayList<>();
        Object l = corps.get("lignes");
        if (!(l instanceof List) || ((List<Object>) l).isEmpty()) {
            throw new ApiException(400, "Requête invalide", "Au moins une ligne est obligatoire");
        }
        Set<Integer> vus = new HashSet<>();
        for (Object o : (List<Object>) l) {
            if (!(o instanceof Map)) { err.add("Ligne invalide"); continue; }
            Map<String, Object> m = (Map<String, Object>) o;
            Integer p = entierJson(m.get("produitId"), "produitId", err);
            Integer q = entierJson(m.get("quantite"), "quantite", err);
            if (p == null || q == null) { if (p == null && q == null) err.add("produitId et quantite obligatoires"); continue; }
            if (q < 1 || q > 100) err.add("Quantité invalide pour le produit " + p + " (1 à 100)");
            if (!vus.add(p)) err.add("Produit " + p + " présent plusieurs fois");
            res.add(new int[]{p, q});
        }
        if (!err.isEmpty()) throw new ApiException(400, "Requête invalide", err);
        return res;
    }
}
