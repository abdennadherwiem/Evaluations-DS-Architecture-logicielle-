package tn.unishop.repository.jdbc;

import tn.unishop.config.ConnectionProvider;
import tn.unishop.exception.DonneesIndisponiblesException;
import tn.unishop.exception.RessourceIntrouvableException;
import tn.unishop.exception.StockInsuffisantException;
import tn.unishop.model.Client;
import tn.unishop.model.Commande;
import tn.unishop.model.LigneCommande;
import tn.unishop.model.LigneDemandee;
import tn.unishop.repository.CommandeRepository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Implémentation JDBC/MySQL des commandes.
 * Reprend la transaction de l'ancien CommandeDAO (SELECT ... FOR UPDATE, rollback),
 * étendue à plusieurs lignes, et ajoute la lecture des commandes (absente avant).
 */
public class JdbcCommandeRepository implements CommandeRepository {

    private static final String SELECT_COMMANDES =
            "SELECT c.id, c.date_commande, c.statut, c.montant_total, cl.id AS client_id, cl.nom, cl.email, "
          + "l.produit_id, p.nom AS produit_nom, l.quantite, l.prix_unitaire "
          + "FROM Commande c JOIN Client cl ON cl.id = c.client_id "
          + "LEFT JOIN LigneCommande l ON l.commande_id = c.id "
          + "LEFT JOIN Produit p ON p.id = l.produit_id ";

    private final ConnectionProvider connexions;

    public JdbcCommandeRepository(ConnectionProvider connexions) {
        this.connexions = connexions;
    }

    @Override
    public Commande enregistrer(Client client, List<LigneDemandee> demandes) {
        try (Connection c = connexions.getConnection()) {
            c.setAutoCommit(false);
            try {
                // 1. Verrouiller chaque produit, vérifier existence et stock, figer le prix
                List<LigneCommande> lignes = new ArrayList<>();
                BigDecimal total = BigDecimal.ZERO;
                for (LigneDemandee d : demandes) {
                    try (PreparedStatement ps = c.prepareStatement(
                            "SELECT nom, prix, stock FROM Produit WHERE id = ? FOR UPDATE")) {
                        ps.setInt(1, d.getProduitId());
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) {
                                throw new RessourceIntrouvableException("Produit " + d.getProduitId() + " introuvable");
                            }
                            if (rs.getInt("stock") < d.getQuantite()) {
                                throw new StockInsuffisantException("Stock insuffisant pour « " + rs.getString("nom")
                                        + " » : " + rs.getInt("stock") + " disponible(s), " + d.getQuantite() + " demandé(s)");
                            }
                            LigneCommande l = new LigneCommande(d.getProduitId(), rs.getString("nom"),
                                    d.getQuantite(), rs.getBigDecimal("prix"));
                            lignes.add(l);
                            total = total.add(l.getSousTotal());
                        }
                    }
                }

                // 2. Client
                int clientId = insererEtRecupererId(c, "INSERT INTO Client(nom, email) VALUES (?, ?)",
                        client.getNom(), client.getEmail());

                // 3. Commande
                int commandeId = insererEtRecupererId(c,
                        "INSERT INTO Commande(client_id, montant_total) VALUES (?, ?)", clientId, total);

                // 4. Lignes + décrément du stock
                for (LigneCommande l : lignes) {
                    try (PreparedStatement ps = c.prepareStatement(
                            "INSERT INTO LigneCommande(commande_id, produit_id, quantite, prix_unitaire) VALUES (?, ?, ?, ?)")) {
                        ps.setInt(1, commandeId);
                        ps.setInt(2, l.getProduitId());
                        ps.setInt(3, l.getQuantite());
                        ps.setBigDecimal(4, l.getPrixUnitaire());
                        ps.executeUpdate();
                    }
                    try (PreparedStatement ps = c.prepareStatement(
                            "UPDATE Produit SET stock = stock - ? WHERE id = ? AND stock >= ?")) {
                        ps.setInt(1, l.getQuantite());
                        ps.setInt(2, l.getProduitId());
                        ps.setInt(3, l.getQuantite());
                        if (ps.executeUpdate() != 1) {
                            throw new StockInsuffisantException("Le stock a changé pendant la commande, réessayez");
                        }
                    }
                }
                c.commit();
                return trouverParId(c, commandeId).orElseThrow(IllegalStateException::new);
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException r) { e.addSuppressed(r); }
                throw e;
            } finally {
                try { c.setAutoCommit(true); } catch (SQLException ignore) { }
            }
        } catch (SQLException e) {
            throw new DonneesIndisponiblesException("Enregistrement de la commande impossible", e);
        }
    }

    private static int insererEtRecupererId(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            ps.executeUpdate();
            try (ResultSet k = ps.getGeneratedKeys()) {
                if (!k.next()) throw new SQLException("Aucun identifiant généré");
                return k.getInt(1);
            }
        }
    }

    @Override
    public List<Commande> trouverToutes() {
        return lire(SELECT_COMMANDES + "ORDER BY c.id");
    }

    @Override
    public Optional<Commande> trouverParId(int id) {
        List<Commande> l = lire(SELECT_COMMANDES + "WHERE c.id = ? ORDER BY c.id", id);
        return l.isEmpty() ? Optional.empty() : Optional.of(l.get(0));
    }

    @Override
    public List<Commande> trouverParEmail(String email) {
        return lire(SELECT_COMMANDES + "WHERE LOWER(cl.email) = LOWER(?) ORDER BY c.id", email.trim());
    }

    private Optional<Commande> trouverParId(Connection c, int id) throws SQLException {
        List<Commande> l = lire(c, SELECT_COMMANDES + "WHERE c.id = ? ORDER BY c.id", id);
        return l.isEmpty() ? Optional.empty() : Optional.of(l.get(0));
    }

    private List<Commande> lire(String sql, Object... params) {
        try (Connection c = connexions.getConnection()) {
            return lire(c, sql, params);
        } catch (SQLException e) {
            throw new DonneesIndisponiblesException("Lecture des commandes impossible", e);
        }
    }

    /** Une ligne SQL par LigneCommande : on regroupe par commande. */
    private List<Commande> lire(Connection c, String sql, Object... params) throws SQLException {
        Map<Integer, Object[]> entetes = new LinkedHashMap<>();
        Map<Integer, List<LigneCommande>> lignes = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int id = rs.getInt("id");
                    if (!entetes.containsKey(id)) {
                        Timestamp t = rs.getTimestamp("date_commande");
                        entetes.put(id, new Object[]{
                                new Client(rs.getInt("client_id"), rs.getString("nom"), rs.getString("email")),
                                t == null ? null : t.toLocalDateTime(),
                                rs.getString("statut"),
                                rs.getBigDecimal("montant_total")});
                        lignes.put(id, new ArrayList<>());
                    }
                    int produitId = rs.getInt("produit_id");
                    if (!rs.wasNull()) {
                        lignes.get(id).add(new LigneCommande(produitId, rs.getString("produit_nom"),
                                rs.getInt("quantite"), rs.getBigDecimal("prix_unitaire")));
                    }
                }
            }
        }
        List<Commande> res = new ArrayList<>();
        for (Map.Entry<Integer, Object[]> e : entetes.entrySet()) {
            Object[] h = e.getValue();
            res.add(new Commande(e.getKey(), (Client) h[0], (java.time.LocalDateTime) h[1],
                    (String) h[2], (BigDecimal) h[3], lignes.get(e.getKey())));
        }
        return res;
    }
}
