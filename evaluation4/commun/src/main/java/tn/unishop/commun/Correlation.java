package tn.unishop.commun;

import java.util.UUID;

/**
 * Identifiant de corrélation (en-tête X-Correlation-Id).
 * Créé par la passerelle (ou le premier service appelé), puis transmis à chaque appel
 * inter-services : on peut ainsi suivre une même commande dans les journaux des 4 services.
 */
public final class Correlation {
    public static final String ENTETE = "X-Correlation-Id";
    private static final ThreadLocal<String> COURANTE = new ThreadLocal<>();

    private Correlation() { }

    public static String demarrer(String recue) {
        String id = recue == null || recue.isBlank() ? UUID.randomUUID().toString().substring(0, 8) : recue.trim();
        COURANTE.set(id);
        return id;
    }

    public static String courante() {
        String id = COURANTE.get();
        return id == null ? "-" : id;
    }

    public static void terminer() {
        COURANTE.remove();
    }
}
