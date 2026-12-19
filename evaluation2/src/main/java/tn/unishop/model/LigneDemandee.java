package tn.unishop.model;

/** Ce que le client demande : un produit et une quantité (avant vérification du stock et du prix). */
public final class LigneDemandee {
    private final int produitId;
    private final int quantite;

    public LigneDemandee(int produitId, int quantite) {
        this.produitId = produitId;
        this.quantite = quantite;
    }

    public int getProduitId() { return produitId; }
    public int getQuantite() { return quantite; }
}
