package tn.unishop.unit;

import tn.unishop.exception.RessourceIntrouvableException;
import tn.unishop.exception.StockInsuffisantException;
import tn.unishop.exception.ValidationException;
import tn.unishop.model.CommandeRequest;
import tn.unishop.model.LigneDemandee;
import tn.unishop.model.ResultatCommande;
import tn.unishop.service.CommandeService;
import tn.unishop.support.Fixtures;
import tn.unishop.support.Test;

import java.math.BigDecimal;
import java.util.Arrays;

import static tn.unishop.support.Assert.*;

/** Règles métier du passage de commande, et échanges service ↔ repository ↔ notification. */
public class CommandeServiceTest {

    private Fixtures f;
    private CommandeService service;

    void avant() {
        f = new Fixtures();
        service = f.app.commandes();
    }

    @Test("Commande valide : enregistrée, total = prix x quantité, stock décrémenté")
    void commandeValide() {
        ResultatCommande r = service.passerCommande(CommandeRequest.unProduit("Amina", "amina@exemple.tn", 2, 3));
        assertEquals(1, r.getCommande().getId());
        assertEquals(new BigDecimal("149.70"), r.getCommande().getMontantTotal());
        assertEquals(37, f.produits.trouverParId(2).get().getStock());
    }

    @Test("Commande multi-produits : total = somme des lignes")
    void multiLignes() {
        ResultatCommande r = service.passerCommande(new CommandeRequest("Karim", "karim@exemple.tn",
                Arrays.asList(new LigneDemandee(1, 1), new LigneDemandee(3, 2))));
        assertEquals(2, r.getCommande().getLignes().size());
        assertEquals(new BigDecimal("2037.00"), r.getCommande().getMontantTotal());
    }

    @Test("La notification reçoit la commande enregistrée (échange service → notification)")
    void notificationAppelee() {
        ResultatCommande r = service.passerCommande(CommandeRequest.unProduit("Sofia", "sofia@exemple.tn", 4, 1));
        assertTrue(r.isNotificationEnvoyee(), "notification envoyée");
        assertEquals(1, f.notification.recues.size());
        assertEquals("sofia@exemple.tn", f.notification.recues.get(0).getClient().getEmail());
    }

    @Test("Panne de notification : la commande reste enregistrée (règle de la version initiale)")
    void panneNotification() {
        f.notification.enPanne = true;
        ResultatCommande r = service.passerCommande(CommandeRequest.unProduit("Ali", "ali@exemple.tn", 1, 1));
        assertFalse(r.isNotificationEnvoyee(), "notification en échec");
        assertEquals(1, service.listerCommandes().size());
        assertEquals(11, f.produits.trouverParId(1).get().getStock());
    }

    @Test("Stock insuffisant : refus, et RIEN n'est modifié (même les lignes valides)")
    void stockInsuffisant() {
        assertThrows(StockInsuffisantException.class, () -> service.passerCommande(new CommandeRequest(
                "Ali", "ali@exemple.tn", Arrays.asList(new LigneDemandee(2, 1), new LigneDemandee(1, 13)))));
        assertEquals(40, f.produits.trouverParId(2).get().getStock());
        assertEquals(0, service.listerCommandes().size());
        assertTrue(f.notification.recues.isEmpty(), "aucune notification");
    }

    @Test("Produit inexistant → RessourceIntrouvableException")
    void produitInexistant() {
        assertThrows(RessourceIntrouvableException.class,
                () -> service.passerCommande(CommandeRequest.unProduit("Ali", "ali@exemple.tn", 99, 1)));
    }

    @Test("Validation : nom vide, e-mail invalide, quantité 0 → 3 erreurs en une fois")
    void validation() {
        ValidationException e = assertThrows(ValidationException.class,
                () -> service.passerCommande(CommandeRequest.unProduit(" ", "pas-un-email", 1, 0)));
        assertEquals(3, e.getDetails().size());
    }

    @Test("Validation : commande vide, produit en double, quantité > 100")
    void validationLignes() {
        assertThrows(ValidationException.class, () -> service.passerCommande(
                new CommandeRequest("A", "a@b.tn", java.util.Collections.emptyList())));
        assertThrows(ValidationException.class, () -> service.passerCommande(new CommandeRequest(
                "A", "a@b.tn", Arrays.asList(new LigneDemandee(1, 1), new LigneDemandee(1, 2)))));
        assertThrows(ValidationException.class,
                () -> service.passerCommande(CommandeRequest.unProduit("A", "a@b.tn", 2, 101)));
    }

    @Test("Consultation : par id, par e-mail (casse ignorée), id inexistant → 404")
    void consultation() {
        service.passerCommande(CommandeRequest.unProduit("Amina", "Amina@Exemple.tn", 2, 1));
        service.passerCommande(CommandeRequest.unProduit("Karim", "karim@exemple.tn", 3, 1));
        assertEquals("Karim", service.trouverCommande(2).getClient().getNom());
        assertEquals(1, service.commandesDuClient("amina@exemple.tn").size());
        assertThrows(RessourceIntrouvableException.class, () -> service.trouverCommande(50));
        assertThrows(ValidationException.class, () -> service.commandesDuClient("x"));
    }
}
