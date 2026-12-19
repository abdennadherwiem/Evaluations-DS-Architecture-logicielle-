package tn.unishop.gateway.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.unishop.commun.HttpJson;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/** /etat : tableau de bord de l'architecture (services, adresses, état, routes de la passerelle). */
@WebServlet("/etat")
public class EtatWeb extends BaseWeb {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Map<String, Object> etats = new LinkedHashMap<>();
        for (Map.Entry<String, HttpJson> e : services().tous().entrySet()) {
            Map<String, Object> etat = new LinkedHashMap<>();
            etat.put("url", e.getValue().getUrlDeBase());
            long t0 = System.currentTimeMillis();
            try {
                HttpJson.Reponse r = e.getValue().get("/api/health");
                etat.put("status", r.status == 200 ? "UP" : "DOWN");
                etat.put("detail", r.json());
            } catch (RuntimeException ex) {
                etat.put("status", "DOWN");
                etat.put("detail", null);
                etat.put("erreur", ex.getMessage());
            }
            etat.put("ms", System.currentTimeMillis() - t0);
            etats.put(e.getKey(), etat);
        }
        req.setAttribute("etats", etats);
        req.setAttribute("routes", services().tableDeRoutage());
        afficher("etat", req, resp);
    }
}
