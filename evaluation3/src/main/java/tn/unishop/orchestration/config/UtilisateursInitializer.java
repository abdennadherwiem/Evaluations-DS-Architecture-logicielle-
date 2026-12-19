package tn.unishop.orchestration.config;

import org.camunda.bpm.engine.IdentityService;
import org.camunda.bpm.engine.identity.Group;
import org.camunda.bpm.engine.identity.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Crée l'utilisateur « john » (mot de passe john) du groupe « gestionnaires » :
 * c'est lui qui valide les commandes de montant élevé dans la Tasklist,
 * comme l'utilisateur john du TP2. (demo/demo est l'administrateur, voir application.yaml.)
 */
@Component
public class UtilisateursInitializer {

    private static final Logger LOG = LoggerFactory.getLogger(UtilisateursInitializer.class);

    private final IdentityService identity;

    public UtilisateursInitializer(IdentityService identity) {
        this.identity = identity;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void creerUtilisateurs() {
        if (identity.createGroupQuery().groupId("gestionnaires").singleResult() == null) {
            Group g = identity.newGroup("gestionnaires");
            g.setName("Gestionnaires UniShop");
            g.setType("WORKFLOW");
            identity.saveGroup(g);
        }
        if (identity.createUserQuery().userId("john").singleResult() == null) {
            User u = identity.newUser("john");
            u.setFirstName("John");
            u.setLastName("Gestionnaire");
            u.setEmail("john@unishop.tn");
            u.setPassword("john");
            identity.saveUser(u);
            identity.createMembership("john", "gestionnaires");
            LOG.info("[ORCHESTRATEUR] utilisateur john/john créé (groupe gestionnaires)");
        }
    }
}
