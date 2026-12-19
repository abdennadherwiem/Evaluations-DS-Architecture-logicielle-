package tn.unishop.model;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/** Ligne d'une commande (table LigneCommande) : un produit, une quantité, le prix au moment de l'achat. */
public class LigneCommande {
    private final int produitId;
    private final String produitNom;
    private final int quantite;
    private final BigDecimal prixUnitaire;

    public LigneCommande(int produitId, String produitNom, int quantite, BigDecimal prixUnitaire) {
        this.produitId = produitId;
        this.produitNom = produitNom;
        this.quantite = quantite;
        this.prixUnitaire = prixUnitaire;
    }

    public int getProduitId() { return produitId; }
    public String getProduitNom() { return produitNom; }
    public int getQuantite() { return quantite; }
    public BigDecimal getPrixUnitaire() { return prixUnitaire; }

    public BigDecimal getSousTotal() {
        return prixUnitaire.multiply(BigDecimal.valueOf(quantite));
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("produitId", produitId);
        m.put("produitNom", produitNom);
        m.put("quantite", quantite);
        m.put("prixUnitaire", prixUnitaire);
        m.put("sousTotal", getSousTotal());
        return m;
    }
}
