package tn.unishop.gateway.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.unishop.commun.ApiException;
import tn.unishop.commun.Correlation;
import tn.unishop.commun.HttpJson;
import tn.unishop.gateway.Services;

import java.io.IOException;

/**
 * Socle des pages web (BFF : « backend for frontend »).
 * Les pages n'ont plus accès à aucune base : elles appellent les microservices en REST.
 */
public abstract class BaseWeb extends HttpServlet {
    private static final long serialVersionUID = 1L;

    protected Services services() {
        return (Services) getServletContext().getAttribute(Services.ATTRIBUT);
    }

    protected interface Page {
        void executer() throws ServletException, IOException;
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        Correlation.demarrer(null);
        try {
            super.service(req, resp);
        } finally {
            Correlation.terminer();
        }
    }

    /** Traduit l'erreur d'un microservice en page d'erreur (400, 404, 503…). */
    protected void executer(HttpServletResponse resp, Page page) throws ServletException, IOException {
        try {
            page.executer();
        } catch (ApiException e) {
            String msg = e.getMessage();
            if (e.getStatus() >= 500) msg += " — les autres services restent disponibles, réessayez plus tard.";
            resp.sendError(e.getStatus() >= 500 ? 503 : e.getStatus(), msg);
        }
    }

    protected Object get(HttpJson service, String chemin) {
        return service.get(chemin).ouLeverErreur(service.getService()).json();
    }

    protected void afficher(String vue, HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.getRequestDispatcher("/WEB-INF/views/" + vue + ".jsp").forward(req, resp);
    }

    protected static int id(String v) {
        try {
            int i = Integer.parseInt(v == null ? "" : v.trim());
            if (i <= 0) throw new NumberFormatException();
            return i;
        } catch (NumberFormatException e) {
            throw new ApiException(400, "Identifiant invalide");
        }
    }
}
