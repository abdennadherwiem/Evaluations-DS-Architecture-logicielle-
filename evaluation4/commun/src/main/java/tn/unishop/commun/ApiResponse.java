package tn.unishop.commun;

import java.util.LinkedHashMap;
import java.util.Map;

/** Réponse de l'API : code HTTP, corps (sérialisé en JSON) et en-têtes. */
public final class ApiResponse {
    private final int status;
    private final Object corps;
    private final Map<String, String> entetes = new LinkedHashMap<>();

    public ApiResponse(int status, Object corps) {
        this.status = status;
        this.corps = corps;
    }

    public ApiResponse entete(String nom, String valeur) {
        entetes.put(nom, valeur);
        return this;
    }

    public int getStatus() { return status; }
    public Object getCorps() { return corps; }
    public Map<String, String> getEntetes() { return entetes; }

    public String corpsJson() {
        return corps == null ? "" : Json.stringify(corps);
    }
}
