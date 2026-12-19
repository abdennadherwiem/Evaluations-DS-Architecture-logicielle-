package tn.unishop.orchestration.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tn.unishop.orchestration.unishop.UniShopApiConfig;

/**
 * Service Task « Calculer le montant et vérifier le stock ».
 *
 * Entrée  : les variables produites par le connecteur « Consulter le produit »
 *           (produitStatus, prixUnitaire, stockDisponible) et la quantité saisie.
 * Sortie  : montant, stockSuffisant, validationRequise → utilisées par les passerelles.
 *
 * Si le service produit a répondu autre chose que 200 (UniShop arrêté, base indisponible...),
 * on lève une exception TECHNIQUE : le moteur crée un incident et réessaie (R3/PT10S).
 */
@Component("preparerCommande")
public class PreparerCommandeDelegate implements JavaDelegate {

    private static final Logger LOG = LoggerFactory.getLogger(PreparerCommandeDelegate.class);

    private final UniShopApiConfig config;

    public PreparerCommandeDelegate(UniShopApiConfig config) {
        this.config = config;
    }

    @Override
    public void execute(DelegateExecution execution) {
        Long status = Variables.entier(execution, "produitStatus");
        if (status == null || status != 200) {
            throw new IllegalStateException("Service produit UniShop indisponible (HTTP " + status + ")");
        }

        long quantite = valeur(Variables.entier(execution, "quantite"), "quantite");
        double prix = valeur(Variables.decimal(execution, "prixUnitaire"), "prixUnitaire");
        long stock = valeur(Variables.entier(execution, "stockDisponible"), "stockDisponible");

        double montant = Variables.arrondi(prix * quantite);
        // Seul le stock est contrôlé ici. Les règles de validation (quantité de 1 à 100, e-mail...)
        // restent dans le service UniShop : s'il les refuse (400), le processus suit « Rejetée par UniShop ».
        boolean stockSuffisant = quantite <= stock;
        boolean validationRequise = montant > config.getSeuilValidation();

        execution.setVariable("montant", montant);
        execution.setVariable("stockSuffisant", stockSuffisant);
        execution.setVariable("validationRequise", validationRequise);
        execution.setVariable("seuilValidation", config.getSeuilValidation());
        if (validationRequise) {
            // valeur par défaut de la case « J'approuve » du formulaire de validation
            execution.setVariable("approuvee", false);
        }

        LOG.info("[ORCHESTRATEUR] commande {} : {} x {} = {} TND, stock {} → stockSuffisant={}, validationRequise={}",
                execution.getBusinessKey(), quantite, prix, montant, stock, stockSuffisant, validationRequise);
    }

    private static <T> T valeur(T v, String nom) {
        if (v == null) throw new IllegalStateException("Variable manquante : " + nom);
        return v;
    }
}
