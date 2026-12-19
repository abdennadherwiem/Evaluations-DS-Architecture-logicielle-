# UniShop v3 : orchestration SOA avec BPMN 2.0 (Évaluation 3)

Un **processus BPMN exécutable** (Camunda 7 embarqué dans Spring Boot) qui **orchestre les services
REST de UniShop** développés à l'évaluation 2 : consulter le produit, contrôler le stock, faire valider
par un gestionnaire au-delà de 500 TND, créer la commande, la vérifier et informer le client.

| Livrable | Où |
|---|---|
| Processus BPMN exécutable | `src/main/resources/bpmn/traitement-commande.bpmn` (s'ouvre dans Camunda Modeler) |
| Image du processus | `docs/processus-traitement-commande.png` / `.svg` |
| **Logique d'orchestration et principes SOA** | **[docs/ORCHESTRATION.md](docs/ORCHESTRATION.md)** |
| Intégration des services (code) | `src/main/java/tn/unishop/orchestration/` |
| Formulaires Tasklist | `src/main/resources/static/forms/` |
| Tests automatiques du processus (9 scénarios) | `src/test/java/` → `tester.bat` |
| Démonstration de bout en bout | `scenarios.bat` |

```text
evaluation3/
├── pom.xml                          Spring Boot 3.3 + Camunda 7.22 (webapps, REST, connect, spin) + H2
├── lancer.bat · tester.bat · scenarios.bat
├── scripts/                         trouver-maven.bat (installe Maven si besoin), scenarios.ps1
├── docs/                            ORCHESTRATION.md + image du processus
└── src/main/
    ├── java/tn/unishop/orchestration/
    │   ├── OrchestrateurApplication.java   @SpringBootApplication + @EnableProcessApplication
    │   ├── unishop/     UniShopApiConfig (bean « unishopApi »), UniShopClient (HTTP)
    │   ├── delegate/    PreparerCommande, CreerCommande, InformerClient (JavaDelegate), JournalEtapes
    │   ├── api/         OrchestrationController : façade REST /orchestration/commandes
    │   └── config/      UtilisateursInitializer : crée john/john (groupe gestionnaires)
    └── resources/
        ├── application.yaml        port 8080, H2, demo/demo, URL des services UniShop
        ├── META-INF/processes.xml  descripteur de Process Application (comme le TP2)
        ├── bpmn/traitement-commande.bpmn
        └── static/forms/           demarrer-commande.html, valider-commande.html
```

## Démarrage (Windows)

Prérequis : **JDK 17+**. Pour la démonstration réelle : **UniShopV2 déployé sur Tomcat**
(`build_and_deploy.bat` de l'évaluation 2) et **MySQL démarré**.
Maven n'est pas obligatoire : les scripts le téléchargent dans `.outils\` s'il est absent.
Le projet s'ouvre aussi dans IntelliJ ou Eclipse comme projet Maven (classe `OrchestrateurApplication`).

```bat
:: 1. Tests du processus (ni Tomcat ni MySQL nécessaires)
tester.bat

:: 2. Démarrer l'orchestrateur (le 1er lancement télécharge les dépendances)
lancer.bat

:: 3. Dans une autre fenêtre : les 6 scénarios contre le vrai UniShopV2
scenarios.bat
```

| Adresse | Contenu |
|---|---|
| http://localhost:8080 | Camunda : **Cockpit**, **Tasklist**, **Admin** (`demo` / `demo`, gestionnaire `john` / `john`) |
| http://localhost:8080/orchestration/commandes | Façade REST de l'orchestrateur (POST pour démarrer, GET `/{id}` pour suivre) |
| http://localhost:8080/engine-rest/process-definition | API REST du moteur Camunda |
| http://localhost:8080/h2-console | Base du moteur (JDBC URL `jdbc:h2:file:./camunda-h2-database`, user `sa`) |

Si Tomcat n'utilise pas le port 8586, modifiez `unishop.api.url` dans `src/main/resources/application.yaml`.

## Démonstration dans Camunda (comme le TP2)

1. **Cockpit** (`demo`/`demo`) → *Process Definitions* : « Traitement d'une commande UniShop » est déployé.
2. **Tasklist** → *Start process* → « Traitement d'une commande UniShop » : remplir le formulaire.
   - produit **2** × **3** (149,70 TND) → la commande est créée tout de suite dans UniShop ;
   - produit **1** × **1** (1 899 TND) → le processus s'arrête sur **« Valider la commande »**.
3. Se reconnecter en **`john`/`john`** (de préférence dans un autre navigateur) → Tasklist → la tâche
   affiche le client, le produit et le montant → cocher « J'approuve » → *Complete*.
4. **Cockpit** → l'instance : chemin parcouru, variables (`commandeId`, `statutCommande`, `messageClient`…).
5. Vérifier dans UniShop : `http://localhost:8586/UniShopV2/api/commandes` (ou la table `Commande` dans MySQL)
   et le stock décrémenté.
6. Panne : arrêter Tomcat et lancer une commande → **incident** dans Cockpit après les tentatives →
   redémarrer Tomcat → *Retry* → la commande se termine.

Captures conseillées pour le rapport : le diagramme dans le Modeler, le formulaire de départ, la tâche de john,
l'instance terminée dans Cockpit (avec ses variables), un incident puis sa reprise, et la sortie de `scenarios.bat`.

## Façade REST : exemple

```bat
curl -X POST http://localhost:8080/orchestration/commandes -H "Content-Type: application/json" ^
     -d "{\"nom\":\"Amina\",\"email\":\"amina@exemple.tn\",\"produitId\":2,\"quantite\":3}"
:: → 202 {"processInstanceId":"…","businessKey":"CMD-…","etat":"DEMARRE","suivi":"/orchestration/commandes/…"}

curl http://localhost:8080/orchestration/commandes/<processInstanceId>
:: → etat TERMINE, etapes, variables.resultat = CONFIRMEE, variables.messageClient
```
