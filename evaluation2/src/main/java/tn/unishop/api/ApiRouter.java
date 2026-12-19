package tn.unishop.api;

import tn.unishop.config.AppContext;
import tn.unishop.exception.DonneesIndisponiblesException;
import tn.unishop.exception.RessourceIntrouvableException;
import tn.unishop.exception.StockInsuffisantException;
import tn.unishop.exception.ValidationException;
import tn.unishop.model.Commande;
import tn.unishop.model.CommandeRequest;
import tn.unishop.model.LigneDemandee;
import tn.unishop.model.Produit;
import tn.unishop.model.ResultatCommande;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * API REST de UniShop : routes, conversion JSON ↔ objets métier, codes HTTP.
 *
 *   GET  /api/health
 *   GET  /api/produits              ?q=terme (recherche nom / catégorie)
 *   GET  /api/produits/{id}
 *   GET  /api/categories
 *   POST /api/commandes             → 201 + Location
 *   GET  /api/commandes             ?email=client@exemple.com
 *   GET  /api/commandes/{id}
 *
 * Aucune règle métier ici : tout est délégué à CatalogueService / CommandeService.
 */
public class ApiRouter {

    private static final Logger LOG = Logger.getLogger(ApiRouter.class.getName());

    private final AppContext app;

    public ApiRouter(AppContext app) {
        this.app = app;
    }

    public ApiResponse traiter(ApiRequest req) {
        try {
            if ("OPTIONS".equals(req.getMethode())) return new ApiResponse(204, null);
            return router(req);
        } catch (ValidationException e) {
            return erreur(400, "Requête invalide", e.getDetails());
        } catch (Json.JsonException e) {
            return erreur(400, "JSON invalide", Collections.singletonList(e.getMessage()));
        } catch (RessourceIntrouvableException e) {
            return erreur(404, e.getMessage(), null);
        } catch (MethodeNonAutorisee e) {
            return erreur(405, e.getMessage(), null).entete("Allow", e.autorisees);
        } catch (StockInsuffisantException e) {
            return erreur(409, e.getMessage(), null);
        } catch (DonneesIndisponiblesException e) {
            LOG.log(Level.SEVERE, "[API] base de données indisponible", e);
            return erreur(503, "Base de données indisponible", Collections.singletonList(e.getMessage()));
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "[API] erreur inattendue", e);
            return erreur(500, "Erreur interne du serveur", null);
        }
    }

    private ApiResponse router(ApiRequest req) {
        String[] s = req.getChemin().substring(1).split("/");
        String ressource = s[0];
        String id = s.length > 1 ? s[1] : null;
        if (s.length > 2) throw new RessourceIntrouvableException("Route inconnue : /api" + req.getChemin());

        switch (ressource) {
            case "health":
                if (id != null) break;
                autoriser(req, "GET");
                Map<String, Object> etat = new LinkedHashMap<>();
                etat.put("status", "UP");
                etat.put("application", "UniShop API");
                etat.put("version", "2.0");
                etat.put("stockage", app.stockage());
                etat.put("notification", app.canalNotification());
                return ok(etat);

            case "categories":
                if (id != null) break;
                autoriser(req, "GET");
                return ok(app.catalogue().categories());

            case "produits":
                autoriser(req, "GET");
                if (id != null) return ok(app.catalogue().trouverProduit(entier(id, "produit")).toMap());
                List<Produit> produits = app.catalogue().rechercher(req.parametre("q"));
                List<Map<String, Object>> liste = new ArrayList<>();
                for (Produit p : produits) liste.add(p.toMap());
                return ok(liste);

            case "commandes":
                if (id != null) {
                    autoriser(req, "GET");
                    return ok(app.commandes().trouverCommande(entier(id, "commande")).toMap());
                }
                autoriser(req, "GET, POST");
                if ("POST".equals(req.getMethode())) {
                    ResultatCommande r = app.commandes().passerCommande(lireCommande(Json.parseObjet(req.getCorps())));
                    return new ApiResponse(201, r.toMap())
                            .entete("Location", "/api/commandes/" + r.getCommande().getId());
                }
                String email = req.parametre("email");
                List<Commande> commandes = email == null || email.isBlank()
                        ? app.commandes().listerCommandes()
                        : app.commandes().commandesDuClient(email);
                List<Map<String, Object>> lc = new ArrayList<>();
                for (Commande c : commandes) lc.add(c.toMap());
                return ok(lc);

            default:
                break;
        }
        throw new RessourceIntrouvableException("Route inconnue : /api" + req.getChemin());
    }

    /**
     * Deux formats acceptés :
     *   { "nom": "...", "email": "...", "produitId": 1, "quantite": 2 }
     *   { "nom": "...", "email": "...", "lignes": [ {"produitId": 1, "quantite": 2}, ... ] }
     */
    @SuppressWarnings("unchecked")
    static CommandeRequest lireCommande(Map<String, Object> json) {
        List<String> erreurs = new ArrayList<>();
        String nom = texte(json.get("nom"));
        String email = texte(json.get("email"));
        List<LigneDemandee> lignes = new ArrayList<>();

        Object brut = json.get("lignes");
        if (brut != null) {
            if (!(brut instanceof List)) {
                erreurs.add("Le champ 'lignes' doit être un tableau");
            } else {
                int i = 1;
                for (Object o : (List<Object>) brut) {
                    if (!(o instanceof Map)) { erreurs.add("La ligne " + i + " doit être un objet"); continue; }
                    Map<String, Object> l = (Map<String, Object>) o;
                    Integer p = entierJson(l.get("produitId"), "lignes[" + i + "].produitId", erreurs);
                    Integer q = entierJson(l.get("quantite"), "lignes[" + i + "].quantite", erreurs);
                    if (p != null && q != null) lignes.add(new LigneDemandee(p, q));
                    i++;
                }
            }
        } else if (json.containsKey("produitId") || json.containsKey("quantite")) {
            Integer p = entierJson(json.get("produitId"), "produitId", erreurs);
            Integer q = entierJson(json.get("quantite"), "quantite", erreurs);
            if (p != null && q != null) lignes.add(new LigneDemandee(p, q));
        }
        if (!erreurs.isEmpty()) throw new ValidationException(erreurs);
        return new CommandeRequest(nom, email, lignes);
    }

    private static String texte(Object o) {
        return o == null ? null : o.toString();
    }

    private static Integer entierJson(Object o, String champ, List<String> erreurs) {
        if (o == null) { erreurs.add("Le champ '" + champ + "' est obligatoire"); return null; }
        if (!(o instanceof Number)) { erreurs.add("Le champ '" + champ + "' doit être un nombre"); return null; }
        double d = ((Number) o).doubleValue();
        if (d != Math.floor(d) || Math.abs(d) > Integer.MAX_VALUE) {
            erreurs.add("Le champ '" + champ + "' doit être un entier"); return null;
        }
        return (int) d;
    }

    private static int entier(String segment, String quoi) {
        try {
            return Integer.parseInt(segment);
        } catch (NumberFormatException e) {
            throw new ValidationException("Identifiant de " + quoi + " invalide : " + segment);
        }
    }

    private static ApiResponse ok(Object corps) {
        return new ApiResponse(200, corps);
    }

    private static ApiResponse erreur(int status, String message, List<String> details) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", status);
        m.put("erreur", message);
        if (details != null) m.put("details", details);
        return new ApiResponse(status, m);
    }

    private static void autoriser(ApiRequest req, String methodes) {
        for (String m : methodes.split(",\\s*")) if (m.equals(req.getMethode())) return;
        throw new MethodeNonAutorisee(req.getMethode(), methodes);
    }

    private static final class MethodeNonAutorisee extends RuntimeException {
        private static final long serialVersionUID = 1L;
        final String autorisees;

        MethodeNonAutorisee(String methode, String autorisees) {
            super("Méthode " + methode + " non autorisée (autorisées : " + autorisees + ")");
            this.autorisees = autorisees;
        }
    }
}
