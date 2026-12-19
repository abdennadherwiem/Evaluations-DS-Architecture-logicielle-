package tn.unishop.api;

import java.util.Collections;
import java.util.Map;

/**
 * Requête HTTP vue par l'API, indépendante de l'API Servlet.
 * Grâce à elle, ApiRouter peut être testé sans Tomcat, et servi par un autre serveur.
 */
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
}
