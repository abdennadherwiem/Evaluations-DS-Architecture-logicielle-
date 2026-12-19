package tn.unishop.repository;

import tn.unishop.model.Produit;

import java.util.List;
import java.util.Optional;

/** Accès aux produits. Interface : le service ne dépend pas de JDBC. */
public interface ProduitRepository {
    List<Produit> trouverTous();
    List<Produit> rechercher(String terme);
    Optional<Produit> trouverParId(int id);
    List<String> categories();
}
