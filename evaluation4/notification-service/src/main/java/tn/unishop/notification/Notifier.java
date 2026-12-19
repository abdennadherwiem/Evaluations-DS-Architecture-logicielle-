package tn.unishop.notification;

import java.util.Map;

/** Canal d'envoi (journal ou e-mail). */
public interface Notifier {
    void envoyer(Map<String, Object> message) throws Exception;
    String canal();
}
