# Tests réalisés

Tous les tests ont été **exécutés**. Leurs sorties complètes sont dans `docs/resultats/`.
Les tests de bout en bout ont été faits sur un vrai **Tomcat** (port 8586) avec le WAR
`UniShopV2.war`, et une vraie base **MySQL/MariaDB** créée par `database/unishop_db.sql`.

| Niveau | Outil | Résultat | Fichier |
|---|---|---|---|
| Tests unitaires (services, routeur API, JSON) | `lancer-tests.bat` | **29 / 29** | `01-tests-automatiques.txt` |
| Tests HTTP de l'API (vrai client / serveur HTTP) | `lancer-tests.bat` | **3 / 3** (scénarios) | idem |
| Tests sur la vraie base MySQL | `lancer-tests.bat --mysql` | **3 / 3** | idem |
| Endpoints sur Tomcat, avec curl | `scripts\tests-api.bat` | **19 / 19** codes attendus | `02-tests-api-curl-tomcat.txt` |
| Vérification en base après les appels | requêtes SQL | 5 commandes, stocks cohérents | `03-verification-base-mysql.txt` |
| Collection Postman (Newman) | Postman Runner | **19 requêtes, 38 assertions, 0 échec** | `04-postman-newman.txt` |
| Pages web JSP sur Tomcat | navigateur / curl | 7 pages + 2 soumissions de formulaire | `05-pages-web-jsp.txt` |

Total des tests automatiques : **35 réussis, 0 échoué**.

---

## 1. Tests unitaires

| Classe | Vérifie |
|---|---|
| `CatalogueServiceTest` (6) | liste triée, recherche par nom ou catégorie (casse ignorée), terme vide ou trop long, produit inexistant (404) ou id invalide (400), catégories |
| `CommandeServiceTest` (9) | total = prix × quantité, multi-produits, stock décrémenté, **notification appelée avec la commande**, panne d'e-mail sans annulation de la commande, stock insuffisant **sans aucune modification**, produit inexistant, validation (3 erreurs en une fois), doublons, quantité > 100, consultation |
| `JsonTest` (5) | parsing, accents, sérialisation, `BigDecimal` sans perte, JSON mal formé |
| `ApiRouterTest` (9) | chaque route et chaque code HTTP : 200, 201 + `Location`, 400, 404, 405 + `Allow`, 409 |

Les tests utilisent `MemoireProduitRepository` et `MemoireCommandeRepository`, ainsi qu'une
`NotificationEspion` injectée **à la place** de MySQL et de SMTP. C'est le bénéfice direct des
interfaces introduites par le refactoring : ces tests étaient impossibles avec la version initiale.

## 2. Échanges entre les composants

| Échange vérifié | Test |
|---|---|
| API → service → repository : le POST crée la commande | `ApiHttpIntegrationTest.echangesComposants` |
| service → repository produits : le stock est décrémenté, et relu par `GET /produits/3` | idem |
| service → notification : la notification reçoit la commande enregistrée | `CommandeServiceTest.notificationAppelee` |
| notification en panne → commande conservée | `CommandeServiceTest.panneNotification` |
| repository → MySQL : insertion dans Client, Commande et LigneCommande, puis mise à jour du stock | `JdbcRepositoryIntegrationTest.enregistrement` |
| transaction MySQL : stock insuffisant → **rollback**, aucune ligne modifiée | `JdbcRepositoryIntegrationTest.rollback` |
| sur Tomcat : chaque commande produit une ligne `[NOTIFICATION]` dans `catalina.*.log` | `03-verification-base-mysql.txt` |

## 3. Endpoints sur Tomcat (curl)

| # | Requête | Attendu | Obtenu |
|---|---|---|---|
| 1 | `GET /api/health` | 200, stockage MYSQL | ✔ 200 |
| 2 | `GET /api/produits` | 200, 4 produits | ✔ 200 |
| 3 | `GET /api/produits?q=accessoires` | 200, 2 produits | ✔ 200 |
| 4 | `GET /api/produits/2` | 200 | ✔ 200 |
| 5 | `GET /api/categories` | 200 | ✔ 200 |
| 6 | `POST /api/commandes` (1 produit) | 201, total 149.70 | ✔ 201 |
| 7 | `POST /api/commandes` (2 produits) | 201, total 2037.00 | ✔ 201 |
| 8 | `GET /api/produits/2` | stock 40 → 37 | ✔ 200, stock 37 |
| 9 | `GET /api/commandes` | 200, 2 commandes | ✔ 200 |
| 10 | `GET /api/commandes/1` | 200, client + lignes | ✔ 200 |
| 11 | `GET /api/commandes?email=karim@exemple.tn` | 200, 1 commande | ✔ 200 |
| 12 | `GET /api/produits/999` | 404 | ✔ 404 |
| 13 | `GET /api/produits/abc` | 400 | ✔ 400 |
| 14 | `POST` données invalides | 400 + détails | ✔ 400 |
| 15 | `POST` quantité 99 > stock | 409 | ✔ 409 |
| 16 | `POST` produit 999 | 404 | ✔ 404 |
| 17 | `POST` JSON mal formé | 400 | ✔ 400 |
| 18 | `DELETE /api/produits/1` | 405 + `Allow: GET` | ✔ 405 |
| 19 | `GET /api/clients` | 404 | ✔ 404 |

## 4. Rejouer les tests sur votre machine

```bat
lancer-tests.bat                 :: 32 tests, sans MySQL ni Tomcat
lancer-tests.bat --mysql         :: + 3 tests sur unishop_db (XAMPP démarré)
build_and_deploy.bat             :: construit et déploie UniShopV2.war
scripts\tests-api.bat            :: les 19 appels curl
```

Pour Postman : **Import** → `postman\UniShop-v2.postman_collection.json` → **Run collection**.
La variable `baseUrl` de la collection vaut `http://localhost:8586/UniShopV2` ; modifiez-la si votre port est différent.

### Captures conseillées pour le rapport
1. `build_and_deploy.bat` terminé avec `[OK]`, et le log Tomcat `UniShop v2 démarrée — stockage MYSQL`.
2. Le catalogue `http://localhost:8586/UniShopV2/produits` dans le navigateur (l'interface web fonctionne toujours).
3. `GET /api/produits` dans Postman.
4. `POST /api/commandes` (plusieurs produits) : réponse 201, onglet **Test Results** au vert, et en-tête `Location`.
5. phpMyAdmin : tables `Commande` et `LigneCommande`, et stock de `Produit` diminué.
6. Les cas d'erreur 400, 404 et 409, avec leur JSON.
7. Le **Runner** Postman : 19 requêtes, 38 assertions, 0 échec.
8. `lancer-tests.bat --mysql` : `35 réussi(s), 0 échoué(s)`.
