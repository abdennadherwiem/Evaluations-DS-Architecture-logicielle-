package tn.unishop.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.unishop.config.AppContext;
import tn.unishop.exception.DonneesIndisponiblesException;
import tn.unishop.exception.RessourceIntrouvableException;
import tn.unishop.exception.ValidationException;

import java.io.IOException;

/**
 * Socle commun des contrôleurs web (JSP) : accès aux services et traitement des erreurs.
 * Avant, chaque servlet répétait les mêmes try/catch et créait ses propres DAO.
 */
public abstract class BaseServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    protected AppContext app() {
        return (AppContext) getServletContext().getAttribute(AppContext.ATTRIBUT);
    }

    protected void afficher(String vue, HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.getRequestDispatcher("/WEB-INF/views/" + vue + ".jsp").forward(req, resp);
    }

    protected interface Action {
        void executer() throws ServletException, IOException;
    }

    /** Traduit les exceptions métier en codes HTTP / page d'erreur. */
    protected void executer(HttpServletResponse resp, Action action) throws ServletException, IOException {
        try {
            action.executer();
        } catch (ValidationException e) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (RessourceIntrouvableException e) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND, e.getMessage());
        } catch (DonneesIndisponiblesException e) {
            log("Base de données indisponible", e);
            resp.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Base de données indisponible, réessayez plus tard.");
        }
    }

    protected static int entier(String valeur, String quoi) {
        try {
            return Integer.parseInt(valeur == null ? "" : valeur.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException(quoi + " invalide");
        }
    }
}
