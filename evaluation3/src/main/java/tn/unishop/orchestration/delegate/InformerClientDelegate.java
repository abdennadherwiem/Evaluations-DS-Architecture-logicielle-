package tn.unishop.orchestration.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Service Task « Informer le client » : réutilisée par TOUTES les fins du processus.
 * Le paramètre d'entrée local « issue » (défini dans le BPMN) indique le cas :
 *   CONFIRMEE, PRODUIT_INEXISTANT, RUPTURE_STOCK, REFUS_GESTIONNAIRE, REJET_UNISHOP.
 *
 * Elle rédige le message destiné au client, le journalise et le garde dans les variables
 * « resultat » et « messageClient » (visibles dans Cockpit et via la façade REST).
 * Pour une commande confirmée, l'e-mail réel est envoyé par le service UniShop lui-même
 * (NotificationService de l'évaluation 2) : l'orchestrateur ne le duplique pas.
 */
@Component("informerClient")
public class InformerClientDelegate implements JavaDelegate {

    private static final Logger LOG = LoggerFactory.getLogger(InformerClientDelegate.class);

    @Override
    public void execute(DelegateExecution execution) {
        String issue = Variables.texte(execution, "issue");
        String nom = Variables.texte(execution, "nom");
        String produit = Variables.texte(execution, "produitNom");
        Long quantite = Variables.entier(execution, "quantite");

        String message = switch (issue == null ? "" : issue) {
            case "CONFIRMEE" -> "Bonjour " + nom + ", votre commande n°" + execution.getVariable("commandeId")
                    + " (" + quantite + " x " + produit + ", " + execution.getVariable("montantTotal")
                    + " TND) est enregistrée, statut " + execution.getVariable("statutCommande") + ".";
            case "PRODUIT_INEXISTANT" -> "Bonjour " + nom + ", le produit n°" + execution.getVariable("produitId")
                    + " n'existe pas dans le catalogue UniShop.";
            case "RUPTURE_STOCK" -> "Bonjour " + nom + ", stock insuffisant pour " + quantite + " x " + produit
                    + (execution.getVariable("motifRejet") != null ? " (" + execution.getVariable("motifRejet") + ")" : "")
                    + ". Votre commande n'a pas été enregistrée.";
            case "REFUS_GESTIONNAIRE" -> "Bonjour " + nom + ", votre commande de " + execution.getVariable("montant")
                    + " TND n'a pas été validée par le gestionnaire"
                    + (execution.getVariable("commentaire") != null ? " : " + execution.getVariable("commentaire") : "") + ".";
            case "REJET_UNISHOP" -> "Bonjour " + nom + ", UniShop a rejeté la commande : "
                    + execution.getVariable("motifRejet") + ".";
            default -> throw new IllegalStateException("Paramètre 'issue' inconnu : " + issue);
        };

        execution.setVariable("resultat", issue);
        execution.setVariable("messageClient", message);
        LOG.info("[ORCHESTRATEUR] [NOTIFICATION CLIENT {}] {} → {}",
                issue, Variables.texte(execution, "email"), message);
    }
}
