# Évaluation 2 : analyse, limites et refactoring de UniShop

Ce document couvre les trois premiers points demandés : **analyser** la structure initiale,
**identifier ses limites**, puis **refactorer**. L'API REST est décrite dans [API.md](API.md),
et les tests dans [TESTS.md](TESTS.md).

Le point de départ est l'application UniShop de l'évaluation 1 (Servlets + JSP + JDBC + MySQL),
déployée sur Tomcat. Une copie en lecture seule se trouve dans `version-initiale/`.

---

## 1. Analyse de la structure initiale

```text
tn.unishop
├── model/   Produit                      seule classe métier
├── dao/     ProduitDAO, CommandeDAO       SQL JDBC
├── util/    DBUtil (static), EmailService (static, 149 lignes)
└── web/     CatalogueServlet, RechercheServlet, DetailProduitServlet,
             CommandeServlet (92 lignes)
WEB-INF/views/*.jsp (JSTL)  +  webapp-jsp/ et webapp-jstl/ (2 versions de confirmation.jsp)
```

L'architecture compte **2 couches**, et la présentation appelle directement l'accès aux données :

```text
 Navigateur ──HTML──► Servlet ──new──► DAO ──► DBUtil (static) ──► MySQL
                         │
                         └──static──► EmailService ──► SMTP Gmail
```

Voici le flux d'une commande dans la version initiale (`CommandeServlet.doPost`) :
1. Lecture des paramètres HTTP, et validation du nom et de l'e-mail (regex) **dans la servlet**.
2. `new CommandeDAO().enregistrer(...)` : vérification de la quantité **dans le DAO**, puis transaction SQL
   (verrouillage du produit, contrôle du stock, insertion du client, de la commande et de la ligne, mise à jour du stock).
3. `EmailService.envoyerConfirmation(...)` : appel **statique**.
4. Choix de la JSP à afficher, et gestion de 3 types d'erreurs différents.

Le code fonctionne : la transaction est correcte et les requêtes sont paramétrées. Mais son
organisation limite l'évolution vers une architecture orientée services.

## 2. Limites de l'organisation existante

| # | Limite | Où (version initiale) | Conséquence |
|---|---|---|---|
| L1 | **Aucune interface programmable** : les fonctionnalités ne sont accessibles qu'en HTML | `web/*Servlet` + JSP | Ni application mobile, ni front JavaScript, ni autre service ne peut consulter le catalogue ou passer une commande |
| L2 | **Pas de couche service** : la servlet parle directement au DAO | toutes les servlets | Les règles métier n'ont pas de place naturelle |
| L3 | **Règles métier éparpillées** : nom et e-mail contrôlés dans la servlet, quantité dans le DAO, stock dans le SQL | `CommandeServlet`, `CommandeDAO` | Un second canal (une API) devrait recopier ces règles |
| L4 | **Servlet « fourre-tout »** : `CommandeServlet.doPost` lit le HTTP, valide, orchestre, envoie le mail, gère 3 types d'erreurs et choisit la vue | `CommandeServlet` (92 lignes) | Difficile à lire, à tester et à modifier |
| L5 | **Couplage fort** : `new ProduitDAO()` dans chaque servlet, `DBUtil` et `EmailService` en `static` | servlets, `util/` | Impossible de remplacer MySQL ou SMTP, ou d'isoler un composant pour le tester |
| L6 | **Modèle incomplet** : seule `Produit` existe. Une commande n'est qu'un `int` renvoyé par le DAO | `model/` | Impossible de relire une commande : la fonctionnalité de consultation n'existe pas |
| L7 | **Exceptions techniques utilisées pour le métier** : « Stock insuffisant » est une `SQLException`, et le message SQL est affiché à l'utilisateur | `CommandeDAO` | On ne distingue pas une erreur de l'utilisateur d'une panne de base, et la base en panne donne une erreur 500 brute |
| L8 | **Un seul produit par commande**, alors que le schéma prévoit plusieurs lignes (`LigneCommande`) | `CommandeDAO` | Le modèle de données est sous-exploité |
| L9 | **Configuration dispersée** : `db.properties` lu par `DBUtil` ; identifiants SMTP cherchés dans 4 sources par `EmailService` (environnement, propriétés système, `mail.properties`, `.env`) | `util/` | Il y a deux mécanismes, avec des règles différentes |
| L10 | **Duplication** : le même `try/catch` dans chaque servlet, l'en-tête HTML recopié dans chaque JSP, 2 versions de `confirmation.jsp` (JSTL et scriptlets) | web | Une correction doit être faite à plusieurs endroits |
| L11 | **Déploiement fragile** (constaté à l'évaluation 1) : JSP dépendantes de JSTL, jars à copier à la main dans `WEB-INF/lib`, fichier `sources.txt` en chemins absolus, dossier `recomplied/` | build | Il y a eu des erreurs `NoClassDefFoundError` et des correctifs manuels |
| L12 | **Aucun test automatisé** | – | Chaque modification se vérifie à la main dans le navigateur |

## 3. Refactoring réalisé

### 3.1 Architecture obtenue (en couches, orientée services)

```text
      Navigateur (HTML)                     Client REST (Postman, curl, mobile, JS…)
             │                                          │ JSON
┌────────────▼───────────────┐          ┌───────────────▼──────────────────┐
│ PRÉSENTATION WEB           │          │ API REST           tn.unishop.api │
│ tn.unishop.web             │          │ ApiServlet (/api/*) → ApiRouter   │
│ 4 servlets fines + JSP     │          │ Json, ApiRequest, ApiResponse     │
└────────────┬───────────────┘          └───────────────┬──────────────────┘
             │      mêmes objets : CommandeRequest, Produit, Commande
┌────────────▼──────────────────────────────────────────▼──────────────────┐
│ SERVICES MÉTIER                                       tn.unishop.service │
│ CatalogueService                 CommandeService (validation, règles)    │
└────────────┬───────────────────────────────┬─────────────────────────────┘
             │ «interface»                    │ «interface»
┌────────────▼───────────────────────┐ ┌──────▼──────────────────────────┐
│ ACCÈS AUX DONNÉES  tn.unishop.repo │ │ NOTIFICATION  tn.unishop.notif. │
│ ProduitRepository CommandeRepository│ │ NotificationService             │
│  ├ Jdbc…   (MySQL, transaction)    │ │  ├ EmailNotificationService     │
│  └ Memoire… (tests / mode démo)    │ │  └ JournalNotificationService   │
└────────────┬───────────────────────┘ └─────────────────────────────────┘
             ▼
        MySQL unishop_db  (schéma INCHANGÉ : database/unishop_db.sql)

   AppContext (composition root) crée et relie tout, une seule fois, au démarrage
   (UniShopListener). Les servlets reçoivent les services : elles ne font plus de « new ».
```

**Point clé de l'architecture orientée services :** les fonctionnalités métier ne vivent plus
dans les servlets. Elles sont exposées par deux services (`CatalogueService`, `CommandeService`),
utilisés **à l'identique** par deux canaux : les pages JSP (pour un humain) et l'API REST (pour
une machine). Ajouter un troisième canal ne demande aucune modification des services, et
remplacer MySQL ou SMTP ne demande aucune modification des services non plus.

### 3.2 Correspondance limite → refactoring

| Limite | Technique de refactoring | Résultat (nouvelle version) |
|---|---|---|
| L1 | Nouvelle couche de présentation REST | `api/` : 7 routes JSON, codes HTTP 200 / 201 / 400 / 404 / 405 / 409 / 503 |
| L2, L3 | **Extract Class → couche Service** | `CatalogueService` ; `CommandeService.valider()` regroupe toutes les règles (nom, e-mail, quantité 1 à 100, lignes non vides, pas de doublon) |
| L4 | **Extract Method / Move Method** | `CommandeServlet` passe de 92 à 52 lignes, et ne fait plus que : lire le formulaire → service → vue |
| L5 | **Extract Interface + injection de dépendances** | `ProduitRepository`, `CommandeRepository`, `NotificationService` ; `AppContext` relie les composants ; `BaseServlet.app()` donne accès aux services |
| L5 | Remplacement des classes `static` par des objets | `DBUtil` devient `ConnectionProvider` / `DriverManagerConnectionProvider` ; `EmailService` devient `EmailNotificationService` |
| L6 | **Introduce Parameter Object / nouvelles entités** | `Client`, `Commande`, `LigneCommande`, `LigneDemandee`, `CommandeRequest`, `ResultatCommande` ; lecture des commandes (`trouverToutes`, `trouverParId`, `trouverParEmail`) |
| L7 | **Exceptions métier dédiées** | `ValidationException` (400), `RessourceIntrouvableException` (404), `StockInsuffisantException` (409), `DonneesIndisponiblesException` (503) |
| L8 | Généralisation de la transaction | Commande **multi-produits**, toujours en tout-ou-rien (`SELECT … FOR UPDATE`, rollback) |
| L9 | Centralisation de la configuration | `Configuration` : variable d'environnement → propriété système → fichier, pour toutes les clés |
| L10 | **Pull Up Method** | `BaseServlet` (traduction erreur → code HTTP, accès aux services), `web.xml` (une seule page `erreur.jsp`), `Html.esc()` |
| L11 | Suppression de la dépendance JSTL, build en un script | JSP en scriptlets avec `Html.esc()` ; `build_and_deploy.bat` construit **un WAR complet** (jars inclus) |
| L12 | Tests automatisés | 35 tests (unitaires, HTTP, MySQL) + 19 appels curl + collection Postman (38 assertions) |

### 3.3 Ce qui a été conservé volontairement

- **Le schéma de base de données** (`unishop_db.sql`), qui n'a pas été modifié : la v1 et la v2 peuvent tourner sur la même base.
- **Les URL web** (`/produits`, `/recherche`, `/produit`, `/commande`) et l'apparence (`style.css`).
- **La transaction** de commande (verrou `FOR UPDATE`, contrôle du stock, rollback), étendue à plusieurs lignes.
- **La règle « un échec d'e-mail n'annule pas la commande »**, maintenant testée automatiquement.
- **Le comportement d'envoi Gmail** (STARTTLS 587, class loader, mot de passe sans espaces) du correctif de l'évaluation 1.

### 3.4 Principes SOLID

- **S (Single Responsibility)** : une servlet traduit le HTTP, un service applique les règles, un repository écrit le SQL, un notifier envoie les messages.
- **O (Open/Closed)** : un nouveau canal (SMS, file de messages) ou un nouveau stockage s'ajoute par une nouvelle classe, sans modifier `CommandeService`.
- **L (Liskov Substitution)** : `MemoireCommandeRepository` remplace `JdbcCommandeRepository` sans que le service ne voie de différence (c'est ainsi que fonctionnent les tests).
- **I (Interface Segregation)** : les interfaces sont petites et ciblées (`ProduitRepository`, `NotificationService`).
- **D (Dependency Inversion)** : les services dépendent d'interfaces reçues dans leur constructeur.

### 3.5 Avant / après

| | Version initiale | Version refactorisée |
|---|---|---|
| Couches | 2 (web → DAO) | 4 (web/api → service → repository/notification) |
| Accès aux fonctionnalités | HTML uniquement | HTML **et** API REST JSON |
| Classes métier | 1 (`Produit`) | 4 entités + 3 objets d'échange |
| Commande | 1 produit, consultation impossible | N produits, consultation par id ou par e-mail |
| Erreur « stock insuffisant » | `SQLException` → message SQL | `StockInsuffisantException` → formulaire réaffiché / HTTP 409 |
| Base de données arrêtée | erreur 500 Tomcat | page d'erreur 503 / JSON 503 |
| Dépendances à déployer | JSTL (2 jars), MySQL, mail (4 jars) à la main | tout dans le WAR, plus de JSTL |
| Tests automatiques | 0 | 35 |

## 4. Limites restantes et pistes

- **L'e-mail reste synchrone** pendant la requête (jusqu'à 10 s si SMTP est lent). Une évolution naturelle serait une file de messages, ou un `ExecutorService` : c'est l'architecture événementielle, étape suivante du cours.
- **Pas d'authentification** sur l'API : n'importe qui peut lister les commandes. En production, il faudrait un jeton (JWT) ou une session, et HTTPS.
- **Pas de pool de connexions** : `DriverManager` ouvre une connexion par requête. Une `DataSource` JNDI Tomcat se brancherait derrière `ConnectionProvider` sans autre changement.
- **API REST sur Servlet + JSON maison**, pour n'ajouter **aucune dépendance** (leçon de l'évaluation 1). Jakarta REST (JAX-RS/Jersey) ou Spring Boot reprendraient exactement les mêmes services et repositories.
- **Pas de pagination** sur `GET /api/produits` et `GET /api/commandes`.
