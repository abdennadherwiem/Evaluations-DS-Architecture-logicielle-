package tn.unishop.config;

import java.sql.Connection;
import java.sql.SQLException;

/** Fournit une connexion JDBC. Les repositories ne savent pas d'où elle vient. */
@FunctionalInterface
public interface ConnectionProvider {
    Connection getConnection() throws SQLException;
}
