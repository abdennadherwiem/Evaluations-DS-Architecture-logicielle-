package tn.unishop.gateway.web;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Aides d'affichage pour les JSP (échappement HTML, montants, entiers JSON). */
public final class Html {
    private Html() { }

    public static String esc(Object o) {
        if (o == null) return "";
        String s = o.toString();
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (char c : s.toCharArray()) {
            switch (c) {
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '&': sb.append("&amp;"); break;
                case '"': sb.append("&quot;"); break;
                case '\'': sb.append("&#39;"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }

    /** 49.9 → "49.90" */
    public static String montant(Object o) {
        if (!(o instanceof Number)) return esc(o);
        return BigDecimal.valueOf(((Number) o).doubleValue()).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** 3.0 (nombre JSON) → 3 */
    public static int entier(Object o) {
        return o instanceof Number ? ((Number) o).intValue() : 0;
    }
}
