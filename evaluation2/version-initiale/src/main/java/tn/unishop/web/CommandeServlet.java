package tn.unishop.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.unishop.dao.CommandeDAO;
import tn.unishop.dao.ProduitDAO;
import tn.unishop.model.Produit;
import tn.unishop.util.EmailService;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;

@WebServlet("/commande")
public class CommandeServlet extends HttpServlet {
    private final ProduitDAO produitDAO = new ProduitDAO();
    private final CommandeDAO commandeDAO = new CommandeDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        try {
            int id = Integer.parseInt(request.getParameter("id"));
            var produit = produitDAO.trouverParId(id);
            if (produit.isEmpty()) { response.sendError(HttpServletResponse.SC_NOT_FOUND, "Produit introuvable."); return; }
            request.setAttribute("produit", produit.get());
            request.getRequestDispatcher("/WEB-INF/views/commande.jsp").forward(request, response);
        } catch (NumberFormatException e) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Identifiant invalide.");
        } catch (SQLException e) {
            throw new ServletException("Impossible d'ouvrir le formulaire de commande.", e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        String nom = request.getParameter("nom");
        String email = request.getParameter("email");
        try {
            int produitId = Integer.parseInt(request.getParameter("produitId"));
            int quantite = Integer.parseInt(request.getParameter("quantite"));

            Optional<Produit> produitOpt = produitDAO.trouverParId(produitId);

            if (nom == null || nom.isBlank() || email == null
                    || !email.trim().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                request.setAttribute("erreur", "Veuillez saisir un nom et une adresse e-mail valide.");
                request.setAttribute("produit", produitOpt.orElse(null));
                request.getRequestDispatcher("/WEB-INF/views/commande.jsp").forward(request, response);
                return;
            }

            // 1) Enregistrement de la commande en base (transaction)
            int commandeId = commandeDAO.enregistrer(nom.trim(), email.trim(), produitId, quantite);

            request.setAttribute("commandeId", commandeId);
            request.setAttribute("nomClient", nom.trim());

            // 2) Envoi de l'e-mail. Un échec d'e-mail NE DOIT PAS annuler la commande déjà enregistrée.
            //    On attrape aussi LinkageError (NoClassDefFoundError si un .jar manque dans WEB-INF/lib).
            try {
                Produit p = produitOpt.orElse(null);
                EmailService.envoyerConfirmation(
                        email.trim(), nom.trim(), commandeId,
                        p != null ? p.getNom() : null, quantite, p != null ? p.getPrix() : null);
                request.setAttribute("emailEnvoye", Boolean.TRUE);
                log("Commande #" + commandeId + " : e-mail envoyé à " + email.trim());
            } catch (Exception | LinkageError e) {
                log("Commande #" + commandeId + " enregistrée, mais e-mail NON envoyé : " + e, e);
                request.setAttribute("emailEnvoye", Boolean.FALSE);
                request.setAttribute("emailErreur", e.getClass().getSimpleName() + " : " + e.getMessage());
            }

            request.getRequestDispatcher("/WEB-INF/views/confirmation.jsp").forward(request, response);

        } catch (NumberFormatException e) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Identifiant ou quantité invalide.");
        } catch (IllegalArgumentException | SQLException e) {
            request.setAttribute("erreur", e.getMessage());
            try {
                int produitId = Integer.parseInt(request.getParameter("produitId"));
                request.setAttribute("produit", produitDAO.trouverParId(produitId).orElse(null));
                request.getRequestDispatcher("/WEB-INF/views/commande.jsp").forward(request, response);
            } catch (SQLException | NumberFormatException nested) {
                throw new ServletException("Impossible de traiter la commande.", nested);
            }
        }
    }
}
