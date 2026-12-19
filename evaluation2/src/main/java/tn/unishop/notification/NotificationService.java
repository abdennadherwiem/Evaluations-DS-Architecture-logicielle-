package tn.unishop.notification;

import tn.unishop.model.Commande;

/**
 * Envoi de la confirmation d'une commande.
 * Avant : EmailService était une classe statique appelée directement par la servlet,
 * impossible à remplacer (ni pour les tests, ni pour un autre canal : SMS, file de messages...).
 */
public interface NotificationService {

    /** Envoie la confirmation. Lève une exception en cas d'échec. */
    void envoyerConfirmation(Commande commande) throws Exception;

    /** Nom lisible du canal ("EMAIL", "JOURNAL") pour /api/health. */
    String canal();
}
