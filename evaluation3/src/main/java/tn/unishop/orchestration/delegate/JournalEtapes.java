package tn.unishop.orchestration.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Écouteur d'exécution appelé à la fin de chaque étape du processus
 * (camunda:executionListener event="end" expression="${journal.etape(execution)}").
 * Il montre dans la console l'ordre dans lequel l'orchestrateur appelle les services.
 */
@Component("journal")
public class JournalEtapes {

    private static final Logger LOG = LoggerFactory.getLogger("ORCHESTRATEUR");

    public void etape(DelegateExecution execution) {
        String nom = execution.getCurrentActivityName();
        LOG.info("[ORCHESTRATEUR] commande {} | étape terminée : {}",
                execution.getBusinessKey(), nom != null ? nom : execution.getCurrentActivityId());
    }
}
