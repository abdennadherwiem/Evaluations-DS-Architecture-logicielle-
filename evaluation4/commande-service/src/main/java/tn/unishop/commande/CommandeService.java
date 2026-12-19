package tn.unishop.commande;

import tn.unishop.commun.ApiException;
import tn.unishop.commun.RestServlet;
import tn.unishop.commun.ServiceIndisponibleException;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Cas d'utilisation « passer une commande », orchestré entre 3 services (saga par orchestration) :
 *
 *   1. valider la demande                                       (local)
 *   2. réserver le stock          → catalogue-service           POST   /api/reservations
 *   3. enregistrer la commande                                   (transaction locale commande_db)
 *        └─ échec → COMPENSATION   → catalogue-service           DELETE /api/reservations/{id}
 *   4. confirmer la réservation   → catalogue-service           POST   /api/reservations/{id}/confirmation
 *   5. notifier le client         → notification-service        POST   /api/notifications
 *        └─ échec toléré : la commande reste enregistrée (règle de l'évaluation 2)
 */
public class CommandeService {
    private static final Logger LOG = Logger.getLogger(CommandeService.class.getName());
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final CommandeRepository repo;
    private final CatalogueClient catalogue;
    private final NotificationClient notification;

    public CommandeService(CommandeRepository repo, CatalogueClient catalogue, NotificationClient notification) {
        this.repo = repo;
        this.catalogue = catalogue;
        this.notification = notification;
    }

    public Map<String, Object> passerCommande(Map<String, Object> demande) {
        // 1. validation
        String nom = texte(demande.get("nom"));
        String email = texte(demande.get("email"));
        List<int[]> lignes = valider(nom, email, demande);

        // 2. réservation du stock (catalogue-service décide : 404 / 409 propagés tels quels)
        Map<String, Object> reservation = catalogue.reserver(lignes);
        int reservationId = ((Number) reservation.get("id")).intValue();

        // 3. enregistrement local, avec compensation en cas d'échec
        int commandeId;
        try {
            commandeId = repo.enregistrer(nom.trim(), email.trim(), reservation);
        } catch (SQLException | RuntimeException e) {
            LOG.log(Level.WARNING, "[commande-service] enregistrement impossible → compensation de la réservation " + reservationId, e);
            String etatStock;
            try {
                catalogue.annuler(reservationId);
                etatStock = "réservation " + reservationId + " annulée, stock rendu";
            } catch (ApiException ex) {
                etatStock = "ATTENTION : réservation " + reservationId + " non annulée (" + ex.getMessage() + ")";
            }
            LOG.warning("[commande-service] compensation : " + etatStock);
            throw new ApiException(503, "Commande non enregistrée (base commande_db indisponible)", etatStock);
        }

        // 4. confirmation de la réservation (non bloquante : la commande existe déjà)
        Map<String, Object> resa = new LinkedHashMap<>();
        resa.put("id", reservationId);
        try {
            catalogue.confirmer(reservationId, commandeId);
            resa.put("statut", "CONFIRMEE");
        } catch (ApiException e) {
            LOG.warning("[commande-service] confirmation de la réservation " + reservationId + " impossible : " + e.getMessage());
            resa.put("statut", "RESERVEE");
        }

        Map<String, Object> commande = repo.parId(commandeId);

        // 5. notification (échec toléré)
        Map<String, Object> notif = new LinkedHashMap<>();
        try {
            notification.envoyer(commande);
            notif.put("envoyee", true);
            notif.put("message", "Confirmation transmise à notification-service");
        } catch (ServiceIndisponibleException e) {
            notif.put("envoyee", false);
            notif.put("message", "notification-service indisponible : commande enregistrée quand même");
        } catch (ApiException e) {
            notif.put("envoyee", false);
            notif.put("message", "Notification en échec : " + e.getMessage());
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("commande", commande);
        res.put("reservation", resa);
        res.put("notification", notif);
        return res;
    }

    public List<Map<String, Object>> lister(String email) {
        if (email == null) return repo.toutes();
        if (!EMAIL.matcher(email.trim()).matches()) throw new ApiException(400, "Requête invalide", "Adresse e-mail invalide : " + email);
        return repo.parEmail(email);
    }

    public Map<String, Object> trouver(int id) {
        return repo.parId(id);
    }

    // ------------------------------------------------------------------ validation (règles de l'évaluation 2)

    @SuppressWarnings("unchecked")
    private static List<int[]> valider(String nom, String email, Map<String, Object> d) {
        List<String> err = new ArrayList<>();
        if (nom == null || nom.isBlank()) err.add("Le nom est obligatoire");
        else if (nom.trim().length() > 120) err.add("Le nom dépasse 120 caractères");
        if (email == null || !EMAIL.matcher(email.trim()).matches()) err.add("L'adresse e-mail est invalide");
        else if (email.trim().length() > 180) err.add("L'adresse e-mail dépasse 180 caractères");

        List<int[]> lignes = new ArrayList<>();
        if (d.get("lignes") instanceof List) {
            for (Object o : (List<Object>) d.get("lignes")) {
                if (o instanceof Map) ajouterLigne(((Map<String, Object>) o).get("produitId"), ((Map<String, Object>) o).get("quantite"), lignes, err);
                else err.add("Ligne de commande invalide");
            }
        } else if (d.containsKey("produitId")) {
            ajouterLigne(d.get("produitId"), d.get("quantite"), lignes, err);
        }
        if (lignes.isEmpty() && err.isEmpty()) err.add("La commande doit contenir au moins un produit");
        Set<Integer> vus = new HashSet<>();
        for (int[] l : lignes) if (!vus.add(l[0])) err.add("Le produit " + l[0] + " apparaît plusieurs fois");
        if (!err.isEmpty()) throw new ApiException(400, "Requête invalide", err);
        return lignes;
    }

    private static void ajouterLigne(Object produit, Object quantite, List<int[]> lignes, List<String> err) {
        Integer p = RestServlet.entierJson(produit, "produitId", err);
        Integer q = RestServlet.entierJson(quantite, "quantite", err);
        if (p == null || q == null) {
            if (produit == null) err.add("Le champ 'produitId' est obligatoire");
            if (quantite == null) err.add("Le champ 'quantite' est obligatoire");
            return;
        }
        if (q < 1 || q > 100) err.add("La quantité doit être comprise entre 1 et 100");
        else lignes.add(new int[]{p, q});
    }

    private static String texte(Object o) {
        return o == null ? null : String.valueOf(o);
    }
}
