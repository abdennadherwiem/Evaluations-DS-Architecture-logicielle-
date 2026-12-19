package tn.unishop.gateway.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** /produits, /recherche?q=, /produit?id= : pages alimentées par catalogue-service. */
@WebServlet(urlPatterns = {"/produits", "/recherche", "/produit"})
public class CatalogueWeb extends BaseWeb {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        executer(resp, () -> {
            switch (req.getServletPath()) {
                case "/recherche": {
                    String q = req.getParameter("q") == null ? "" : req.getParameter("q").trim();
                    req.setAttribute("terme", q);
                    req.setAttribute("produits", get(services().catalogue, "/api/produits?q=" + URLEncoder.encode(q, StandardCharsets.UTF_8)));
                    afficher("recherche", req, resp);
                    break;
                }
                case "/produit":
                    req.setAttribute("produit", get(services().catalogue, "/api/produits/" + id(req.getParameter("id"))));
                    afficher("detailProduit", req, resp);
                    break;
                default:
                    req.setAttribute("produits", get(services().catalogue, "/api/produits"));
                    afficher("catalogue", req, resp);
            }
        });
    }
}
