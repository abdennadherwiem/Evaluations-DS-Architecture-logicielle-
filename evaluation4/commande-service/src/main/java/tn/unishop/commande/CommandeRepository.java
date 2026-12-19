package tn.unishop.commande;

import tn.unishop.commun.ApiException;
import tn.unishop.commun.Db;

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

/**
 * Accès à commande_db (Client, Commande, LigneCommande).
 * Le nom et le prix du produit sont COPIÉS dans LigneCommande au moment de la commande :
 * pas de clé étrangère vers Produit, qui appartient à un autre service.
 */
public class CommandeRepository {

    private static final String SELECT =
            "SELECT c.id, c.date_commande, c.statut, c.montant_total, c.reservation_id, "
          + "cl.id AS client_id, cl.nom, cl.email, l.produit_id, l.produit_nom, l.quantite, l.prix_unitaire "
          + "FROM Commande c JOIN Client cl ON cl.id = c.client_id "
          + "LEFT JOIN LigneCommande l ON l.commande_id = c.id ";

    private final Db db;

    public CommandeRepository(Db db) {
        this.db = db;
    }

    /** Transaction LOCALE à commande_db. Lève SQLException si la base refuse : l'appelant compense. */
    @SuppressWarnings("unchecked")
    public int enregistrer(String nom, String email, Map<String, Object> reservation) throws SQLException {
        try (Connection c = db.connexion()) {
            c.setAutoCommit(false);
            try {
                int clientId = inserer(c, "INSERT INTO Client(nom, email) VALUES (?, ?)", nom, email);
                int commandeId = inserer(c, "INSERT INTO Commande(client_id, montant_total, reservation_id) VALUES (?, ?, ?)",
                        clientId, montant(reservation.get("montantTotal")), ((Number) reservation.get("id")).intValue());
                for (Object o : (List<Object>) reservation.get("lignes")) {
                    Map<String, Object> l = (Map<String, Object>) o;
                    try (PreparedStatement ps = c.prepareStatement(
                            "INSERT INTO LigneCommande(commande_id, produit_id, produit_nom, quantite, prix_unitaire) VALUES (?, ?, ?, ?, ?)")) {
                        ps.setInt(1, commandeId);
                        ps.setInt(2, ((Number) l.get("produitId")).intValue());
                        ps.setString(3, String.valueOf(l.get("produitNom")));
                        ps.setInt(4, ((Number) l.get("quantite")).intValue());
                        ps.setBigDecimal(5, montant(l.get("prixUnitaire")));
                        ps.executeUpdate();
                    }
                }
                c.commit();
                return commandeId;
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException r) { e.addSuppressed(r); }
                throw e;
            }
        }
    }

    static BigDecimal montant(Object o) {
        return o instanceof BigDecimal ? (BigDecimal) o
                : BigDecimal.valueOf(((Number) o).doubleValue()).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private static int inserer(Connection c, String sql, Object... p) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < p.length; i++) ps.setObject(i + 1, p[i]);
            ps.executeUpdate();
            try (ResultSet k = ps.getGeneratedKeys()) {
                if (!k.next()) throw new SQLException("Aucun identifiant généré");
                return k.getInt(1);
            }
        }
    }

    public List<Map<String, Object>> toutes() {
        return lire(SELECT + "ORDER BY c.id, l.produit_id");
    }

    public List<Map<String, Object>> parEmail(String email) {
        return lire(SELECT + "WHERE LOWER(cl.email) = LOWER(?) ORDER BY c.id, l.produit_id", email.trim());
    }

    public Map<String, Object> parId(int id) {
        List<Map<String, Object>> l = lire(SELECT + "WHERE c.id = ? ORDER BY l.produit_id", id);
        if (l.isEmpty()) throw new ApiException(404, "Commande " + id + " introuvable");
        return l.get(0);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> lire(String sql, Object... params) {
        Map<Integer, Map<String, Object>> res = new LinkedHashMap<>();
        try (Connection c = db.connexion(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int id = rs.getInt("id");
                    Map<String, Object> cmd = res.get(id);
                    if (cmd == null) {
                        cmd = new LinkedHashMap<>();
                        cmd.put("id", id);
                        Map<String, Object> client = new LinkedHashMap<>();
                        client.put("id", rs.getInt("client_id"));
                        client.put("nom", rs.getString("nom"));
                        client.put("email", rs.getString("email"));
                        cmd.put("client", client);
                        Timestamp t = rs.getTimestamp("date_commande");
                        cmd.put("dateCommande", t == null ? null : t.toLocalDateTime().toString());
                        cmd.put("statut", rs.getString("statut"));
                        cmd.put("montantTotal", rs.getBigDecimal("montant_total"));
                        int r = rs.getInt("reservation_id");
                        cmd.put("reservationId", rs.wasNull() ? null : r);
                        cmd.put("lignes", new ArrayList<Map<String, Object>>());
                        res.put(id, cmd);
                    }
                    int pid = rs.getInt("produit_id");
                    if (!rs.wasNull()) {
                        Map<String, Object> l = new LinkedHashMap<>();
                        l.put("produitId", pid);
                        l.put("produitNom", rs.getString("produit_nom"));
                        l.put("quantite", rs.getInt("quantite"));
                        l.put("prixUnitaire", rs.getBigDecimal("prix_unitaire"));
                        l.put("sousTotal", rs.getBigDecimal("prix_unitaire").multiply(BigDecimal.valueOf(rs.getInt("quantite"))));
                        ((List<Map<String, Object>>) cmd.get("lignes")).add(l);
                    }
                }
            }
        } catch (SQLException e) {
            throw new ApiException(503, "Base commande_db indisponible", e.getMessage());
        }
        return new ArrayList<>(res.values());
    }
}
