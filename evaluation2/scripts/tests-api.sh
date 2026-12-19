#!/usr/bin/env bash
# Teste tous les endpoints de l'API UniShop (WAR déployé sur Tomcat).
# Usage : ./scripts/tests-api.sh [http://localhost:8586/UniShopV2]
BASE="${1:-http://localhost:8586/UniShopV2}"
cd "$(dirname "$0")/requetes"
appel() {  # titre methode chemin [fichier-json]
  echo "------------------------------------------------------------"
  echo "### $1"
  echo "> $2 $3 ${4:+ (corps : $4)}"
  [ -n "$4" ] && echo "> $(cat "$4")"
  if [ -n "$4" ]; then curl -s -i -X "$2" "$BASE$3" -H "Content-Type: application/json" --data-binary @"$4"
  else curl -s -i -X "$2" "$BASE$3"; fi | grep -iv '^\(date\|access-control\|content-length\|keep-alive\|connection\)' | tr -d '\r'
  echo; echo
}
appel "1. Santé de l'API"                   GET  /api/health
appel "2. Catalogue complet"                 GET  /api/produits
appel "3. Recherche (nom ou catégorie)"      GET  "/api/produits?q=accessoires"
appel "4. Détail d'un produit"               GET  /api/produits/2
appel "5. Catégories"                        GET  /api/categories
appel "6. Commande d'un produit"             POST /api/commandes commande-simple.json
appel "7. Commande de plusieurs produits"    POST /api/commandes commande-multi.json
appel "8. Stock après commande (2 : -3)"     GET  /api/produits/2
appel "9. Liste des commandes"               GET  /api/commandes
appel "10. Détail d'une commande"            GET  /api/commandes/1
appel "11. Commandes d'un client"            GET  "/api/commandes?email=karim@exemple.tn"
appel "12. ERREUR produit inexistant"        GET  /api/produits/999
appel "13. ERREUR identifiant invalide"      GET  /api/produits/abc
appel "14. ERREUR données invalides"         POST /api/commandes commande-invalide.json
appel "15. ERREUR stock insuffisant"         POST /api/commandes commande-stock-insuffisant.json
appel "16. ERREUR produit commandé inconnu"  POST /api/commandes commande-produit-inexistant.json
appel "17. ERREUR JSON mal formé"            POST /api/commandes json-mal-forme.json
appel "18. ERREUR méthode non autorisée"     DELETE /api/produits/1
appel "19. ERREUR route inconnue"            GET  /api/clients
