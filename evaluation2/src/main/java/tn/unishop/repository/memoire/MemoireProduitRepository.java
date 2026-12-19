package tn.unishop.repository.memoire;

import tn.unishop.exception.RessourceIntrouvableException;
import tn.unishop.exception.StockInsuffisantException;
import tn.unishop.model.Produit;
import tn.unishop.repository.ProduitRepository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Catalogue en mémoire : tests automatiques et mode démo (unishop.stockage=memoire), sans MySQL.
 * Contient par défaut les 4 produits du script database/unishop_db.sql.
 */
public class MemoireProduitRepository implements ProduitRepository {

    private final Map<Integer, Produit> produits = new LinkedHashMap<>();

    public static MemoireProduitRepository avecDonneesDeDemo() {
        MemoireProduitRepository r = new MemoireProduitRepository();
        r.ajouter(new Produit(1, "Ordinateur portable", "Ordinateur portable pour les études et le développement.", new BigDecimal("1899.00"), "Informatique", 12));
        r.ajouter(new Produit(2, "Souris sans fil", "Souris sans fil avec récepteur USB.", new BigDecimal("49.90"), "Accessoires", 40));
        r.ajouter(new Produit(3, "Clavier USB", "Clavier USB AZERTY.", new BigDecimal("69.00"), "Accessoires", 25));
        r.ajouter(new Produit(4, "Casque audio", "Casque audio filaire avec microphone.", new BigDecimal("119.50"), "Audio", 18));
        return r;
    }

    public synchronized void ajouter(Produit p) {
        produits.put(p.getId(), copie(p));
    }

    @Override
    public synchronized List<Produit> trouverTous() {
        return produits.values().stream().sorted(Comparator.comparing(Produit::getNom))
                .map(MemoireProduitRepository::copie).collect(Collectors.toList());
    }

    @Override
    public synchronized List<Produit> rechercher(String terme) {
        String t = terme == null ? "" : terme.trim().toLowerCase(Locale.ROOT);
        return trouverTous().stream()
                .filter(p -> p.getNom().toLowerCase(Locale.ROOT).contains(t)
                        || p.getCategorie().toLowerCase(Locale.ROOT).contains(t))
                .collect(Collectors.toList());
    }

    @Override
    public synchronized Optional<Produit> trouverParId(int id) {
        Produit p = produits.get(id);
        return p == null ? Optional.empty() : Optional.of(copie(p));
    }

    @Override
    public synchronized List<String> categories() {
        TreeSet<String> s = new TreeSet<>();
        for (Produit p : produits.values()) s.add(p.getCategorie());
        return new ArrayList<>(s);
    }

    /** Utilisé par MemoireCommandeRepository, sous son verrou. */
    synchronized Produit reserver(int produitId, int quantite, boolean appliquer) {
        Produit p = produits.get(produitId);
        if (p == null) throw new RessourceIntrouvableException("Produit " + produitId + " introuvable");
        if (p.getStock() < quantite) {
            throw new StockInsuffisantException("Stock insuffisant pour « " + p.getNom() + " » : "
                    + p.getStock() + " disponible(s), " + quantite + " demandé(s)");
        }
        if (appliquer) p.setStock(p.getStock() - quantite);
        return copie(p);
    }

    private static Produit copie(Produit p) {
        return new Produit(p.getId(), p.getNom(), p.getDescription(), p.getPrix(), p.getCategorie(), p.getStock());
    }
}
