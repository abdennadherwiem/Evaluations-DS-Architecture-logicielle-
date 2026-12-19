package tn.unishop.commun;

/** Un microservice distant ne répond pas (arrêté, délai dépassé) → HTTP 503. */
public class ServiceIndisponibleException extends ApiException {
    private static final long serialVersionUID = 1L;
    private final String service;

    public ServiceIndisponibleException(String service, String cause) {
        super(503, "Service " + service + " indisponible", cause);
        this.service = service;
    }

    public String getService() { return service; }
}
