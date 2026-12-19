# UniShop v2 : refactoring et API REST (Évaluation 2)

Ceci est la version refactorisée de l'application UniShop de l'évaluation 1 (Servlets + JSP + JDBC + MySQL, déployée sur Tomcat).
- **Le site web fonctionne toujours** : catalogue, recherche, détail, commande.
- Les fonctionnalités métier sont **exposées par une API REST JSON** (`/api/...`).
- Le code est réorganisé en couches : web / api → **services** → repositories / notification.

| Livrable | Où |
|---|---|
| Analyse de la structure initiale, limites, refactoring | [docs/ANALYSE.md](docs/ANALYSE.md) |
| API REST (endpoints, formats, codes) | [docs/API.md](docs/API.md) |
| Tests réalisés et résultats | [docs/TESTS.md](docs/TESTS.md) + `docs/resultats/` |
| Code refactorisé | `src/main/java/tn/unishop/` |
| Tests automatiques (35) | `src/test/java/tn/unishop/` |
| Collection Postman | `postman/UniShop-v2.postman_collection.json` |
| Code de départ (lecture seule, pour comparaison) | `version-initiale/` |

```text
evaluation2/
├── src/main/java/tn/unishop/
│   ├── api/          ApiServlet (/api/*), ApiRouter, Json, ApiRequest, ApiResponse
│   ├── web/          4 servlets (fines) + BaseServlet, UniShopListener, Html
│   ├── service/      CatalogueService, CommandeService
│   ├── repository/   ProduitRepository, CommandeRepository + jdbc/ (MySQL) + memoire/ (tests, démo)
│   ├── notification/ NotificationService, EmailNotificationService, JournalNotificationService
│   ├── model/        Produit, Client, Commande, LigneCommande, CommandeRequest, …
│   ├── exception/    Validation (400), RessourceIntrouvable (404), StockInsuffisant (409), DonneesIndisponibles (503)
│   └── config/       AppContext (assemble tout), Configuration, ConnectionProvider
├── src/main/webapp/  JSP (sans JSTL), style.css, web.xml
├── src/test/java/    tests unitaires, HTTP, MySQL
├── database/         unishop_db.sql (le MÊME schéma qu'à l'évaluation 1)
├── lib/              mysql-connector-j + 4 jars Jakarta Mail (inclus dans le WAR)
├── scripts/          tests-api.bat / .sh + requetes/*.json
├── postman/          collection Postman
├── config/           db.properties / mail.properties locaux (optionnels, voir LISEZMOI)
├── build_and_deploy.bat · lancer-tests.bat · pom.xml
└── version-initiale/ copie du code de départ
```

## Démarrage rapide (Windows)

Prérequis : les mêmes qu'à l'évaluation 1 : JDK 17 ou plus, Tomcat avec `CATALINA_HOME` défini, MySQL (XAMPP) démarré, base `unishop_db` créée.

```bat
:: 1. Tests automatiques (sans Tomcat ni MySQL)
lancer-tests.bat

:: 2. Construire et déployer UniShopV2.war (la v1 « UniShop » n'est pas touchée)
build_and_deploy.bat

:: 3. Ouvrir
::    Site : http://localhost:8586/UniShopV2/produits
::    API  : http://localhost:8586/UniShopV2/api/health

:: 4. Tester l'API
scripts\tests-api.bat
```

**Connexion MySQL** : `build_and_deploy.bat` reprend automatiquement le `db.properties` de votre
application v1 déjà déployée (`%CATALINA_HOME%\webapps\UniShop\WEB-INF\classes`). Sinon, il prend
`config\db.properties` s'il existe, et à défaut la configuration XAMPP par défaut (`root`, sans mot de passe).
Chaque valeur peut aussi être remplacée sans recompiler, avec les variables d'environnement `UNISHOP_DB_URL`, `UNISHOP_DB_USER` et `UNISHOP_DB_PASSWORD`.

**E-mails** : si un `mail.properties` existe (dans `config\` ou dans la v1 déployée), les confirmations
partent par Gmail comme à l'évaluation 1. Sinon, elles sont écrites dans `logs\catalina.*.log`
(ligne `[NOTIFICATION]`). Dans les deux cas, la commande est enregistrée.

**Mode démo sans MySQL** : `set UNISHOP_STOCKAGE=memoire` avant de démarrer Tomcat, ou
`unishop.stockage=memoire` dans `db.properties`.

**Maven** (alternative au script) : `mvn clean package` produit `target\UniShopV2.war`.

## Endpoints

| Méthode | URL | Rôle |
|---|---|---|
| GET | `/api/health` | état de l'API |
| GET | `/api/produits[?q=…]` | catalogue / recherche |
| GET | `/api/produits/{id}` | détail d'un produit |
| GET | `/api/categories` | catégories |
| POST | `/api/commandes` | passer une commande (1 ou plusieurs produits) → 201 |
| GET | `/api/commandes[?email=…]` | lister les commandes |
| GET | `/api/commandes/{id}` | détail d'une commande |

Le détail des formats JSON et des codes d'erreur est dans [docs/API.md](docs/API.md).
