package tn.unishop.exception;

/** Erreur technique d'accès aux données (MySQL arrêté, SQL invalide) → HTTP 503. */
public class DonneesIndisponiblesException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public DonneesIndisponiblesException(String message) { super(message); }

    public DonneesIndisponiblesException(String message, Throwable cause) { super(message, cause); }
}
