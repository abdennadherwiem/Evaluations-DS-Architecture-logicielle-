#!/usr/bin/env bash
# UniShop v4 - teste les microservices (via l'api-gateway et en direct).
# Usage : ./scripts/tests-api.sh [http://localhost:8586]
H="${1:-http://localhost:8586}"
GW="$H/unishop-v4"
cd "$(dirname "$0")/requetes"
appel() {  # titre methode url [fichier-json]
  echo "------------------------------------------------------------"
  echo "### $1"
  echo "> $2 ${3#$H}${4:+  (corps : $4)}"
  [ -n "$4" ] && echo "> $(cat "$4")"
  if [ -n "$4" ]; then curl -s -i -X "$2" "$3" -H "Content-Type: application/json" --data-binary @"$4"
  else curl -s -i -X "$2" "$3"; fi | grep -iv '^\(date\|access-control\|content-length\|keep-alive\|connection\|content-type\)' | tr -d '\r'
  echo; echo
}
echo "=== A. Santé des services ==="
appel "1. Passerelle : état agrégé des 3 services"   GET "$GW/api/health"
appel "2. catalogue-service (direct)"                 GET "$H/catalogue-service/api/health"
appel "3. commande-service (direct) + dépendances"   GET "$H/commande-service/api/health"
appel "4. notification-service (direct)"              GET "$H/notification-service/api/health"
echo "=== B. Catalogue (via la passerelle) ==="
appel "5. Catalogue complet"                          GET "$GW/api/produits"
appel "6. Recherche"                                  GET "$GW/api/produits?q=accessoires"
appel "7. Détail d'un produit"                        GET "$GW/api/produits/2"
appel "8. Catégories"                                 GET "$GW/api/categories"
echo "=== C. Commande : échanges commande → catalogue → notification ==="
appel "9. Commande d'un produit"                      POST "$GW/api/commandes" commande-simple.json
appel "10. Commande de plusieurs produits"            POST "$GW/api/commandes" commande-multi.json
appel "11. Stock mis à jour par catalogue-service (40 → 37)" GET "$GW/api/produits/2"
appel "12. Réservation confirmée (interface interne, en direct)" GET "$H/catalogue-service/api/reservations/1"
appel "13. Notifications reçues par notification-service" GET "$GW/api/notifications"
appel "14. Liste des commandes"                       GET "$GW/api/commandes"
appel "15. Détail d'une commande"                     GET "$GW/api/commandes/1"
appel "16. Commandes d'un client"                     GET "$GW/api/commandes?email=karim@exemple.tn"
echo "=== D. Cas d'erreur (propagés d'un service à l'autre) ==="
appel "17. ERREUR produit inexistant"                 GET "$GW/api/produits/999"
appel "18. ERREUR données invalides"                  POST "$GW/api/commandes" commande-invalide.json
appel "19. ERREUR stock insuffisant (409 du catalogue)" POST "$GW/api/commandes" commande-stock-insuffisant.json
appel "20. ERREUR produit commandé inconnu"           POST "$GW/api/commandes" commande-produit-inexistant.json
appel "21. ERREUR JSON mal formé"                     POST "$GW/api/commandes" json-mal-forme.json
appel "22. ERREUR méthode non autorisée"              DELETE "$GW/api/produits/1"
appel "23. ERREUR interface interne non publiée"      GET "$GW/api/reservations/1"
appel "24. ERREUR route inconnue"                     GET "$GW/api/clients"
