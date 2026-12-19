package tn.unishop.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Connexions MySQL via DriverManager (remplace l'ancienne classe statique DBUtil).
 * Clés : db.url, db.user, db.password (db.properties ou UNISHOP_DB_URL / _USER / _PASSWORD).
 */
public class DriverManagerConnectionProvider implements ConnectionProvider {

    private final String url;
    private final String utilisateur;
    private final String motDePasse;

    public DriverManagerConnectionProvider(Configuration config) {
        this.url = config.lire("db.url",
                "jdbc:mysql://localhost:3306/unishop_db?useSSL=false&allowPublicKeyRetrieval=true");
        this.utilisateur = config.lire("db.user", "root");
        this.motDePasse = config.lire("db.password", "");
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("Driver MySQL absent : ajoutez mysql-connector-j dans WEB-INF/lib", e);
        }
    }

    @Override
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, utilisateur, motDePasse);
    }

    public String getUrl() { return url; }
}
