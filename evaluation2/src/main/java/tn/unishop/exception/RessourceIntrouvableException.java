package tn.unishop.exception;

/** Ressource absente (produit, commande) → HTTP 404. */
public class RessourceIntrouvableException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public RessourceIntrouvableException(String message) { super(message); }

    public RessourceIntrouvableException(String message, Throwable cause) { super(message, cause); }
}
