package tn.unishop.orchestration;

import org.camunda.bpm.spring.boot.starter.annotation.EnableProcessApplication;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Orchestrateur UniShop : application Spring Boot avec le moteur Camunda 7 EMBARQUÉ.
 *
 * Au démarrage :
 *  - le moteur BPMN est créé (base H2 ./camunda-h2-database) ;
 *  - le processus bpmn/traitement-commande.bpmn est déployé (META-INF/processes.xml) ;
 *  - les webapps Cockpit / Tasklist / Admin sont servies sur http://localhost:8080 ;
 *  - l'API REST du moteur est exposée sur http://localhost:8080/engine-rest ;
 *  - la façade REST métier est exposée sur http://localhost:8080/orchestration/commandes.
 *
 * @EnableProcessApplication : fait de cette application une « Process Application »
 * (comme la classe ServletProcessApplication du TP2), ce qui permet aussi de servir
 * les formulaires « embedded:app:forms/... » depuis src/main/resources/static/forms.
 */
@SpringBootApplication
@EnableProcessApplication("unishop-orchestration")
public class OrchestrateurApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrchestrateurApplication.class, args);
    }
}
