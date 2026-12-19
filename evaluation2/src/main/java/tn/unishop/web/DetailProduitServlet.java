package tn.unishop.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** GET /produit?id=... : détail d'un produit. */
@WebServlet("/produit")
public class DetailProduitServlet extends BaseServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        executer(resp, () -> {
            req.setAttribute("produit", app().catalogue().trouverProduit(entier(req.getParameter("id"), "Identifiant")));
            afficher("detailProduit", req, resp);
        });
    }
}
