# UniShop v4 : architecture microservices (Évaluation 4)

UniShop (évaluation 2 : une seule application en couches) est découpée en **4 applications autonomes**,
chacune avec son WAR, sa configuration et, pour celles qui ont des données, **sa propre base**.

| Microservice | WAR / contexte | Domaine | Données | API |
|---|---|---|---|---|
| **api-gateway** | `unishop-v4.war` → `/unishop-v4` | Point d'entrée unique : site web + routage `/api/*` | aucune | `/api/health` (agrégé) + relais |
| **catalogue-service** | `catalogue-service.war` | Produits, catégories, **stock** | `catalogue_db` | `/api/produits`, `/api/categories`, `/api/reservations` (interne) |
| **commande-service** | `commande-service.war` | Clients, **commandes** (orchestration) | `commande_db` | `/api/commandes` |
| **notification-service** | `notification-service.war` | Confirmation client (journal ou Gmail) | aucune | `/api/notifications` |

```text
 Navigateur / Postman / curl
            │  HTTP (seule adresse publique : /unishop-v4)
            ▼
   ┌───────────────────┐  REST   ┌─────────────────────┐
   │   api-gateway     │────────►│  catalogue-service  │──► catalogue_db
   │ site web + /api/* │         └─────────▲───────────┘
   └───────┬───────────┘                   │ REST : réserver / confirmer / annuler le stock
           │ REST                ┌─────────┴───────────┐
           └────────────────────►│  commande-service   │──► commande_db
                                 └─────────┬───────────┘
                                           │ REST : POST /api/notifications
                                 ┌─────────▼───────────┐
                                 │ notification-service│──► journal Tomcat / SMTP Gmail
                                 └─────────────────────┘
```

## Démarrage rapide (Windows)

Prérequis : les mêmes qu'aux évaluations 1 et 2 (JDK 17+, Tomcat avec `CATALINA_HOME`, MySQL/XAMPP démarré, port 8586).

```bat
:: 1. Créer les deux bases (une par service)
C:\xampp\mysql\bin\mysql.exe -u root < database\catalogue_db.sql
C:\xampp\mysql\bin\mysql.exe -u root < database\commande_db.sql

:: 2. Construire et déployer les 4 WAR (UniShop et UniShopV2 ne sont pas touchés)
build_and_deploy.bat

:: 3. Ouvrir
::    Site web          : http://localhost:8586/unishop-v4/produits
::    État des services : http://localhost:8586/unishop-v4/etat
::    API               : http://localhost:8586/unishop-v4/api/health

:: 4. Tester
scripts\tests-api.bat          :: 24 appels curl (via la passerelle et en direct)
scripts\scenario-pannes.bat    :: arrêt d'un service, compensation
```

Postman : **Import** → `postman\UniShop-v4-microservices.postman_collection.json` → **Run collection**
(24 requêtes, 55 assertions). Variables : `gateway` = `http://localhost:8586/unishop-v4`, `host` = `http://localhost:8586`.

> **Nom du WAR de la passerelle** : `unishop-v4.war` et non `unishop.war`. Sous Windows, les noms de fichiers ne
> distinguent pas majuscules et minuscules : `unishop.war` remplacerait `UniShop.war` (application de l'évaluation 1).

## Configuration

Chaque service lit son fichier (`service.properties` ou `gateway.properties`) ; chaque clé peut être remplacée
par une variable d'environnement : `UNISHOP_DB_URL`, `UNISHOP_DB_USER`, `UNISHOP_DB_PASSWORD`,
`UNISHOP_CATALOGUE_URL`, `UNISHOP_COMMANDE_URL`, `UNISHOP_NOTIFICATION_URL`.
Pour de vrais e-mails, ajoutez `mail.properties` (`mail.username`, `mail.password`) dans
`notification-service/src/main/resources/` avant le build.

## Arborescence

```text
evaluation4/
├── commun/                 code technique partagé (JSON, socle REST, client HTTP, corrélation) — aucun code métier
├── catalogue-service/      tn.unishop.catalogue   (CatalogueServlet, CatalogueRepository)
├── commande-service/       tn.unishop.commande    (CommandeServlet, CommandeService, clients REST, repository)
├── notification-service/   tn.unishop.notification
├── api-gateway/            tn.unishop.gateway     (GatewayServlet, Services, pages web)
├── database/               catalogue_db.sql, commande_db.sql
├── lib/                    pilote MySQL + Jakarta Mail (copiés seulement dans les WAR qui en ont besoin)
├── scripts/                tests-api.bat/.sh, scenario-pannes.bat/.sh, requetes/*.json
├── postman/                collection Postman
└── build_and_deploy.bat / .sh
```
