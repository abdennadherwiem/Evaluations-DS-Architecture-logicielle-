package tn.unishop.exception;

/** Stock insuffisant pour la quantité demandée → HTTP 409 Conflict. */
public class StockInsuffisantException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public StockInsuffisantException(String message) { super(message); }

    public StockInsuffisantException(String message, Throwable cause) { super(message, cause); }
}
