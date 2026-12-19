package tn.unishop.unit;

import tn.unishop.exception.RessourceIntrouvableException;
import tn.unishop.exception.ValidationException;
import tn.unishop.model.Produit;
import tn.unishop.service.CatalogueService;
import tn.unishop.support.Fixtures;
import tn.unishop.support.Test;

import java.util.List;

import static tn.unishop.support.Assert.*;

public class CatalogueServiceTest {

    private final CatalogueService catalogue = new Fixtures().app.catalogue();

    @Test("Le catalogue liste les 4 produits de démonstration, triés par nom")
    void lister() {
        List<Produit> l = catalogue.listerProduits();
        assertEquals(4, l.size());
        assertEquals("Casque audio", l.get(0).getNom());
    }

    @Test("Recherche par nom, insensible à la casse")
    void rechercheNom() {
        assertEquals(1, catalogue.rechercher("PORTABLE").size());
    }

    @Test("Recherche par catégorie : 'Accessoires' → 2 produits")
    void rechercheCategorie() {
        assertEquals(2, catalogue.rechercher("accessoires").size());
    }

    @Test("Recherche vide → tout le catalogue ; terme trop long → refusé")
    void rechercheLimites() {
        assertEquals(4, catalogue.rechercher("  ").size());
        assertThrows(ValidationException.class, () -> catalogue.rechercher("x".repeat(101)));
    }

    @Test("Détail : produit existant, inexistant (404) et id invalide (400)")
    void detail() {
        assertEquals("Clavier USB", catalogue.trouverProduit(3).getNom());
        assertThrows(RessourceIntrouvableException.class, () -> catalogue.trouverProduit(99));
        assertThrows(ValidationException.class, () -> catalogue.trouverProduit(0));
    }

    @Test("Catégories distinctes et triées")
    void categories() {
        assertEquals("[Accessoires, Audio, Informatique]", catalogue.categories().toString());
    }
}
