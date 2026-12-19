package tn.unishop.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.unishop.exception.StockInsuffisantException;
import tn.unishop.exception.ValidationException;
import tn.unishop.model.CommandeRequest;
import tn.unishop.model.ResultatCommande;

import java.io.IOException;

/**
 * GET  /commande?id=... : formulaire
 * POST /commande        : passage de la commande
 *
 * Avant : ~100 lignes mêlant lecture HTTP, validation, SQL (via DAO), e-mail et navigation.
 * Après : lecture du formulaire → CommandeService → choix de la vue.
 */
@WebServlet("/commande")
public class CommandeServlet extends BaseServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        executer(resp, () -> {
            req.setAttribute("produit", app().catalogue().trouverProduit(entier(req.getParameter("id"), "Identifiant")));
            afficher("commande", req, resp);
        });
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        executer(resp, () -> {
            int produitId = entier(req.getParameter("produitId"), "Identifiant de produit");
            try {
                int quantite = entier(req.getParameter("quantite"), "Quantité");
                ResultatCommande r = app().commandes().passerCommande(CommandeRequest.unProduit(
                        req.getParameter("nom"), req.getParameter("email"), produitId, quantite));
                req.setAttribute("resultat", r);
                afficher("confirmation", req, resp);
            } catch (ValidationException | StockInsuffisantException e) {
                // On réaffiche le formulaire avec le message, comme dans la version initiale
                req.setAttribute("erreur", e.getMessage());
                req.setAttribute("produit", app().catalogue().trouverProduit(produitId));
                afficher("commande", req, resp);
            }
        });
    }
}
