package tn.unishop.commun;

import java.util.Collections;
import java.util.Map;

/** Requête HTTP reçue par un microservice, indépendante de l'API Servlet. */
public final class ApiRequest {
    private final String methode;
    private final String chemin;            // relatif à /api : "/produits/3"
    private final Map<String, String> parametres;
    private final String corps;

    public ApiRequest(String methode, String chemin, Map<String, String> parametres, String corps) {
        this.methode = methode.toUpperCase();
        String c = chemin == null || chemin.isEmpty() ? "/" : chemin;
        while (c.length() > 1 && c.endsWith("/")) c = c.substring(0, c.length() - 1);
        this.chemin = c;
        this.parametres = parametres == null ? Collections.emptyMap() : parametres;
        this.corps = corps;
    }

    public String getMethode() { return methode; }
    public String getChemin() { return chemin; }
    public String parametre(String nom) { return parametres.get(nom); }
    public String getCorps() { return corps; }

    /** Segments du chemin : "/produits/3" → ["produits", "3"]. */
    public String[] segments() {
        return "/".equals(chemin) ? new String[0] : chemin.substring(1).split("/");
    }

    /** Vérifie la méthode HTTP ; sinon 405 avec l'en-tête Allow. */
    public void autoriser(String... methodes) {
        for (String m : methodes) if (m.equals(methode)) return;
        throw new ApiException(405, "Méthode " + methode + " non autorisée (autorisées : " + String.join(", ", methodes) + ")")
                .avecEntete("Allow", String.join(", ", methodes));
    }

    /** Corps JSON obligatoire de type objet. */
    public Map<String, Object> corpsObjet() {
        try {
            return Json.parseObjet(corps);
        } catch (Json.JsonException e) {
            throw new ApiException(400, "JSON invalide", e.getMessage());
        }
    }
}
