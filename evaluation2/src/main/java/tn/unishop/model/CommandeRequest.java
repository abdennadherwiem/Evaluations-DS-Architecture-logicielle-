package tn.unishop.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Demande de commande, quelle que soit son origine (formulaire JSP ou API REST).
 * Les deux canaux construisent le même objet : la validation est faite une seule
 * fois, dans CommandeService.
 */
public final class CommandeRequest {
    private final String nom;
    private final String email;
    private final List<LigneDemandee> lignes;

    public CommandeRequest(String nom, String email, List<LigneDemandee> lignes) {
        this.nom = nom;
        this.email = email;
        this.lignes = lignes == null ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(lignes));
    }

    /** Raccourci : commande d'un seul produit (cas du formulaire web). */
    public static CommandeRequest unProduit(String nom, String email, int produitId, int quantite) {
        return new CommandeRequest(nom, email, Collections.singletonList(new LigneDemandee(produitId, quantite)));
    }

    public String getNom() { return nom; }
    public String getEmail() { return email; }
    public List<LigneDemandee> getLignes() { return lignes; }
}
