package tn.unishop.orchestration.api;

import org.camunda.bpm.engine.HistoryService;
import org.camunda.bpm.engine.RuntimeService;
import org.camunda.bpm.engine.TaskService;
import org.camunda.bpm.engine.history.HistoricActivityInstance;
import org.camunda.bpm.engine.history.HistoricProcessInstance;
import org.camunda.bpm.engine.history.HistoricVariableInstance;
import org.camunda.bpm.engine.runtime.Incident;
import org.camunda.bpm.engine.runtime.ProcessInstance;
import org.camunda.bpm.engine.task.Task;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * FAÇADE REST de l'orchestrateur : le processus BPMN est lui-même exposé comme un service web
 * (service composite construit à partir des services UniShop).
 *
 *   POST /orchestration/commandes            démarre le processus « Traitement d'une commande »
 *   GET  /orchestration/commandes/{id}       état de l'instance : étapes, variables, tâche en attente
 *
 * Le client ne connaît ni Camunda ni l'ordre des appels aux services UniShop :
 * il dépose une demande, et l'orchestrateur coordonne le reste.
 * (L'API générique du moteur reste disponible sur /engine-rest.)
 */
@RestController
@RequestMapping("/orchestration/commandes")
public class OrchestrationController {

    public static final String PROCESSUS = "traitementCommandeUniShop";

    private final RuntimeService runtime;
    private final HistoryService history;
    private final TaskService tasks;

    public OrchestrationController(RuntimeService runtime, HistoryService history, TaskService tasks) {
        this.runtime = runtime;
        this.history = history;
        this.tasks = tasks;
    }

    /** Corps attendu : { "nom": "...", "email": "...", "produitId": 2, "quantite": 3 } */
    public record DemandeCommande(String nom, String email, Long produitId, Long quantite) { }

    @PostMapping
    public ResponseEntity<Map<String, Object>> demarrer(@RequestBody DemandeCommande d) {
        List<String> erreurs = new ArrayList<>();
        if (d.nom() == null || d.nom().isBlank()) erreurs.add("Le champ 'nom' est obligatoire");
        if (d.email() == null || d.email().isBlank()) erreurs.add("Le champ 'email' est obligatoire");
        if (d.produitId() == null) erreurs.add("Le champ 'produitId' est obligatoire");
        if (d.quantite() == null) erreurs.add("Le champ 'quantite' est obligatoire");
        if (!erreurs.isEmpty()) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("status", 400);
            e.put("erreur", "Requête invalide");
            e.put("details", erreurs);
            return ResponseEntity.badRequest().body(e);
        }

        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("nom", d.nom().trim());
        variables.put("email", d.email().trim());
        variables.put("produitId", d.produitId());
        variables.put("quantite", d.quantite());

        String businessKey = "CMD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        ProcessInstance pi = runtime.startProcessInstanceByKey(PROCESSUS, businessKey, variables);

        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("processInstanceId", pi.getId());
        corps.put("businessKey", businessKey);
        corps.put("etat", "DEMARRE");
        corps.put("suivi", "/orchestration/commandes/" + pi.getId());
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .location(URI.create("/orchestration/commandes/" + pi.getId()))
                .body(corps);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> etat(@PathVariable String id) {
        HistoricProcessInstance hpi = history.createHistoricProcessInstanceQuery().processInstanceId(id).singleResult();
        if (hpi == null) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("status", 404);
            e.put("erreur", "Instance de processus introuvable : " + id);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e);
        }

        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("processInstanceId", hpi.getId());
        corps.put("businessKey", hpi.getBusinessKey());
        corps.put("etat", hpi.getEndTime() == null ? "EN_COURS" : "TERMINE");
        corps.put("debut", hpi.getStartTime());
        corps.put("fin", hpi.getEndTime());

        List<Map<String, Object>> etapes = new ArrayList<>();
        for (HistoricActivityInstance a : history.createHistoricActivityInstanceQuery()
                .processInstanceId(id).orderByHistoricActivityInstanceStartTime().asc().list()) {
            if (a.getActivityName() == null || a.getActivityType().contains("Gateway")) continue;
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("etape", a.getActivityName());
            e.put("type", a.getActivityType());
            e.put("terminee", a.getEndTime() != null);
            etapes.add(e);
        }
        corps.put("etapes", etapes);

        Task tache = tasks.createTaskQuery().processInstanceId(id).singleResult();
        if (tache != null) {
            Map<String, Object> t = new LinkedHashMap<>();
            t.put("id", tache.getId());
            t.put("nom", tache.getName());
            t.put("assignee", tache.getAssignee());
            corps.put("tacheEnAttente", t);
        }

        List<Incident> incidents = runtime.createIncidentQuery().processInstanceId(id).list();
        if (!incidents.isEmpty()) {
            List<String> m = new ArrayList<>();
            for (Incident i : incidents) m.add(i.getActivityId() + " : " + i.getIncidentMessage());
            corps.put("incidents", m);
        }

        Map<String, Object> variables = new LinkedHashMap<>();
        for (HistoricVariableInstance v : history.createHistoricVariableInstanceQuery()
                .processInstanceId(id).orderByVariableName().asc().list()) {
            if (v.getActivityInstanceId() != null && !v.getActivityInstanceId().equals(id)) continue; // variables locales
            variables.put(v.getName(), v.getValue());
        }
        corps.put("variables", variables);
        return ResponseEntity.ok(corps);
    }
}
