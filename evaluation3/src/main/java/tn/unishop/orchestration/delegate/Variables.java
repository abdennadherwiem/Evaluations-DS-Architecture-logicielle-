package tn.unishop.orchestration.delegate;

import org.camunda.bpm.engine.delegate.VariableScope;

/** Lecture tolérante des variables du processus (formulaire Tasklist, REST, connecteur...). */
final class Variables {

    private Variables() { }

    static Long entier(VariableScope v, String nom) {
        Object o = v.getVariable(nom);
        if (o == null) return null;
        if (o instanceof Number n) return n.longValue();
        String s = o.toString().trim();
        if (s.isEmpty()) return null;
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("La variable '" + nom + "' doit être un entier : " + s);
        }
    }

    static Double decimal(VariableScope v, String nom) {
        Object o = v.getVariable(nom);
        if (o == null) return null;
        if (o instanceof Number n) return n.doubleValue();
        return Double.parseDouble(o.toString().trim());
    }

    static String texte(VariableScope v, String nom) {
        Object o = v.getVariable(nom);
        return o == null ? null : o.toString();
    }

    static double arrondi(double montant) {
        return Math.round(montant * 100.0) / 100.0;
    }
}
