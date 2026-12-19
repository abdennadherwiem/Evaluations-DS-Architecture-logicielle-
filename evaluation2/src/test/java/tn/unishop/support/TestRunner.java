package tn.unishop.support;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Lanceur de tests : exécute toutes les méthodes @Test des classes données,
 * affiche un rapport et renvoie un code de sortie ≠ 0 en cas d'échec.
 * Méthodes optionnelles : avant() est appelée avant chaque test, apres() après.
 */
public final class TestRunner {

    /** Sortie réelle, capturée au démarrage : les tests peuvent rediriger System.out sans masquer le rapport. */
    private static final java.io.PrintStream OUT = System.out;

    public static void main(String[] args) throws Exception {
        List<Class<?>> classes = new ArrayList<>();
        for (String nom : args) classes.add(Class.forName(nom));
        System.exit(executer(classes) ? 0 : 1);
    }

    public static boolean executer(List<Class<?>> classes) throws Exception {
        int ok = 0, ko = 0;
        List<String> echecs = new ArrayList<>();

        for (Class<?> c : classes) {
            OUT.println();
            OUT.println(">> " + c.getSimpleName());
            Method[] methodes = c.getDeclaredMethods();
            Arrays.sort(methodes, Comparator.comparing(Method::getName));
            for (Method m : methodes) {
                Test t = m.getAnnotation(Test.class);
                if (t == null) continue;
                String libelle = t.value().isEmpty() ? m.getName() : t.value();
                Object instance = c.getDeclaredConstructor().newInstance();
                try {
                    appeler(instance, "avant");
                    m.setAccessible(true);
                    m.invoke(instance);
                    OUT.println("   [OK]    " + libelle);
                    ok++;
                } catch (InvocationTargetException e) {
                    Throwable cause = e.getCause();
                    OUT.println("   [ECHEC] " + libelle + "\n           -> " + cause);
                    echecs.add(c.getSimpleName() + "." + m.getName() + " : " + cause);
                    ko++;
                } finally {
                    appeler(instance, "apres");
                }
            }
        }

        OUT.println();
        OUT.println("==============================================");
        OUT.println(" Résultat : " + ok + " réussi(s), " + ko + " échoué(s), " + (ok + ko) + " au total");
        for (String e : echecs) OUT.println("   [ECHEC] " + e);
        OUT.println("==============================================");
        return ko == 0;
    }

    private static void appeler(Object instance, String nom) throws Exception {
        try {
            Method m = instance.getClass().getDeclaredMethod(nom);
            m.setAccessible(true);
            m.invoke(instance);
        } catch (NoSuchMethodException ignore) {
            // méthode optionnelle
        }
    }
}
