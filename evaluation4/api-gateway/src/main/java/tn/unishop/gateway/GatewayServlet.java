package tn.unishop.gateway;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.unishop.commun.ApiException;
import tn.unishop.commun.Correlation;
import tn.unishop.commun.HttpJson;
import tn.unishop.commun.Json;
import tn.unishop.commun.ServiceIndisponibleException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Logger;

/**
 * API GATEWAY : point d'entrée unique /api/* pour tous les clients (navigateur, Postman, mobile…).
 *  - route chaque requête vers le microservice responsable (table de routage dans Services) ;
 *  - crée l'identifiant de corrélation X-Correlation-Id et l'ajoute à la requête relayée ;
 *  - réécrit l'en-tête Location pour que le client ne voie que l'adresse de la passerelle ;
 *  - répond 503 en JSON si le service visé est arrêté (les autres routes continuent de fonctionner) ;
 *  - GET /api/health agrège l'état de tous les services.
 */
@WebServlet(urlPatterns = "/api/*", loadOnStartup = 1)
public class GatewayServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final Logger LOG = Logger.getLogger(GatewayServlet.class.getName());

    private Services services() {
        return (Services) getServletContext().getAttribute(Services.ATTRIBUT);
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        long t0 = System.currentTimeMillis();
        req.setCharacterEncoding("UTF-8");
        String corr = Correlation.demarrer(req.getHeader(Correlation.ENTETE));
        String chemin = req.getPathInfo() == null ? "/" : req.getPathInfo();
        String q = req.getQueryString() == null ? "" : "?" + req.getQueryString();
        String cible = "-";
        try {
            resp.setHeader(Correlation.ENTETE, corr);
            resp.setHeader("Access-Control-Allow-Origin", "*");
            String premier = chemin.length() > 1 ? chemin.substring(1).split("/")[0] : "";

            if ("health".equals(premier)) {
                cible = "api-gateway";
                sante(resp);
                return;
            }
            HttpJson service = services().route(premier);
            if (service == null) {
                cible = "api-gateway";
                erreur(resp, new ApiException(404, "Route inconnue : /api" + chemin,
                        "Routes publiées : " + String.join(", ", services().tableDeRoutage().keySet())));
                return;
            }
            cible = service.getService();
            String corps = null;
            if ("POST".equalsIgnoreCase(req.getMethod()) || "PUT".equalsIgnoreCase(req.getMethod())) {
                corps = new String(req.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            }
            HttpJson.Reponse r;
            try {
                r = service.envoyer(req.getMethod(), "/api" + chemin + q, corps);
            } catch (ServiceIndisponibleException e) {
                erreur(resp, e);
                return;
            }
            resp.setStatus(r.status);
            resp.setHeader("X-Routed-To", service.getService());
            r.brute.headers().firstValue("Allow").ifPresent(v -> resp.setHeader("Allow", v));
            r.brute.headers().firstValue("Location").ifPresent(v -> {
                int i = v.indexOf("/api/");
                resp.setHeader("Location", i >= 0 ? req.getContextPath() + v.substring(i) : v);
            });
            if (r.brute.body().length > 0) {
                resp.setContentType(r.brute.headers().firstValue("Content-Type").orElse("application/json;charset=UTF-8"));
                resp.setContentLength(r.brute.body().length);
                resp.getOutputStream().write(r.brute.body());
            }
        } finally {
            LOG.info("[api-gateway] " + req.getMethod() + " /api" + chemin + q + " → " + cible + " → " + resp.getStatus()
                    + " (" + (System.currentTimeMillis() - t0) + " ms, corr=" + corr + ")");
            Correlation.terminer();
        }
    }

    private void sante(HttpServletResponse resp) throws IOException {
        Map<String, Object> etats = new LinkedHashMap<>();
        boolean tousUp = true;
        for (Map.Entry<String, HttpJson> e : services().tous().entrySet()) {
            Map<String, Object> etat = new LinkedHashMap<>();
            etat.put("url", e.getValue().getUrlDeBase());
            try {
                HttpJson.Reponse r = e.getValue().get("/api/health");
                etat.put("status", r.status == 200 ? "UP" : "DOWN");
                etat.put("detail", r.json());
            } catch (RuntimeException ex) {
                etat.put("status", "DOWN");
                etat.put("detail", ex.getMessage());
            }
            if (!"UP".equals(etat.get("status"))) tousUp = false;
            etats.put(e.getKey(), etat);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", tousUp ? "UP" : "DEGRADED");
        m.put("application", "UniShop v4 - microservices");
        m.put("passerelle", "api-gateway");
        m.put("routes", services().tableDeRoutage());
        m.put("services", etats);
        ecrire(resp, 200, m);
    }

    private static void erreur(HttpServletResponse resp, ApiException e) throws IOException {
        e.getEntetes().forEach(resp::setHeader);
        ecrire(resp, e.getStatus(), e.toMap());
    }

    private static void ecrire(HttpServletResponse resp, int status, Object corps) throws IOException {
        byte[] json = Json.stringify(corps).getBytes(StandardCharsets.UTF_8);
        resp.setStatus(status);
        resp.setContentType("application/json;charset=UTF-8");
        resp.setContentLength(json.length);
        resp.getOutputStream().write(json);
    }
}
