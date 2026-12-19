@echo off
REM UniShop v4 - teste les microservices (via l api-gateway et en direct). Necessite curl (inclus dans Windows 10/11).
REM Usage : scripts\tests-api.bat [http://localhost:8586]
setlocal
chcp 65001 >nul
set "H=%~1"
if "%H%"=="" set "H=http://localhost:8586"
set "GW=%H%/unishop-v4"
cd /d "%~dp0requetes"

echo.
echo === A. Sante des services ===
echo ------------------------------------------------------------
echo ### 1. Passerelle : état agrégé des 3 services
echo ^> GET /unishop-v4/api/health
curl -s -i -X GET "%GW%/api/health"
echo.
echo.
echo ------------------------------------------------------------
echo ### 2. catalogue-service ^(direct^)
echo ^> GET /catalogue-service/api/health
curl -s -i -X GET "%H%/catalogue-service/api/health"
echo.
echo.
echo ------------------------------------------------------------
echo ### 3. commande-service ^(direct^) + dépendances
echo ^> GET /commande-service/api/health
curl -s -i -X GET "%H%/commande-service/api/health"
echo.
echo.
echo ------------------------------------------------------------
echo ### 4. notification-service ^(direct^)
echo ^> GET /notification-service/api/health
curl -s -i -X GET "%H%/notification-service/api/health"
echo.
echo.
echo.
echo === B. Catalogue (via la passerelle) ===
echo ------------------------------------------------------------
echo ### 5. Catalogue complet
echo ^> GET /unishop-v4/api/produits
curl -s -i -X GET "%GW%/api/produits"
echo.
echo.
echo ------------------------------------------------------------
echo ### 6. Recherche
echo ^> GET /unishop-v4/api/produits?q=accessoires
curl -s -i -X GET "%GW%/api/produits?q=accessoires"
echo.
echo.
echo ------------------------------------------------------------
echo ### 7. Détail d'un produit
echo ^> GET /unishop-v4/api/produits/2
curl -s -i -X GET "%GW%/api/produits/2"
echo.
echo.
echo ------------------------------------------------------------
echo ### 8. Catégories
echo ^> GET /unishop-v4/api/categories
curl -s -i -X GET "%GW%/api/categories"
echo.
echo.
echo.
echo === C. Commande : echanges commande -^> catalogue -^> notification ===
echo ------------------------------------------------------------
echo ### 9. Commande d'un produit
echo ^> POST /unishop-v4/api/commandes  (corps : commande-simple.json)
curl -s -i -X POST "%GW%/api/commandes" -H "Content-Type: application/json" --data-binary @commande-simple.json
echo.
echo.
echo ------------------------------------------------------------
echo ### 10. Commande de plusieurs produits
echo ^> POST /unishop-v4/api/commandes  (corps : commande-multi.json)
curl -s -i -X POST "%GW%/api/commandes" -H "Content-Type: application/json" --data-binary @commande-multi.json
echo.
echo.
echo ------------------------------------------------------------
echo ### 11. Stock mis à jour par catalogue-service ^(40 → 37^)
echo ^> GET /unishop-v4/api/produits/2
curl -s -i -X GET "%GW%/api/produits/2"
echo.
echo.
echo ------------------------------------------------------------
echo ### 12. Réservation confirmée ^(interface interne, en direct^)
echo ^> GET /catalogue-service/api/reservations/1
curl -s -i -X GET "%H%/catalogue-service/api/reservations/1"
echo.
echo.
echo ------------------------------------------------------------
echo ### 13. Notifications reçues par notification-service
echo ^> GET /unishop-v4/api/notifications
curl -s -i -X GET "%GW%/api/notifications"
echo.
echo.
echo ------------------------------------------------------------
echo ### 14. Liste des commandes
echo ^> GET /unishop-v4/api/commandes
curl -s -i -X GET "%GW%/api/commandes"
echo.
echo.
echo ------------------------------------------------------------
echo ### 15. Détail d'une commande
echo ^> GET /unishop-v4/api/commandes/1
curl -s -i -X GET "%GW%/api/commandes/1"
echo.
echo.
echo ------------------------------------------------------------
echo ### 16. Commandes d'un client
echo ^> GET /unishop-v4/api/commandes?email=karim@exemple.tn
curl -s -i -X GET "%GW%/api/commandes?email=karim@exemple.tn"
echo.
echo.
echo.
echo === D. Cas d'erreur (propages d'un service à l'autre) ===
echo ------------------------------------------------------------
echo ### 17. ERREUR produit inexistant
echo ^> GET /unishop-v4/api/produits/999
curl -s -i -X GET "%GW%/api/produits/999"
echo.
echo.
echo ------------------------------------------------------------
echo ### 18. ERREUR données invalides
echo ^> POST /unishop-v4/api/commandes  (corps : commande-invalide.json)
curl -s -i -X POST "%GW%/api/commandes" -H "Content-Type: application/json" --data-binary @commande-invalide.json
echo.
echo.
echo ------------------------------------------------------------
echo ### 19. ERREUR stock insuffisant ^(409 du catalogue^)
echo ^> POST /unishop-v4/api/commandes  (corps : commande-stock-insuffisant.json)
curl -s -i -X POST "%GW%/api/commandes" -H "Content-Type: application/json" --data-binary @commande-stock-insuffisant.json
echo.
echo.
echo ------------------------------------------------------------
echo ### 20. ERREUR produit commandé inconnu
echo ^> POST /unishop-v4/api/commandes  (corps : commande-produit-inexistant.json)
curl -s -i -X POST "%GW%/api/commandes" -H "Content-Type: application/json" --data-binary @commande-produit-inexistant.json
echo.
echo.
echo ------------------------------------------------------------
echo ### 21. ERREUR JSON mal formé
echo ^> POST /unishop-v4/api/commandes  (corps : json-mal-forme.json)
curl -s -i -X POST "%GW%/api/commandes" -H "Content-Type: application/json" --data-binary @json-mal-forme.json
echo.
echo.
echo ------------------------------------------------------------
echo ### 22. ERREUR méthode non autorisée
echo ^> DELETE /unishop-v4/api/produits/1
curl -s -i -X DELETE "%GW%/api/produits/1"
echo.
echo.
echo ------------------------------------------------------------
echo ### 23. ERREUR interface interne non publiée
echo ^> GET /unishop-v4/api/reservations/1
curl -s -i -X GET "%GW%/api/reservations/1"
echo.
echo.
echo ------------------------------------------------------------
echo ### 24. ERREUR route inconnue
echo ^> GET /unishop-v4/api/clients
curl -s -i -X GET "%GW%/api/clients"
echo.
echo.
pause
