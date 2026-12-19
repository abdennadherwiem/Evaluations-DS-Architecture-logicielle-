package tn.unishop.service;

import tn.unishop.exception.RessourceIntrouvableException;
import tn.unishop.exception.ValidationException;
import tn.unishop.model.Produit;
import tn.unishop.repository.ProduitRepository;

import java.util.List;

/** Fonctionnalités métier du catalogue : consulter, rechercher, détailler. */
public class CatalogueService {

    private final ProduitRepository produits;

    public CatalogueService(ProduitRepository produits) {
        this.produits = produits;
    }

    public List<Produit> listerProduits() {
        return produits.trouverTous();
    }

    /** Recherche par nom ou catégorie. Un terme vide renvoie tout le catalogue. */
    public List<Produit> rechercher(String terme) {
        if (terme == null || terme.isBlank()) return produits.trouverTous();
        if (terme.trim().length() > 100) throw new ValidationException("Le terme de recherche est trop long (100 caractères max)");
        return produits.rechercher(terme.trim());
    }

    public Produit trouverProduit(int id) {
        if (id <= 0) throw new ValidationException("Identifiant de produit invalide : " + id);
        return produits.trouverParId(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Produit " + id + " introuvable"));
    }

    public List<String> categories() {
        return produits.categories();
    }
}
