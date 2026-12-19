package tn.unishop.catalogue;

import tn.unishop.commun.ApiException;
import tn.unishop.commun.Db;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Accès à catalogue_db : produits, stock et réservations de stock.
 * Seul catalogue-service écrit dans la table Produit (« database per service »).
 */
public class CatalogueRepository {

    private static final String SELECT = "SELECT id, nom, description, prix, categorie, stock FROM Produit";

    private final Db db;

    public CatalogueRepository(Db db) {
        this.db = db;
    }

    // ------------------------------------------------------------------ produits

    public List<Map<String, Object>> produits(String terme) {
        if (terme == null || terme.isBlank()) return liste(SELECT + " ORDER BY nom");
        String motif = "%" + terme.trim() + "%";
        return liste(SELECT + " WHERE nom LIKE ? OR categorie LIKE ? ORDER BY nom", motif, motif);
    }

    public Map<String, Object> produit(int id) {
        List<Map<String, Object>> l = liste(SELECT + " WHERE id = ?", id);
        if (l.isEmpty()) throw new ApiException(404, "Produit " + id + " introuvable");
        return l.get(0);
    }

    public List<String> categories() {
        try (Connection c = db.connexion();
             PreparedStatement ps = c.prepareStatement("SELECT DISTINCT categorie FROM Produit ORDER BY categorie");
             ResultSet rs = ps.executeQuery()) {
            List<String> res = new ArrayList<>();
            while (rs.next()) res.add(rs.getString(1));
            return res;
        } catch (SQLException e) {
            throw indisponible(e);
        }
    }

    private List<Map<String, Object>> liste(String sql, Object... params) {
        try (Connection c = db.connexion(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) {
                List<Map<String, Object>> res = new ArrayList<>();
                while (rs.next()) {
                    Map<String, Object> p = new LinkedHashMap<>();
                    p.put("id", rs.getInt("id"));
                    p.put("nom", rs.getString("nom"));
                    p.put("description", rs.getString("description"));
                    p.put("prix", rs.getBigDecimal("prix"));
                    p.put("categorie", rs.getString("categorie"));
                    p.put("stock", rs.getInt("stock"));
                    p.put("disponible", rs.getInt("stock") > 0);
                    res.add(p);
                }
                return res;
            }
        } catch (SQLException e) {
            throw indisponible(e);
        }
    }

    // ------------------------------------------------------------------ réservations de stock

    /**
     * Réserve le stock de TOUTES les lignes (tout ou rien) et fige le prix de chaque produit.
     * lignes : [produitId, quantite]
     */
    public Map<String, Object> reserver(List<int[]> lignes) {
        try (Connection c = db.connexion()) {
            c.setAutoCommit(false);
            try {
                List<Map<String, Object>> res = new ArrayList<>();
                BigDecimal total = BigDecimal.ZERO;
                for (int[] l : lignes) {
                    try (PreparedStatement ps = c.prepareStatement("SELECT nom, prix, stock FROM Produit WHERE id = ? FOR UPDATE")) {
                        ps.setInt(1, l[0]);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) throw new ApiException(404, "Produit " + l[0] + " introuvable");
                            if (rs.getInt("stock") < l[1]) {
                                throw new ApiException(409, "Stock insuffisant pour « " + rs.getString("nom") + " » : "
                                        + rs.getInt("stock") + " disponible(s), " + l[1] + " demandé(s)");
                            }
                            Map<String, Object> m = new LinkedHashMap<>();
                            m.put("produitId", l[0]);
                            m.put("produitNom", rs.getString("nom"));
                            m.put("quantite", l[1]);
                            m.put("prixUnitaire", rs.getBigDecimal("prix"));
                            res.add(m);
                            total = total.add(rs.getBigDecimal("prix").multiply(BigDecimal.valueOf(l[1])));
                        }
                    }
                }
                int id;
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO Reservation(statut, montant_total) VALUES ('RESERVEE', ?)", Statement.RETURN_GENERATED_KEYS)) {
                    ps.setBigDecimal(1, total);
                    ps.executeUpdate();
                    try (ResultSet k = ps.getGeneratedKeys()) { k.next(); id = k.getInt(1); }
                }
                for (Map<String, Object> m : res) {
                    int pid = (Integer) m.get("produitId"), q = (Integer) m.get("quantite");
                    try (PreparedStatement ps = c.prepareStatement(
                            "INSERT INTO ReservationLigne(reservation_id, produit_id, quantite, prix_unitaire) VALUES (?, ?, ?, ?)")) {
                        ps.setInt(1, id); ps.setInt(2, pid); ps.setInt(3, q); ps.setBigDecimal(4, (BigDecimal) m.get("prixUnitaire"));
                        ps.executeUpdate();
                    }
                    try (PreparedStatement ps = c.prepareStatement("UPDATE Produit SET stock = stock - ? WHERE id = ?")) {
                        ps.setInt(1, q); ps.setInt(2, pid);
                        ps.executeUpdate();
                    }
                }
                c.commit();
                return reservation(c, id);
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException r) { e.addSuppressed(r); }
                throw e;
            }
        } catch (SQLException e) {
            throw indisponible(e);
        }
    }

    public Map<String, Object> reservation(int id) {
        try (Connection c = db.connexion()) {
            return reservation(c, id);
        } catch (SQLException e) {
            throw indisponible(e);
        }
    }

    /** La commande a été enregistrée : la réservation devient définitive. */
    public Map<String, Object> confirmer(int id, Integer commandeId) {
        return changerStatut(id, "CONFIRMEE", commandeId);
    }

    /** Compensation : la commande n'a pas pu être enregistrée, le stock est rendu. Idempotent. */
    public Map<String, Object> annuler(int id) {
        return changerStatut(id, "ANNULEE", null);
    }

    private Map<String, Object> changerStatut(int id, String nouveau, Integer commandeId) {
        try (Connection c = db.connexion()) {
            c.setAutoCommit(false);
            try {
                String statut;
                try (PreparedStatement ps = c.prepareStatement("SELECT statut FROM Reservation WHERE id = ? FOR UPDATE")) {
                    ps.setInt(1, id);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new ApiException(404, "Réservation " + id + " introuvable");
                        statut = rs.getString(1);
                    }
                }
                if (statut.equals(nouveau)) { c.commit(); return reservation(c, id); }      // idempotent
                if (!"RESERVEE".equals(statut)) {
                    throw new ApiException(409, "Réservation " + id + " déjà " + statut.toLowerCase());
                }
                if ("ANNULEE".equals(nouveau)) {
                    try (PreparedStatement ps = c.prepareStatement(
                            "UPDATE Produit p JOIN ReservationLigne l ON l.produit_id = p.id "
                          + "SET p.stock = p.stock + l.quantite WHERE l.reservation_id = ?")) {
                        ps.setInt(1, id);
                        ps.executeUpdate();
                    }
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE Reservation SET statut = ?, commande_id = COALESCE(?, commande_id) WHERE id = ?")) {
                    ps.setString(1, nouveau);
                    ps.setObject(2, commandeId);
                    ps.setInt(3, id);
                    ps.executeUpdate();
                }
                c.commit();
                return reservation(c, id);
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException r) { e.addSuppressed(r); }
                throw e;
            }
        } catch (SQLException e) {
            throw indisponible(e);
        }
    }

    private Map<String, Object> reservation(Connection c, int id) throws SQLException {
        Map<String, Object> r = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, statut, commande_id, montant_total FROM Reservation WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new ApiException(404, "Réservation " + id + " introuvable");
                r.put("id", rs.getInt("id"));
                r.put("statut", rs.getString("statut"));
                int cmd = rs.getInt("commande_id");
                r.put("commandeId", rs.wasNull() ? null : cmd);
                r.put("montantTotal", rs.getBigDecimal("montant_total"));
            }
        }
        List<Map<String, Object>> lignes = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT l.produit_id, p.nom, l.quantite, l.prix_unitaire FROM ReservationLigne l "
              + "JOIN Produit p ON p.id = l.produit_id WHERE l.reservation_id = ? ORDER BY l.produit_id")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> l = new LinkedHashMap<>();
                    l.put("produitId", rs.getInt(1));
                    l.put("produitNom", rs.getString(2));
                    l.put("quantite", rs.getInt(3));
                    l.put("prixUnitaire", rs.getBigDecimal(4));
                    lignes.add(l);
                }
            }
        }
        r.put("lignes", lignes);
        return r;
    }

    private static ApiException indisponible(SQLException e) {
        return new ApiException(503, "Base catalogue_db indisponible", e.getMessage());
    }
}
