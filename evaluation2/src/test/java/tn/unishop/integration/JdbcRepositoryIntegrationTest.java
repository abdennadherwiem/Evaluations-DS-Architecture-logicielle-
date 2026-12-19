package tn.unishop.integration;

import tn.unishop.config.Configuration;
import tn.unishop.config.DriverManagerConnectionProvider;
import tn.unishop.exception.StockInsuffisantException;
import tn.unishop.model.Client;
import tn.unishop.model.Commande;
import tn.unishop.model.LigneDemandee;
import tn.unishop.repository.jdbc.JdbcCommandeRepository;
import tn.unishop.repository.jdbc.JdbcProduitRepository;
import tn.unishop.support.Test;

import java.util.Arrays;
import java.util.Properties;

import static tn.unishop.support.Assert.*;

/**
 * Tests sur une VRAIE base MySQL unishop_db (lancés seulement avec « lancer-tests.bat --mysql »).
 * Vérifie la transaction : stock décrémenté si succès, rien de modifié si échec.
 */
public class JdbcRepositoryIntegrationTest {

    private JdbcProduitRepository produits;
    private JdbcCommandeRepository commandes;

    void avant() {
        Properties p = new Properties();
        p.setProperty("db.url", System.getProperty("db.url",
                "jdbc:mysql://localhost:3306/unishop_db?useSSL=false&allowPublicKeyRetrieval=true"));
        p.setProperty("db.user", System.getProperty("db.user", "root"));
        p.setProperty("db.password", System.getProperty("db.password", ""));
        DriverManagerConnectionProvider cx = new DriverManagerConnectionProvider(new Configuration(p));
        produits = new JdbcProduitRepository(cx);
        commandes = new JdbcCommandeRepository(cx);
    }

    @Test("MySQL : lecture du catalogue et des catégories")
    void lecture() {
        assertTrue(produits.trouverTous().size() >= 4, "au moins 4 produits");
        assertTrue(produits.categories().contains("Audio"), "catégorie Audio");
        assertEquals("Clavier USB", produits.trouverParId(3).get().getNom());
    }

    @Test("MySQL : commande enregistrée (Client + Commande + LigneCommande) et stock décrémenté")
    void enregistrement() {
        int avant = produits.trouverParId(2).get().getStock();
        Commande c = commandes.enregistrer(new Client(null, "Test JDBC", "jdbc@exemple.tn"),
                Arrays.asList(new LigneDemandee(2, 1), new LigneDemandee(3, 1)));
        assertEquals(2, c.getLignes().size());
        assertEquals(avant - 1, produits.trouverParId(2).get().getStock());
        assertEquals("Test JDBC", commandes.trouverParId(c.getId()).get().getClient().getNom());
    }

    @Test("MySQL : stock insuffisant → rollback, aucun stock modifié")
    void rollback() {
        int stock2 = produits.trouverParId(2).get().getStock();
        int nb = commandes.trouverToutes().size();
        assertThrows(StockInsuffisantException.class, () -> commandes.enregistrer(
                new Client(null, "Rollback", "rb@exemple.tn"),
                Arrays.asList(new LigneDemandee(2, 1), new LigneDemandee(1, 100000))));
        assertEquals(stock2, produits.trouverParId(2).get().getStock());
        assertEquals(nb, commandes.trouverToutes().size());
    }
}
