# API REST UniShop v2 : référence

URL de base : `http://localhost:8586/UniShopV2/api` (remplacez le port par celui de votre Tomcat).
Tous les échanges se font en JSON UTF-8. Les montants sont en TND, avec 2 décimales.

| Méthode | URL | Rôle | Succès | Erreurs |
|---|---|---|---|---|
| GET | `/api/health` | État de l'API, stockage, canal de notification | 200 | – |
| GET | `/api/produits` | Catalogue complet | 200 | 503 |
| GET | `/api/produits?q=terme` | Recherche par nom ou catégorie | 200 | 400, 503 |
| GET | `/api/produits/{id}` | Détail d'un produit | 200 | 400, 404 |
| GET | `/api/categories` | Liste des catégories | 200 | 503 |
| POST | `/api/commandes` | **Passer une commande** | **201** + `Location` | 400, 404, 409, 503 |
| GET | `/api/commandes` | Toutes les commandes | 200 | 503 |
| GET | `/api/commandes?email=…` | Commandes d'un client | 200 | 400 |
| GET | `/api/commandes/{id}` | Détail d'une commande (client + lignes) | 200 | 400, 404 |

Une méthode non prévue renvoie **405**, avec l'en-tête `Allow`. Une route inconnue renvoie **404**.

---

## Produit

```json
{ "id": 2, "nom": "Souris sans fil", "description": "Souris sans fil avec récepteur USB.",
  "prix": 49.90, "categorie": "Accessoires", "stock": 40, "disponible": true }
```

## POST /api/commandes

Deux formats sont acceptés.

**Un produit** (le même que le formulaire web) :
```json
{ "nom": "Amina Ben Ali", "email": "amina@exemple.tn", "produitId": 2, "quantite": 3 }
```

**Plusieurs produits** (nouveau) :
```json
{ "nom": "Karim Trabelsi", "email": "karim@exemple.tn",
  "lignes": [ { "produitId": 1, "quantite": 1 }, { "produitId": 3, "quantite": 2 } ] }
```

| Règle | Erreur |
|---|---|
| `nom` obligatoire, 120 caractères maximum | 400 |
| `email` valide, 180 caractères maximum | 400 |
| au moins une ligne, sans produit en double | 400 |
| `quantite` entière, entre 1 et 100 par produit | 400 |
| produit existant | 404 |
| stock suffisant pour **toutes** les lignes, sinon rien n'est enregistré | 409 |

Réponse `201 Created`, avec l'en-tête `Location: /UniShopV2/api/commandes/1` :
```json
{
  "commande": {
    "id": 1,
    "client": { "id": 1, "nom": "Amina Ben Ali", "email": "amina@exemple.tn" },
    "dateCommande": "2026-12-15T01:24:53",
    "statut": "EN_ATTENTE",
    "montantTotal": 149.70,
    "lignes": [ { "produitId": 2, "produitNom": "Souris sans fil", "quantite": 3,
                  "prixUnitaire": 49.90, "sousTotal": 149.70 } ]
  },
  "notification": { "envoyee": true, "message": "Confirmation envoyée (JOURNAL)" }
}
```
`notification.envoyee` vaut `false` si l'e-mail échoue. **La commande reste malgré tout enregistrée.**

## Format des erreurs

```json
{ "status": 400, "erreur": "Requête invalide",
  "details": ["Le nom est obligatoire", "L'adresse e-mail est invalide"] }
```

| Code | Signification |
|---|---|
| 400 | Données invalides, JSON mal formé, identifiant non numérique |
| 404 | Produit ou commande inexistant, route inconnue |
| 405 | Méthode HTTP non autorisée (en-tête `Allow`) |
| 409 | Stock insuffisant (conflit avec l'état actuel du stock) |
| 503 | Base MySQL indisponible |
| 500 | Erreur imprévue (détail dans les logs Tomcat) |

## Implémentation

`ApiServlet` (`@WebServlet("/api/*")`) convertit la requête Servlet en `ApiRequest`, puis
`ApiRouter` choisit la route et appelle `CatalogueService` ou `CommandeService`.
Le routeur ne dépend pas de l'API Servlet. Il est donc testé directement (`ApiRouterTest`),
et servi aussi par le serveur HTTP du JDK dans les tests (`ApiHttpIntegrationTest`).
