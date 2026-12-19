package tn.unishop.gateway.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.unishop.commun.ApiException;
import tn.unishop.commun.HttpJson;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** /commande : formulaire (GET, catalogue-service) et envoi de la commande (POST, commande-service). */
@WebServlet("/commande")
public class CommandeWeb extends BaseWeb {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        executer(resp, () -> {
            req.setAttribute("produit", get(services().catalogue, "/api/produits/" + id(req.getParameter("id"))));
            afficher("commande", req, resp);
        });
    }

    @Override
    @SuppressWarnings("unchecked")
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        executer(resp, () -> {
            int produitId = id(req.getParameter("produitId"));
            Map<String, Object> demande = new LinkedHashMap<>();
            demande.put("nom", req.getParameter("nom"));
            demande.put("email", req.getParameter("email"));
            demande.put("produitId", produitId);
            try {
                demande.put("quantite", Integer.parseInt(req.getParameter("quantite")));
            } catch (NumberFormatException e) {
                demande.put("quantite", 0);
            }
            HttpJson.Reponse r = services().commande.post("/api/commandes", demande);
            if (r.status == 201) {
                req.setAttribute("resultat", r.json());
                afficher("confirmation", req, resp);
                return;
            }
            if (r.status == 400 || r.status == 409 || r.status == 404) {
                Map<String, Object> err = (Map<String, Object>) r.json();
                String msg = String.valueOf(err.get("erreur"));
                if (err.get("details") instanceof List) msg += " : " + String.join(", ", (List<String>) err.get("details"));
                req.setAttribute("erreur", msg);
                req.setAttribute("produit", get(services().catalogue, "/api/produits/" + produitId));
                afficher("commande", req, resp);
                return;
            }
            r.ouLeverErreur("commande-service");
            throw new ApiException(503, "Réponse inattendue de commande-service : " + r.status);
        });
    }
}
