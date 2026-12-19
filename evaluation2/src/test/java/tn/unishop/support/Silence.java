package tn.unishop.support;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

/** Capture System.out pendant un bloc (pour vérifier les affichages console). */
public final class Silence {

    private Silence() { }

    public static String capturer(Assert.Executable code) throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        System.setOut(new PrintStream(buf, true, "UTF-8"));
        try {
            code.run();
        } finally {
            System.setOut(original);
        }
        return buf.toString("UTF-8");
    }
}
