package tn.unishop.commun;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Mini sérialiseur / parseur JSON (aucune dépendance externe).
 * Types produits par parse() : Map, List, String, Double, Boolean, null.
 */
public final class Json {

    private Json() { }

    /** Erreur de syntaxe JSON → l'API répond 400. */
    public static class JsonException extends RuntimeException {
        private static final long serialVersionUID = 1L;
        public JsonException(String message) { super(message); }
    }

    // ------------------------------------------------------------ écriture

    public static String stringify(Object valeur) {
        StringBuilder sb = new StringBuilder();
        ecrire(sb, valeur);
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static void ecrire(StringBuilder sb, Object v) {
        if (v == null) {
            sb.append("null");
        } else if (v instanceof String) {
            ecrireTexte(sb, (String) v);
        } else if (v instanceof Double || v instanceof Float) {
            double d = ((Number) v).doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) sb.append("null");
            else if (d == Math.rint(d) && Math.abs(d) < 1e15) sb.append((long) d);   // 3.0 relayé → 3
            else sb.append(d);
        } else if (v instanceof java.math.BigDecimal) {
            sb.append(((java.math.BigDecimal) v).toPlainString());
        } else if (v instanceof Number || v instanceof Boolean) {
            sb.append(v);
        } else if (v instanceof Map) {
            sb.append('{');
            boolean premier = true;
            for (Map.Entry<Object, Object> e : ((Map<Object, Object>) v).entrySet()) {
                if (!premier) sb.append(',');
                premier = false;
                ecrireTexte(sb, String.valueOf(e.getKey()));
                sb.append(':');
                ecrire(sb, e.getValue());
            }
            sb.append('}');
        } else if (v instanceof Iterable) {
            sb.append('[');
            boolean premier = true;
            for (Object o : (Iterable<Object>) v) {
                if (!premier) sb.append(',');
                premier = false;
                ecrire(sb, o);
            }
            sb.append(']');
        } else {
            ecrireTexte(sb, v.toString());
        }
    }

    private static void ecrireTexte(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        sb.append('"');
    }

    // ------------------------------------------------------------ lecture

    public static Object parse(String texte) {
        if (texte == null) throw new JsonException("Corps JSON vide");
        Parseur p = new Parseur(texte);
        p.espaces();
        if (p.fin()) throw new JsonException("Corps JSON vide");
        Object v = p.valeur();
        p.espaces();
        if (!p.fin()) throw new JsonException("Caractères inattendus après le JSON (position " + p.pos + ")");
        return v;
    }

    /** Parse un texte qui DOIT être un objet JSON { ... }. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObjet(String texte) {
        Object v = parse(texte);
        if (!(v instanceof Map)) throw new JsonException("Un objet JSON { ... } est attendu");
        return (Map<String, Object>) v;
    }

    private static final class Parseur {
        private final String s;
        private int pos;

        Parseur(String s) { this.s = s; }

        boolean fin() { return pos >= s.length(); }

        void espaces() {
            while (!fin() && Character.isWhitespace(s.charAt(pos))) pos++;
        }

        char attendu(char c) {
            espaces();
            if (fin() || s.charAt(pos) != c) throw new JsonException("'" + c + "' attendu à la position " + pos);
            pos++;
            return c;
        }

        Object valeur() {
            espaces();
            if (fin()) throw new JsonException("Fin du JSON inattendue");
            char c = s.charAt(pos);
            if (c == '{') return objet();
            if (c == '[') return tableau();
            if (c == '"') return texte();
            if (c == '-' || Character.isDigit(c)) return nombre();
            if (s.startsWith("true", pos)) { pos += 4; return Boolean.TRUE; }
            if (s.startsWith("false", pos)) { pos += 5; return Boolean.FALSE; }
            if (s.startsWith("null", pos)) { pos += 4; return null; }
            throw new JsonException("Valeur JSON invalide à la position " + pos);
        }

        Map<String, Object> objet() {
            Map<String, Object> m = new LinkedHashMap<>();
            attendu('{');
            espaces();
            if (!fin() && s.charAt(pos) == '}') { pos++; return m; }
            while (true) {
                espaces();
                if (fin() || s.charAt(pos) != '"') throw new JsonException("Nom de champ attendu à la position " + pos);
                String cle = texte();
                attendu(':');
                m.put(cle, valeur());
                espaces();
                if (fin()) throw new JsonException("'}' manquant");
                char c = s.charAt(pos++);
                if (c == '}') return m;
                if (c != ',') throw new JsonException("',' ou '}' attendu à la position " + (pos - 1));
            }
        }

        List<Object> tableau() {
            List<Object> l = new ArrayList<>();
            attendu('[');
            espaces();
            if (!fin() && s.charAt(pos) == ']') { pos++; return l; }
            while (true) {
                l.add(valeur());
                espaces();
                if (fin()) throw new JsonException("']' manquant");
                char c = s.charAt(pos++);
                if (c == ']') return l;
                if (c != ',') throw new JsonException("',' ou ']' attendu à la position " + (pos - 1));
            }
        }

        String texte() {
            pos++; // guillemet ouvrant
            StringBuilder sb = new StringBuilder();
            while (true) {
                if (fin()) throw new JsonException("Chaîne non terminée");
                char c = s.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c != '\\') { sb.append(c); continue; }
                if (fin()) throw new JsonException("Échappement invalide");
                char e = s.charAt(pos++);
                switch (e) {
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case '/': sb.append('/'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'u':
                        if (pos + 4 > s.length()) throw new JsonException("Échappement \\u invalide");
                        try {
                            sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
                        } catch (NumberFormatException ex) {
                            throw new JsonException("Échappement \\u invalide");
                        }
                        pos += 4;
                        break;
                    default: throw new JsonException("Échappement invalide : \\" + e);
                }
            }
        }

        Double nombre() {
            int debut = pos;
            if (s.charAt(pos) == '-') pos++;
            while (!fin() && "0123456789.eE+-".indexOf(s.charAt(pos)) >= 0) pos++;
            try {
                return Double.valueOf(s.substring(debut, pos));
            } catch (NumberFormatException e) {
                throw new JsonException("Nombre invalide à la position " + debut);
            }
        }
    }
}
