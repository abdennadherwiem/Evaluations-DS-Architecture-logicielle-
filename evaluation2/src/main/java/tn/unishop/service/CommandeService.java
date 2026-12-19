package tn.unishop.service;

import tn.unishop.exception.RessourceIntrouvableException;
import tn.unishop.exception.ValidationException;
import tn.unishop.model.Client;
import tn.unishop.model.Commande;
import tn.unishop.model.CommandeRequest;
import tn.unishop.model.LigneDemandee;
import tn.unishop.model.ResultatCommande;
import tn.unishop.notification.NotificationService;
import tn.unishop.repository.CommandeRepository;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Cas d'utilisation « passer une commande » et consultation des commandes.
 *
 * Avant le refactoring, ces règles étaient réparties entre CommandeServlet
 * (validation du nom / e-mail, envoi du mail) et CommandeDAO (quantité, stock).
 * Elles sont désormais au même endroit, et partagées par l'interface web et l'API REST.
 */
public class CommandeService {

    private static final Logger LOG = Logger.getLogger(CommandeService.class.getName());
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    static final int QUANTITE_MAX_PAR_LIGNE = 100;

    private final CommandeRepository commandes;
    private final NotificationService notification;

    public CommandeService(CommandeRepository commandes, NotificationService notification) {
        this.commandes = commandes;
        this.notification = notification;
    }

    public ResultatCommande passerCommande(CommandeRequest demande) {
        valider(demande);

        Commande commande = commandes.enregistrer(
                new Client(null, demande.getNom().trim(), demande.getEmail().trim()), demande.getLignes());

        // Règle conservée de la version initiale : un échec de notification
        // n'annule PAS une commande déjà enregistrée.
        try {
            notification.envoyerConfirmation(commande);
            return new ResultatCommande(commande, true, "Confirmation envoyée (" + notification.canal() + ")");
        } catch (Exception | LinkageError e) {
            LOG.log(Level.WARNING, "Commande " + commande.getId() + " enregistrée, notification NON envoyée", e);
            return new ResultatCommande(commande, false,
                    "Commande enregistrée, mais la confirmation n'a pas pu être envoyée : " + e.getClass().getSimpleName());
        }
    }

    public List<Commande> listerCommandes() {
        return commandes.trouverToutes();
    }

    public List<Commande> commandesDuClient(String email) {
        if (email == null || !EMAIL.matcher(email.trim()).matches()) {
            throw new ValidationException("Adresse e-mail invalide : " + email);
        }
        return commandes.trouverParEmail(email);
    }

    public Commande trouverCommande(int id) {
        if (id <= 0) throw new ValidationException("Identifiant de commande invalide : " + id);
        return commandes.trouverParId(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Commande " + id + " introuvable"));
    }

    /** Toutes les erreurs sont collectées pour être renvoyées en une seule réponse. */
    void valider(CommandeRequest d) {
        List<String> erreurs = new ArrayList<>();
        if (d.getNom() == null || d.getNom().isBlank()) erreurs.add("Le nom est obligatoire");
        else if (d.getNom().trim().length() > 120) erreurs.add("Le nom dépasse 120 caractères");
        if (d.getEmail() == null || !EMAIL.matcher(d.getEmail().trim()).matches()) erreurs.add("L'adresse e-mail est invalide");
        else if (d.getEmail().trim().length() > 180) erreurs.add("L'adresse e-mail dépasse 180 caractères");
        if (d.getLignes().isEmpty()) erreurs.add("La commande doit contenir au moins un produit");

        Set<Integer> vus = new HashSet<>();
        for (LigneDemandee l : d.getLignes()) {
            if (l.getProduitId() <= 0) erreurs.add("Identifiant de produit invalide : " + l.getProduitId());
            else if (!vus.add(l.getProduitId())) erreurs.add("Le produit " + l.getProduitId() + " apparaît deux fois");
            if (l.getQuantite() < 1) erreurs.add("La quantité doit être supérieure à zéro (produit " + l.getProduitId() + ")");
            else if (l.getQuantite() > QUANTITE_MAX_PAR_LIGNE) erreurs.add("Quantité limitée à " + QUANTITE_MAX_PAR_LIGNE + " par produit");
        }
        if (!erreurs.isEmpty()) throw new ValidationException(erreurs);
    }
}
