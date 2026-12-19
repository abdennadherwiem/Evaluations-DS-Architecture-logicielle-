# Évaluation 3 : orchestration SOA de UniShop avec BPMN 2.0 (Camunda)

Ce document répond au livrable demandé : **un processus BPMN exécutable intégrant les services
Web de UniShop, avec l'explication de la logique d'orchestration et des principes SOA mis en œuvre.**

Les outils sont ceux des deux supports du cours :
- **moteur Camunda 7 embarqué dans Spring Boot** (article DZone) : webapps Cockpit / Tasklist,
  base H2 du moteur (tables `ACT_RE_*`, `ACT_RU_*`, `ACT_HI_*`) ;
- **TP2 « Orchestration de services avec Camunda »** : modélisation avec Camunda Modeler,
  formulaires intégrés (*embedded forms*), User Task assignée à `john`, Service Task Java
  (`JavaDelegate`), appel d'un service REST par le connecteur `http-connector` et lecture
  du JSON avec `S(response).prop(...)`.

---

## 1. Point de départ : les services de UniShop (évaluation 2)

L'évaluation 2 a exposé les fonctionnalités métier de UniShop sous forme d'API REST
(`http://localhost:8586/UniShopV2/api`). Ces **services Web** sont réutilisés tels quels,
sans aucune modification de leur code :

| Service UniShop (évaluation 2) | Rôle | Utilisé par le processus dans |
|---|---|---|
| `GET /api/produits/{id}` | Service **Catalogue** : prix, stock | « Consulter le produit » (connecteur HTTP) |
| `POST /api/commandes` | Service **Commandes** : enregistre la commande (transaction MySQL) et notifie le client | « Créer la commande » (Service Task Java) |
| `GET /api/commandes/{id}` | Service **Commandes** : relit une commande | « Vérifier la commande » (connecteur HTTP) |
| `GET /api/health` | État du service | Vérifié par `lancer.bat` et `scenarios.bat` |

Chaque service est **autonome** et ne sait rien des autres ni du processus. C'est
l'orchestrateur qui décide **quand** et **dans quel ordre** les appeler.

## 2. Le processus métier : « Traitement d'une commande UniShop »

![Processus BPMN](processus-traitement-commande.png)

Fichier exécutable : `src/main/resources/bpmn/traitement-commande.bpmn`
(id `traitementCommandeUniShop`, *Executable* coché). Il s'ouvre dans **Camunda Modeler**.

### 2.1 Déroulement

| # | Élément BPMN | Type | Ce qu'il fait |
|---|---|---|---|
| 0 | Demande de commande reçue | Start Event + formulaire `demarrer-commande.html` | Le client saisit nom, e-mail, produit et quantité (Tasklist ou façade REST) |
| 1 | Consulter le produit | Service Task, **connecteur `http-connector`** | `GET ${unishopApi.url}/produits/${produitId}` puis lecture du JSON : `produitNom`, `prixUnitaire`, `stockDisponible`, `produitStatus` |
| – | Produit existe ? | Passerelle exclusive | `${produitStatus == 404}` → informer le client et terminer « Produit inexistant » |
| 2 | Calculer le montant et vérifier le stock | Service Task Java `${preparerCommande}` | `montant = prix × quantité`, `stockSuffisant`, `validationRequise = montant > 500 TND` |
| – | Stock suffisant ? | Passerelle exclusive | non → « Refusée : stock insuffisant », **sans appeler** le service de commande |
| – | Montant > seuil ? | Passerelle exclusive | oui → tâche humaine, non → création directe |
| 3 | Valider la commande (gestionnaire) | **User Task**, assignee `john`, formulaire `valider-commande.html` | John voit le client, le produit et le montant, puis approuve ou refuse avec un commentaire |
| – | Approuvée ? | Passerelle exclusive | non → « Refusée par le gestionnaire » |
| 4 | Créer la commande | Service Task Java `${creerCommande}` | `POST /api/commandes`. 201 → `commandeId` ; 409 → erreur BPMN `STOCK_INSUFFISANT` ; 400/404 → erreur BPMN `COMMANDE_REJETEE` |
| – | Stock insuffisant (409) / Rejetée (400/404) | **Événements d'erreur frontière** | Détournent le flux vers l'information du client |
| 5 | Vérifier la commande | Service Task, **connecteur `http-connector`** | `GET /api/commandes/${commandeId}` → `statutCommande` |
| 6 | Informer le client | Service Task Java `${informerClient}` (paramètre `issue`) | Une seule implémentation pour les 5 fins : rédige le message `messageClient` et fixe `resultat` |

**5 fins possibles** : Commande confirmée · Produit inexistant · Refusée : stock insuffisant ·
Refusée par le gestionnaire · Rejetée par UniShop.

### 2.2 Données échangées (variables du processus)

```text
Formulaire / façade        nom, email, produitId, quantite
Service Catalogue      →   produitStatus, produitNom, prixUnitaire, stockDisponible
Règle d'orchestration  →   montant, stockSuffisant, validationRequise
Tâche humaine (john)   →   approuvee, commentaire
Service Commandes      →   commandeId, montantTotal, notificationEnvoyee, creationStatusHttp, motifRejet
Service Commandes      →   statutCommande, verificationStatus
Fin                    →   resultat, messageClient
```

Toutes ces variables sont visibles dans **Cockpit** (onglet *Variables* de l'instance) et via la façade REST.

## 3. La logique d'orchestration : le rôle de l'orchestrateur

Dans une **orchestration**, un chef d'orchestre central (ici le moteur Camunda, guidé par le
modèle BPMN) **coordonne** des services qui ne se connaissent pas :

```text
                         ┌──────────────────────────────────────────┐
  Client / Tasklist ───► │  ORCHESTRATEUR (Camunda + BPMN 2.0)      │
  Façade REST       ───► │  - ordre des appels, décisions            │
                         │  - état de chaque commande (base H2)      │
                         │  - erreurs, reprises, tâche humaine       │
                         └───┬─────────────┬──────────────┬─────────┘
                    GET produit     POST commande    GET commande        (HTTP / JSON)
                             ▼             ▼              ▼
                     ┌──────────────────────────────────────────┐
                     │ Services UniShop (évaluation 2, Tomcat)  │
                     │ Catalogue · Commandes (+ notification)   │
                     └──────────────────────────────────────────┘
```

Ce que fait concrètement l'orchestrateur, et que les services ne font pas :

1. **Il séquence les appels.** Le produit est consulté avant la commande, et la vérification
   n'a lieu qu'après une création réussie. Cet ordre est écrit **dans le modèle BPMN**, pas dans le code de UniShop.
2. **Il prend les décisions métier du processus** (passerelles) à partir des réponses des services :
   produit inexistant, stock insuffisant, seuil de validation.
3. **Il intègre l'humain.** La User Task suspend le processus, parfois pendant des heures. L'état est
   **persisté** dans la base du moteur : l'application peut être redémarrée sans perdre la commande en attente.
4. **Il traduit les réponses techniques en événements métier.** Un `409` du service devient
   l'erreur BPMN `STOCK_INSUFFISANT`, capturée par un événement frontière visible sur le diagramme.
5. **Il distingue erreur métier et panne technique.**
   - Erreur **métier** (409, 400, 404) → `BpmnError` → un chemin prévu dans le modèle.
   - Panne **technique** (UniShop arrêté, 503, timeout) → exception. Les tâches qui appellent UniShop sont
     `asyncBefore` avec `failedJobRetryTimeCycle = R3/PT10S` : le moteur **réessaie**, puis ouvre
     un **incident** dans Cockpit. On peut alors redémarrer Tomcat et cliquer sur *Retry* : le processus
     reprend là où il s'était arrêté.
6. **Il garde la trace complète** (`history-level: full`) : chaque étape, chaque variable et chaque durée,
   consultables dans Cockpit et dans les tables `ACT_HI_*` de la base H2.

### Orchestration ou chorégraphie ?

Dans une **chorégraphie**, chaque service réagirait aux événements des autres, sans chef central.
Le processus serait alors dispersé dans le code des services. Ici, la logique est **centralisée et visible** :
le diagramme BPMN est à la fois la documentation pour le métier et le programme exécuté.
Pour changer le seuil de validation ou ajouter une étape, on modifie le processus, pas UniShop.

## 4. Les deux manières de consommer un service REST (comme dans le TP2)

| | Connecteur `http-connector` | Service Task Java (`JavaDelegate`) |
|---|---|---|
| Utilisé pour | `GET /produits/{id}`, `GET /commandes/{id}` | `POST /commandes` |
| Où est l'appel | **Dans le BPMN** (onglet *Connector* du Modeler) : `url`, `method`, `headers` | Dans `CreerCommandeDelegate` (`java.net.http.HttpClient`) |
| Lecture du JSON | Expression `${S(response).prop("stock").numberValue()}` (Spin) | `Spin.JSON(corps).prop("commande").prop("id")` |
| Intérêt | Aucun code : idéal pour une lecture simple | Contrôle fin des codes HTTP → erreurs BPMN différentes |

Différence avec le TP2 : le TP utilisait des *scripts JavaScript* (moteur Nashorn de Java 8).
Ce moteur n'existe plus depuis Java 15. Les mêmes mappings sont donc écrits en **expressions JUEL**
(`${...}`), qui fonctionnent sur Java 17+ sans dépendance supplémentaire.

L'adresse des services n'apparaît **jamais** dans le BPMN : elle vient du bean `unishopApi`
(`application.yaml` → `unishop.api.url`). On change d'environnement sans toucher au processus.

## 5. Exposer UniShop en tant que services Web : les trois niveaux

1. **Services de base** : l'API REST de UniShop (évaluation 2), consommée par le processus.
2. **Service composite** : le processus lui-même est exposé comme service web par la **façade REST**
   de l'orchestrateur :
   - `POST /orchestration/commandes` démarre une commande et répond `202 Accepted`, avec un lien de suivi ;
   - `GET /orchestration/commandes/{id}` renvoie l'état, les étapes parcourues, la tâche en attente, les incidents et le résultat.

   Le client ne connaît ni Camunda ni l'enchaînement des appels à UniShop.
3. **API du moteur** : `http://localhost:8080/engine-rest` (API REST standard de Camunda), par exemple
   `POST /engine-rest/process-definition/key/traitementCommandeUniShop/start` ou
   `POST /engine-rest/task/{id}/complete` pour valider une tâche depuis une autre application.

## 6. Principes SOA mis en œuvre

| Principe SOA | Où on le voit dans le projet |
|---|---|
| **Contrat de service standardisé** | Les services UniShop exposent un contrat REST/JSON stable (URL, champs, codes HTTP 200/201/400/404/409/503, décrit dans `evaluation2/docs/API.md`). L'orchestrateur ne dépend que de ce contrat : les tests le remplacent par un faux serveur qui le respecte |
| **Couplage faible** | UniShop ne connaît pas le processus. Le processus ne connaît qu'une URL configurable. Les deux tournent dans des serveurs différents (Tomcat 8586 / Spring Boot 8080), avec des bases différentes (MySQL / H2) |
| **Abstraction** | Le processus ignore le SQL, la transaction et l'envoi d'e-mail de UniShop. Seul le résultat du service compte |
| **Réutilisabilité** | Les mêmes services servent le site web JSP, l'API et maintenant le processus. `informerClient` est une seule implémentation pour les 5 fins |
| **Autonomie** | Chaque service garde ses règles. La validation de la quantité et de l'e-mail reste dans UniShop : quand il répond 400, le processus suit le chemin « Rejetée par UniShop » au lieu de dupliquer la règle |
| **Sans état (*statelessness*)** | Les services UniShop ne gardent aucun état de conversation. L'état long du processus (attente de john) est porté par le moteur |
| **Composabilité** | Trois services de base composés en un service de plus haut niveau, « Traiter une commande », lui-même exposé en REST |
| **Découvrabilité** | Contrats documentés (`API.md`, ce document), processus listé par `/engine-rest/process-definition` et visible dans Cockpit |
| **Séparation métier / technique** | Logique métier (BPMN, lisible par un analyste) séparée de l'implémentation (services Java) : c'est le pont que décrit le TP2 entre conception et exécution |

## 7. Limites et pistes

- **Idempotence du POST.** Si UniShop enregistre la commande mais que la réponse se perd (timeout),
  la reprise automatique peut créer une deuxième commande. En production, il faudrait une clé d'idempotence
  (par exemple la *business key* `CMD-...` envoyée à UniShop et contrôlée par le service).
- **Contrôle du stock en deux temps.** Le stock lu à l'étape 1 peut changer avant l'étape 4. Le cas est
  couvert : UniShop renvoie 409 et l'événement frontière ramène au même refus.
- **Notification.** L'e-mail de confirmation est envoyé par UniShop. Les refus sont seulement journalisés par
  l'orchestrateur. Un service de notification séparé, ou un événement publié sur un bus (ESB, file de messages),
  serait l'étape suivante, vers une architecture événementielle.
- **Sécurité.** Pas d'authentification sur la façade ni sur `/engine-rest`. Les autorisations Camunda (TP2, *Admin → Authorizations*)
  et un jeton sur l'API seraient nécessaires en production.
