package tn.unishop.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Commande complète (tables Commande + Client + LigneCommande).
 * Absente de la version initiale : la commande n'existait qu'en SQL, jamais comme objet.
 */
public class Commande {
    private final int id;
    private final Client client;
    private final LocalDateTime dateCommande;
    private final String statut;
    private final BigDecimal montantTotal;
    private final List<LigneCommande> lignes;

    public Commande(int id, Client client, LocalDateTime dateCommande, String statut,
                    BigDecimal montantTotal, List<LigneCommande> lignes) {
        this.id = id;
        this.client = client;
        this.dateCommande = dateCommande;
        this.statut = statut;
        this.montantTotal = montantTotal;
        this.lignes = Collections.unmodifiableList(new ArrayList<>(lignes));
    }

    public int getId() { return id; }
    public Client getClient() { return client; }
    public LocalDateTime getDateCommande() { return dateCommande; }
    public String getStatut() { return statut; }
    public BigDecimal getMontantTotal() { return montantTotal; }
    public List<LigneCommande> getLignes() { return lignes; }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("client", client.toMap());
        m.put("dateCommande", dateCommande == null ? null : dateCommande.withNano(0).toString());
        m.put("statut", statut);
        m.put("montantTotal", montantTotal);
        List<Map<String, Object>> l = new ArrayList<>();
        for (LigneCommande lc : lignes) l.add(lc.toMap());
        m.put("lignes", l);
        return m;
    }
}
