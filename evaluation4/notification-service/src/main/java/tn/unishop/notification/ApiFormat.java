package tn.unishop.notification;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class ApiFormat {
    private ApiFormat() { }

    static String entier(Object o) {
        return o instanceof Number ? String.valueOf(((Number) o).longValue()) : String.valueOf(o);
    }

    static String montant(Object o) {
        if (o instanceof Number) return BigDecimal.valueOf(((Number) o).doubleValue()).setScale(2, RoundingMode.HALF_UP).toPlainString();
        return String.valueOf(o);
    }
}
