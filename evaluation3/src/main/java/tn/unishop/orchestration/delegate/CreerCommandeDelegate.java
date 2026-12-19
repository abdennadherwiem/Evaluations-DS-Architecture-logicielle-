package tn.unishop.orchestration.delegate;

import org.camunda.bpm.engine.delegate.BpmnError;
import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.camunda.spin.json.SpinJsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tn.unishop.orchestration.unishop.UniShopClient;

import java.io.IOException;

import static org.camunda.spin.Spin.JSON;

/**
 * Service Task « Créer la commande » : appelle POST /api/commandes de UniShop.
 *
 * Traduction des réponses du service en langage BPMN :
 *   201        → variables commandeId, montantTotal, notificationEnvoyee ; le processus continue
 *   409        → BpmnError STOCK_INSUFFISANT  (erreur MÉTIER : capturée par un événement frontière)
 *   400 / 404  → BpmnError COMMANDE_REJETEE   (erreur MÉTIER)
 *   5xx / panne réseau → exception TECHNIQUE  (le moteur réessaie, puis crée un incident dans Cockpit)
 */
@Component("creerCommande")
public class CreerCommandeDelegate implements JavaDelegate {

    private static final Logger LOG = LoggerFactory.getLogger(CreerCommandeDelegate.class);

    private final UniShopClient unishop;

    public CreerCommandeDelegate(UniShopClient unishop) {
        this.unishop = unishop;
    }

    @Override
    public void execute(DelegateExecution execution) throws IOException {
        String nom = Variables.texte(execution, "nom");
        String email = Variables.texte(execution, "email");
        Long produitId = Variables.entier(execution, "produitId");
        Long quantite = Variables.entier(execution, "quantite");

        LOG.info("[ORCHESTRATEUR] POST {}/commandes : client={}, produit={}, quantite={}",
                unishop.getBaseUrl(), email, produitId, quantite);

        UniShopClient.Reponse r = unishop.creerCommande(nom, email,
                produitId == null ? 0 : produitId, quantite == null ? 0 : quantite);
        execution.setVariable("creationStatusHttp", r.status());

        switch (r.status()) {
            case 201 -> {
                SpinJsonNode json = JSON(r.corps());
                SpinJsonNode commande = json.prop("commande");
                long commandeId = commande.prop("id").numberValue().longValue();
                execution.setVariable("commandeId", commandeId);
                execution.setVariable("montantTotal", commande.prop("montantTotal").numberValue().doubleValue());
                if (json.hasProp("notification")) {
                    execution.setVariable("notificationEnvoyee",
                            json.prop("notification").prop("envoyee").boolValue());
                }
                LOG.info("[ORCHESTRATEUR] commande UniShop n°{} créée (HTTP 201)", commandeId);
            }
            case 409 -> {
                String motif = motif(r.corps());
                execution.setVariable("motifRejet", motif);
                LOG.warn("[ORCHESTRATEUR] UniShop refuse la commande (409) : {}", motif);
                throw new BpmnError("STOCK_INSUFFISANT", motif);
            }
            case 400, 404 -> {
                String motif = motif(r.corps());
                execution.setVariable("motifRejet", motif);
                LOG.warn("[ORCHESTRATEUR] UniShop rejette la commande ({}) : {}", r.status(), motif);
                throw new BpmnError("COMMANDE_REJETEE", motif);
            }
            default -> throw new IllegalStateException(
                    "Service commandes UniShop en erreur (HTTP " + r.status() + ") : " + motif(r.corps()));
        }
    }

    /** Message d'erreur de UniShop : { "status":..., "erreur": "...", "details": [...] } */
    static String motif(String corps) {
        try {
            SpinJsonNode json = JSON(corps);
            StringBuilder m = new StringBuilder(json.hasProp("erreur") ? json.prop("erreur").stringValue() : "Erreur");
            if (json.hasProp("details") && json.prop("details").isArray()) {
                for (SpinJsonNode d : json.prop("details").elements()) m.append(" ; ").append(d.stringValue());
            }
            return m.toString();
        } catch (RuntimeException e) {
            return corps == null ? "" : corps;
        }
    }
}
