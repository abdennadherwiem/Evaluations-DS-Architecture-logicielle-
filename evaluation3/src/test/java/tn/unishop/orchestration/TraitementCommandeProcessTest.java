package tn.unishop.orchestration;

import org.camunda.bpm.engine.HistoryService;
import org.camunda.bpm.engine.ManagementService;
import org.camunda.bpm.engine.RuntimeService;
import org.camunda.bpm.engine.TaskService;
import org.camunda.bpm.engine.history.HistoricVariableInstance;
import org.camunda.bpm.engine.runtime.Job;
import org.camunda.bpm.engine.task.Task;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tn.unishop.orchestration.api.OrchestrationController;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests du processus BPMN « Traitement d'une commande UniShop » :
 * le VRAI moteur Camunda exécute le VRAI fichier .bpmn, avec les vrais connecteurs HTTP
 * et les vrais delegates. Seul UniShop est remplacé par un faux serveur (même contrat REST).
 * Chaque test parcourt une branche du processus et vérifie l'événement de fin atteint.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "camunda.bpm.job-execution.enabled=false",                 // les jobs sont exécutés par le test
        "spring.datasource.url=jdbc:h2:mem:camunda-test;DB_CLOSE_DELAY=-1",
        "unishop.api.seuil-validation=500"
})
class TraitementCommandeProcessTest {

    private static final FauxServeurUniShop UNISHOP;

    static {
        try {
            UNISHOP = new FauxServeurUniShop();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @DynamicPropertySource
    static void proprietes(DynamicPropertyRegistry r) {
        r.add("unishop.api.url", UNISHOP::url);
    }

    @AfterAll
    static void arreter() { UNISHOP.arreter(); }

    @Autowired RuntimeService runtime;
    @Autowired TaskService tasks;
    @Autowired HistoryService history;
    @Autowired ManagementService management;
    @Autowired OrchestrationController facade;

    // ------------------------------------------------------------------ scénarios

    @Test
    @DisplayName("Petite commande : produit → stock → création → vérification → confirmée, sans validation humaine")
    void petiteCommandeConfirmee() {
        int posts = UNISHOP.postsRecus.get();
        String pi = demarrer("Amina Ben Ali", "amina@exemple.tn", 2, 3);   // 3 x 49.90 = 149.70

        executerJobs(pi);

        assertTermineSur(pi, "End_Confirmee");
        assertThat(var(pi, "montant")).isEqualTo(149.70);
        assertThat(var(pi, "validationRequise")).isEqualTo(false);
        assertThat(var(pi, "commandeId")).isNotNull();
        assertThat(var(pi, "statutCommande")).isEqualTo("EN_ATTENTE");
        assertThat(var(pi, "resultat")).isEqualTo("CONFIRMEE");
        assertThat(UNISHOP.postsRecus.get()).isEqualTo(posts + 1);
        assertPasPasseePar(pi, "Task_ValiderCommande");
    }

    @Test
    @DisplayName("Produit inexistant (GET → 404) : fin « Produit inexistant », aucune commande envoyée")
    void produitInexistant() {
        int posts = UNISHOP.postsRecus.get();
        String pi = demarrer("Karim", "karim@exemple.tn", 99, 1);

        executerJobs(pi);

        assertTermineSur(pi, "End_ProduitInexistant");
        assertThat(var(pi, "produitStatus")).isEqualTo(404);
        assertThat(var(pi, "resultat")).isEqualTo("PRODUIT_INEXISTANT");
        assertThat(UNISHOP.postsRecus.get()).isEqualTo(posts);
    }

    @Test
    @DisplayName("Stock insuffisant détecté par l'orchestrateur : refus sans appeler POST /commandes")
    void stockInsuffisantAvantCreation() {
        int posts = UNISHOP.postsRecus.get();
        String pi = demarrer("Karim", "karim@exemple.tn", 2, 41);          // stock = 40

        executerJobs(pi);

        assertTermineSur(pi, "End_RuptureStock");
        assertThat(var(pi, "stockSuffisant")).isEqualTo(false);
        assertThat(UNISHOP.postsRecus.get()).isEqualTo(posts);
    }

    @Test
    @DisplayName("Montant > seuil : tâche humaine pour john, puis approuvée → commande confirmée")
    void montantEleveApprouve() {
        String pi = demarrer("Sami", "sami@exemple.tn", 1, 1);             // 1899.00 > 500

        executerJobs(pi);
        Task tache = tasks.createTaskQuery().processInstanceId(pi).singleResult();
        assertThat(tache).isNotNull();
        assertThat(tache.getTaskDefinitionKey()).isEqualTo("Task_ValiderCommande");
        assertThat(tache.getAssignee()).isEqualTo("john");
        assertThat(runtime.getVariable(pi, "approuvee")).isEqualTo(false);  // valeur par défaut du formulaire

        tasks.complete(tache.getId(), Map.of("approuvee", true));
        executerJobs(pi);

        assertTermineSur(pi, "End_Confirmee");
        assertThat(var(pi, "montant")).isEqualTo(1899.00);
    }

    @Test
    @DisplayName("Montant > seuil : refusée par le gestionnaire → aucune commande envoyée")
    void montantEleveRefuse() {
        int posts = UNISHOP.postsRecus.get();
        String pi = demarrer("Sami", "sami@exemple.tn", 1, 2);

        executerJobs(pi);
        Task tache = tasks.createTaskQuery().processInstanceId(pi).singleResult();
        tasks.complete(tache.getId(), Map.of("approuvee", false, "commentaire", "Montant à confirmer par téléphone"));
        executerJobs(pi);

        assertTermineSur(pi, "End_Refusee");
        assertThat((String) var(pi, "messageClient")).contains("Montant à confirmer par téléphone");
        assertThat(UNISHOP.postsRecus.get()).isEqualTo(posts);
    }

    @Test
    @DisplayName("UniShop répond 409 au POST (stock vendu entre-temps) : erreur BPMN capturée par l'événement frontière")
    void conflitDeStockAuMomentDeLaCreation() {
        String pi = demarrer("Lina", "lina@exemple.tn", 3, 2);

        executerJobs(pi);

        assertTermineSur(pi, "End_RuptureStock");
        assertThat(var(pi, "creationStatusHttp")).isEqualTo(409);
        assertThat((String) var(pi, "motifRejet")).contains("Stock insuffisant");
        assertPasPasseePar(pi, "Task_VerifierCommande");
    }

    @Test
    @DisplayName("UniShop répond 400 au POST (e-mail invalide) : fin « Rejetée par UniShop »")
    void rejetParUniShop() {
        String pi = demarrer("Lina", "pas-un-email", 2, 1);

        executerJobs(pi);

        assertTermineSur(pi, "End_Rejetee");
        assertThat((String) var(pi, "motifRejet")).contains("e-mail");
    }

    @Test
    @DisplayName("UniShop en panne (503) : erreur technique → nouvelles tentatives puis incident (pas de fin métier)")
    void uniShopIndisponibleCreeUnIncident() {
        String pi = demarrer("Omar", "omar@exemple.tn", 500, 1);
        Job job = management.createJobQuery().processInstanceId(pi).singleResult();

        assertThatThrownBy(() -> management.executeJob(job.getId()));

        Job apres = management.createJobQuery().processInstanceId(pi).singleResult();
        assertThat(management.getJobExceptionStacktrace(apres.getId())).contains("indisponible");
        management.setJobRetries(apres.getId(), 1);                        // dernière tentative
        assertThatThrownBy(() -> management.executeJob(apres.getId()));

        assertThat(runtime.createIncidentQuery().processInstanceId(pi).count()).isEqualTo(1);
        assertThat(runtime.createProcessInstanceQuery().processInstanceId(pi).count()).isEqualTo(1); // toujours active
    }

    @Test
    @DisplayName("Façade REST de l'orchestrateur : POST → 202 + suivi, GET → état TERMINE et résultat")
    @SuppressWarnings("unchecked")
    void facadeRest() {
        ResponseEntity<Map<String, Object>> rep = facade.demarrer(
                new OrchestrationController.DemandeCommande("Nour", "nour@exemple.tn", 4L, 2L));
        assertThat(rep.getStatusCode().value()).isEqualTo(202);
        String pi = (String) rep.getBody().get("processInstanceId");
        assertThat((String) rep.getBody().get("businessKey")).startsWith("CMD-");

        executerJobs(pi);

        Map<String, Object> etat = facade.etat(pi).getBody();
        assertThat(etat.get("etat")).isEqualTo("TERMINE");
        assertThat(((Map<String, Object>) etat.get("variables")).get("resultat")).isEqualTo("CONFIRMEE");
        assertThat((List<?>) etat.get("etapes")).isNotEmpty();

        assertThat(facade.demarrer(new OrchestrationController.DemandeCommande(null, null, null, null))
                .getStatusCode().value()).isEqualTo(400);
        assertThat(facade.etat("inconnu").getStatusCode().value()).isEqualTo(404);
    }

    // ------------------------------------------------------------------ outils

    private String demarrer(String nom, String email, long produitId, long quantite) {
        Map<String, Object> v = new HashMap<>();
        v.put("nom", nom);
        v.put("email", email);
        v.put("produitId", produitId);
        v.put("quantite", quantite);
        return runtime.startProcessInstanceByKey(OrchestrationController.PROCESSUS, "TEST-" + System.nanoTime(), v).getId();
    }

    /** Exécute les jobs asynchrones (asyncBefore) jusqu'à la prochaine attente (tâche humaine ou fin). */
    private void executerJobs(String pi) {
        for (int i = 0; i < 20; i++) {
            List<Job> jobs = management.createJobQuery().processInstanceId(pi).executable().list();
            if (jobs.isEmpty()) return;
            for (Job j : jobs) management.executeJob(j.getId());
        }
    }

    private void assertTermineSur(String pi, String evenementDeFin) {
        assertThat(runtime.createProcessInstanceQuery().processInstanceId(pi).count())
                .as("le processus doit être terminé").isZero();
        assertThat(history.createHistoricActivityInstanceQuery().processInstanceId(pi)
                .activityId(evenementDeFin).count())
                .as("fin attendue : " + evenementDeFin).isEqualTo(1);
    }

    private void assertPasPasseePar(String pi, String activite) {
        assertThat(history.createHistoricActivityInstanceQuery().processInstanceId(pi)
                .activityId(activite).count()).isZero();
    }

    private Object var(String pi, String nom) {
        HistoricVariableInstance v = history.createHistoricVariableInstanceQuery()
                .processInstanceId(pi).variableName(nom).list().stream()
                .filter(x -> x.getActivityInstanceId() == null || x.getActivityInstanceId().equals(pi))
                .findFirst().orElse(null);
        return v == null ? null : v.getValue();
    }
}
