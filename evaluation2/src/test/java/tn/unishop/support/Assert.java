package tn.unishop.support;

import java.util.Objects;

/** Assertions minimales (mêmes noms que JUnit pour faciliter une migration). */
public final class Assert {

    private Assert() { }

    public static void assertEquals(Object attendu, Object obtenu) {
        if (!Objects.equals(attendu, obtenu)) {
            throw new AssertionError("attendu <" + attendu + "> mais obtenu <" + obtenu + ">");
        }
    }

    public static void assertEquals(double attendu, double obtenu, double delta) {
        if (Math.abs(attendu - obtenu) > delta) {
            throw new AssertionError("attendu <" + attendu + "> mais obtenu <" + obtenu + ">");
        }
    }

    public static void assertTrue(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void assertFalse(boolean condition, String message) {
        assertTrue(!condition, message);
    }

    public static void assertNotNull(Object o, String message) {
        assertTrue(o != null, message);
    }

    public static void assertContains(String texte, String morceau) {
        if (texte == null || !texte.contains(morceau)) {
            throw new AssertionError("<" + texte + "> devrait contenir <" + morceau + ">");
        }
    }

    public interface Executable {
        void run() throws Exception;
    }

    @SuppressWarnings("unchecked")
    public static <T extends Throwable> T assertThrows(Class<T> type, Executable code) {
        try {
            code.run();
        } catch (Throwable t) {
            if (type.isInstance(t)) return (T) t;
            throw new AssertionError("exception " + type.getSimpleName() + " attendue, obtenu " + t);
        }
        throw new AssertionError("exception " + type.getSimpleName() + " attendue, aucune levée");
    }
}
