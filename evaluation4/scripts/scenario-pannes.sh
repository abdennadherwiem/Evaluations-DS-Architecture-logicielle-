#!/usr/bin/env bash
# UniShop v4 - tests de résilience : on arrête un microservice et on observe le comportement des autres.
#   P1. notification-service arrêté  → la commande est quand même enregistrée
#   P2. catalogue-service arrêté      → 503 sur le catalogue, mais la consultation des commandes fonctionne
#   P3. panne de commande_db pendant une commande → compensation : la réservation de stock est annulée
H="${1:-http://localhost:8586}"; GW="$H/unishop-v4"
WEBAPPS="${CATALINA_BASE:-$CATALINA_HOME}/webapps"; ARRET=/tmp/unishop-arretes; mkdir -p "$ARRET"
cd "$(dirname "$0")/requetes"
montrer() { echo "\$ $*"; "$@" | tr -d '\r' | grep -iv '^\(date\|access-control\|content-length\|keep-alive\|connection\|content-type\)'; echo; echo; }
arreter()  { echo ">>> ARRÊT de $1 (retrait de $1.war de webapps)"; mv "$WEBAPPS/$1.war" "$ARRET/"; sleep 12; echo; }
demarrer() { echo ">>> REDÉMARRAGE de $1"; mv "$ARRET/$1.war" "$WEBAPPS/"; sleep 14; echo; }
sql() { echo "mysql> $1"; mysql -uroot -t --default-character-set=utf8mb4 -e "$1"; echo; }

echo "================ P1. notification-service arrêté ================"
arreter notification-service
montrer curl -s "$GW/api/health"
montrer curl -s -i -X POST "$GW/api/commandes" -H "Content-Type: application/json" --data-binary @commande-panne.json
montrer curl -s -i "$GW/api/notifications"
demarrer notification-service

echo "================ P2. catalogue-service arrêté ================"
arreter catalogue-service
montrer curl -s -i "$GW/api/produits"
montrer curl -s -i -X POST "$GW/api/commandes" -H "Content-Type: application/json" --data-binary @commande-simple.json
montrer curl -s -i "$GW/api/commandes/1"
montrer curl -s "$H/commande-service/api/health"
demarrer catalogue-service

echo "================ P3. panne de commande_db pendant une commande : compensation ================"
sql "SELECT id, nom, stock FROM catalogue_db.Produit WHERE id = 4;"
sql "RENAME TABLE commande_db.LigneCommande TO commande_db.LigneCommande_panne;   -- simulation d'une panne"
montrer curl -s -i -X POST "$GW/api/commandes" -H "Content-Type: application/json" --data-binary @commande-panne.json
sql "RENAME TABLE commande_db.LigneCommande_panne TO commande_db.LigneCommande;   -- fin de la panne"
sql "SELECT id, nom, stock FROM catalogue_db.Produit WHERE id = 4;"
sql "SELECT id, statut, commande_id, montant_total FROM catalogue_db.Reservation ORDER BY id;"
