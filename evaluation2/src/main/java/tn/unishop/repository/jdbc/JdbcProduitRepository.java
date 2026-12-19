package tn.unishop.repository.jdbc;

import tn.unishop.config.ConnectionProvider;
import tn.unishop.exception.DonneesIndisponiblesException;
import tn.unishop.model.Produit;
import tn.unishop.repository.ProduitRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Implémentation JDBC/MySQL (reprend les requêtes de l'ancien ProduitDAO). */
public class JdbcProduitRepository implements ProduitRepository {

    private static final String SELECT = "SELECT id, nom, description, prix, categorie, stock FROM Produit";

    private final ConnectionProvider connexions;

    public JdbcProduitRepository(ConnectionProvider connexions) {
        this.connexions = connexions;
    }

    @Override
    public List<Produit> trouverTous() {
        return requeteListe(SELECT + " ORDER BY nom");
    }

    @Override
    public List<Produit> rechercher(String terme) {
        String motif = "%" + (terme == null ? "" : terme.trim()) + "%";
        return requeteListe(SELECT + " WHERE nom LIKE ? OR categorie LIKE ? ORDER BY nom", motif, motif);
    }

    @Override
    public Optional<Produit> trouverParId(int id) {
        List<Produit> l = requeteListe(SELECT + " WHERE id = ?", id);
        return l.isEmpty() ? Optional.empty() : Optional.of(l.get(0));
    }

    @Override
    public List<String> categories() {
        try (Connection c = connexions.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT DISTINCT categorie FROM Produit ORDER BY categorie");
             ResultSet rs = ps.executeQuery()) {
            List<String> res = new ArrayList<>();
            while (rs.next()) res.add(rs.getString(1));
            return res;
        } catch (SQLException e) {
            throw new DonneesIndisponiblesException("Lecture des catégories impossible", e);
        }
    }

    private List<Produit> requeteListe(String sql, Object... params) {
        try (Connection c = connexions.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) {
                List<Produit> res = new ArrayList<>();
                while (rs.next()) res.add(mapper(rs));
                return res;
            }
        } catch (SQLException e) {
            throw new DonneesIndisponiblesException("Lecture des produits impossible", e);
        }
    }

    static Produit mapper(ResultSet rs) throws SQLException {
        return new Produit(rs.getInt("id"), rs.getString("nom"), rs.getString("description"),
                rs.getBigDecimal("prix"), rs.getString("categorie"), rs.getInt("stock"));
    }
}
