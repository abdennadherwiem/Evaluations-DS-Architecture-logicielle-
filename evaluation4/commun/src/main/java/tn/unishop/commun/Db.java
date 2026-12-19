package tn.unishop.commun;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Connexions JDBC d'UN microservice vers SA propre base (db.url / db.user / db.password). */
public final class Db {
    private final String url;
    private final String utilisateur;
    private final String motDePasse;

    public Db(Configuration cfg) {
        this.url = cfg.lire("db.url");
        this.utilisateur = cfg.lire("db.user", "root");
        this.motDePasse = cfg.lire("db.password", "");
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("Pilote MySQL absent de WEB-INF/lib", e);
        }
    }

    public Connection connexion() throws SQLException {
        return DriverManager.getConnection(url, utilisateur, motDePasse);
    }

    public String getUrl() { return url; }

    /** Base joignable ? (utilisé par /api/health) */
    public boolean disponible() {
        try (Connection c = connexion()) {
            return c.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }
}
