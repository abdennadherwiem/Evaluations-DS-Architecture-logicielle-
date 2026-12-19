package tn.unishop.commun;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Socle commun de l'API REST de chaque microservice (/api/*).
 * Chaque service n'écrit que traiter(ApiRequest) ; ce socle gère le JSON, les erreurs,
 * l'identifiant de corrélation et le journal des appels reçus.
 */
public abstract class RestServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    /** Nom du microservice (catalogue-service, commande-service…). */
    protected abstract String nomService();

    protected abstract ApiResponse traiter(ApiRequest req);

    protected Logger log() {
        return Logger.getLogger(getClass().getName());
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        long t0 = System.currentTimeMillis();
        req.setCharacterEncoding("UTF-8");
        String corr = Correlation.demarrer(req.getHeader(Correlation.ENTETE));
        try {
            Map<String, String> params = new HashMap<>();
            req.getParameterMap().forEach((k, v) -> params.put(k, v.length > 0 ? v[0] : null));
            String corps = null;
            if ("POST".equalsIgnoreCase(req.getMethod()) || "PUT".equalsIgnoreCase(req.getMethod())) {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader r = req.getReader()) {
                    char[] buf = new char[4096];
                    int n;
                    while ((n = r.read(buf)) != -1) sb.append(buf, 0, n);
                }
                corps = sb.toString();
            }
            ApiRequest api = new ApiRequest(req.getMethod(), req.getPathInfo(), params, corps);

            ApiResponse r;
            try {
                r = traiter(api);
            } catch (ApiException e) {
                r = new ApiResponse(e.getStatus(), e.toMap());
                e.getEntetes().forEach(r::entete);
            } catch (RuntimeException e) {
                log().log(Level.SEVERE, "[" + nomService() + "] erreur imprévue (corr=" + corr + ")", e);
                r = new ApiResponse(500, new ApiException(500, "Erreur interne de " + nomService()).toMap());
            }

            resp.setStatus(r.getStatus());
            resp.setHeader(Correlation.ENTETE, corr);
            resp.setHeader("X-Service", nomService());
            for (Map.Entry<String, String> e : r.getEntetes().entrySet()) {
                String v = e.getValue();
                if ("Location".equals(e.getKey()) && v.startsWith("/")) v = req.getContextPath() + v;
                resp.setHeader(e.getKey(), v);
            }
            if (r.getCorps() != null) {
                byte[] json = r.corpsJson().getBytes(StandardCharsets.UTF_8);
                resp.setContentType("application/json;charset=UTF-8");
                resp.setContentLength(json.length);
                resp.getOutputStream().write(json);
            }
            String q = req.getQueryString() == null ? "" : "?" + req.getQueryString();
            log().info("[" + nomService() + "] " + req.getMethod() + " /api" + api.getChemin() + q + " → "
                    + r.getStatus() + " (" + (System.currentTimeMillis() - t0) + " ms, corr=" + corr + ")");
        } finally {
            Correlation.terminer();
        }
    }

    // --------------------------------------------------------- utilitaires de lecture JSON

    protected static int entierPositif(String valeur, String quoi) {
        try {
            int v = Integer.parseInt(valeur == null ? "" : valeur.trim());
            if (v <= 0) throw new NumberFormatException();
            return v;
        } catch (NumberFormatException e) {
            throw new ApiException(400, "Requête invalide", "Identifiant de " + quoi + " invalide : " + valeur);
        }
    }

    /** Nombre JSON entier (2, 2.0) ; null si absent ; exception si ce n'est pas un entier. */
    public static Integer entierJson(Object v, String champ, java.util.List<String> erreurs) {
        if (v == null) return null;
        if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            if (d == Math.rint(d)) return (int) d;
        }
        erreurs.add("Le champ '" + champ + "' doit être un nombre entier");
        return null;
    }
}
