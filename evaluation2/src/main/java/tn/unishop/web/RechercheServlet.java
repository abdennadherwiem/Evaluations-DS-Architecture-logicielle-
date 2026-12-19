package tn.unishop.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** GET /recherche?q=... : recherche par nom ou catégorie. */
@WebServlet("/recherche")
public class RechercheServlet extends BaseServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        executer(resp, () -> {
            String q = req.getParameter("q") == null ? "" : req.getParameter("q");
            req.setAttribute("terme", q);
            req.setAttribute("produits", app().catalogue().rechercher(q));
            afficher("recherche", req, resp);
        });
    }
}
