package tn.unishop.exception;

import java.util.Collections;
import java.util.List;

/** Données d'entrée invalides → HTTP 400. */
public class ValidationException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private final List<String> details;

    public ValidationException(String message) {
        this(Collections.singletonList(message));
    }

    public ValidationException(List<String> details) {
        super(String.join(" ; ", details));
        this.details = Collections.unmodifiableList(new java.util.ArrayList<>(details));
    }

    public List<String> getDetails() { return details; }
}
