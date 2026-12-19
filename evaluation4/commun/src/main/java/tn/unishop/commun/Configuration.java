package tn.unishop.commun;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Lecture centralisée de la configuration.
 *
 * Ordre de priorité pour chaque clé (ex. "db.url") :
 *   1. variable d'environnement  (ex. UNISHOP_DB_URL ; une clé déjà en UNISHOP_xxx est lue telle quelle)
 *   2. propriété système Java    (ex. -Ddb.url=...)
 *   3. fichier du classpath      (db.properties, mail.properties)
 *
 * Partagée par les 4 microservices (chacun a son propre fichier de configuration).
 * Exemple : catalogue.url → variable UNISHOP_CATALOGUE_URL.
 */
public final class Configuration {

    private final Properties proprietes = new Properties();

    public Configuration(String... fichiersClasspath) {
        for (String fichier : fichiersClasspath) {
            try (InputStream in = Configuration.class.getClassLoader().getResourceAsStream(fichier)) {
                if (in != null) {
                    proprietes.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
                }
            } catch (IOException e) {
                throw new IllegalStateException("Lecture impossible de " + fichier, e);
            }
        }
    }

    /** Pour les tests : configuration construite directement. */
    public Configuration(Properties valeurs) {
        proprietes.putAll(valeurs);
    }

    public String lire(String cle, String defaut) {
        String nomEnv = cle.startsWith("UNISHOP_") ? cle
                : "UNISHOP_" + cle.replaceFirst("^unishop\\.", "").toUpperCase().replace('.', '_');
        String env = System.getenv(nomEnv);
        if (env != null && !env.isBlank()) return env.trim();
        String sys = System.getProperty(cle);
        if (sys != null && !sys.isBlank()) return sys.trim();
        String v = proprietes.getProperty(cle);
        if (v != null) {
            v = v.trim();
            if (v.length() >= 2 && (v.startsWith("\"") && v.endsWith("\"") || v.startsWith("'") && v.endsWith("'"))) {
                v = v.substring(1, v.length() - 1).trim();
            }
            if (!v.isEmpty()) return v;
        }
        return defaut;
    }

    public String lire(String cle) {
        return lire(cle, null);
    }
}
