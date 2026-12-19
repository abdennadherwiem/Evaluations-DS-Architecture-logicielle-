package tn.unishop.commun;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Erreur renvoyée par un microservice : code HTTP + message + détails.
 * Elle voyage aussi entre services : un 409 du catalogue redevient un 409 dans commande-service.
 */
public class ApiException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final int status;
    private final List<String> details;
    private final Map<String, String> entetes = new LinkedHashMap<>();

    public ApiException(int status, String message, String... details) {
        this(status, message, Arrays.asList(details));
    }

    public ApiException(int status, String message, List<String> details) {
        super(message);
        this.status = status;
        this.details = details;
    }

    public ApiException avecEntete(String nom, String valeur) {
        entetes.put(nom, valeur);
        return this;
    }

    public int getStatus() { return status; }
    public List<String> getDetails() { return details; }
    public Map<String, String> getEntetes() { return entetes; }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", status);
        m.put("erreur", getMessage());
        if (details != null && !details.isEmpty()) m.put("details", details);
        return m;
    }
}
