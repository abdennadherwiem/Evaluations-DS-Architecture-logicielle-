package tn.unishop;

import tn.unishop.integration.ApiHttpIntegrationTest;
import tn.unishop.integration.JdbcRepositoryIntegrationTest;
import tn.unishop.support.TestRunner;
import tn.unishop.unit.ApiRouterTest;
import tn.unishop.unit.CatalogueServiceTest;
import tn.unishop.unit.CommandeServiceTest;
import tn.unishop.unit.JsonTest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Lance tous les tests. Avec l'argument --mysql, ajoute les tests sur la vraie base unishop_db. */
public class AllTests {
    public static void main(String[] args) throws Exception {
        // Les avertissements attendus (ex. panne de notification simulée) ne polluent pas le rapport
        java.util.logging.Logger.getLogger("").setLevel(java.util.logging.Level.SEVERE);
        for (java.util.logging.Handler h : java.util.logging.Logger.getLogger("").getHandlers()) h.setLevel(java.util.logging.Level.SEVERE);
        List<Class<?>> classes = new ArrayList<>(Arrays.asList(
                CatalogueServiceTest.class,
                CommandeServiceTest.class,
                JsonTest.class,
                ApiRouterTest.class,
                ApiHttpIntegrationTest.class));
        if (Arrays.asList(args).contains("--mysql")) classes.add(JdbcRepositoryIntegrationTest.class);
        System.exit(TestRunner.executer(classes) ? 0 : 1);
    }
}
