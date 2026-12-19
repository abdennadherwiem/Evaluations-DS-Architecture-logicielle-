package tn.unishop.repository.memoire;

import tn.unishop.model.Client;
import tn.unishop.model.Commande;
import tn.unishop.model.LigneCommande;
import tn.unishop.model.LigneDemandee;
import tn.unishop.repository.CommandeRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Commandes en mémoire, avec la même règle « tout ou rien » que la transaction JDBC. */
public class MemoireCommandeRepository implements CommandeRepository {

    private final MemoireProduitRepository produits;
    private final Map<Integer, Commande> commandes = new LinkedHashMap<>();
    private int prochainId = 1;
    private int prochainClientId = 1;

    public MemoireCommandeRepository(MemoireProduitRepository produits) {
        this.produits = produits;
    }

    @Override
    public Commande enregistrer(Client client, List<LigneDemandee> demandes) {
        synchronized (produits) {
            // 1er passage : tout vérifier sans rien modifier (équivalent du rollback)
            for (LigneDemandee d : demandes) produits.reserver(d.getProduitId(), d.getQuantite(), false);
            // 2e passage : appliquer
            List<LigneCommande> lignes = new ArrayList<>();
            BigDecimal total = BigDecimal.ZERO;
            for (LigneDemandee d : demandes) {
                var p = produits.reserver(d.getProduitId(), d.getQuantite(), true);
                LigneCommande l = new LigneCommande(p.getId(), p.getNom(), d.getQuantite(), p.getPrix());
                lignes.add(l);
                total = total.add(l.getSousTotal());
            }
            synchronized (this) {
                Commande c = new Commande(prochainId++,
                        new Client(prochainClientId++, client.getNom(), client.getEmail()),
                        LocalDateTime.now(), "EN_ATTENTE", total, lignes);
                commandes.put(c.getId(), c);
                return c;
            }
        }
    }

    @Override
    public synchronized List<Commande> trouverToutes() {
        return new ArrayList<>(commandes.values());
    }

    @Override
    public synchronized Optional<Commande> trouverParId(int id) {
        return Optional.ofNullable(commandes.get(id));
    }

    @Override
    public synchronized List<Commande> trouverParEmail(String email) {
        return commandes.values().stream()
                .filter(c -> c.getClient().getEmail().equalsIgnoreCase(email.trim()))
                .collect(Collectors.toList());
    }
}
