package tn.unishop.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** GET /produits : catalogue. */
@WebServlet("/produits")
public class CatalogueServlet extends BaseServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        executer(resp, () -> {
            req.setAttribute("produits", app().catalogue().listerProduits());
            afficher("catalogue", req, resp);
        });
    }
}
