@echo off
REM ============================================================================
REM  UniShop v4 - tests de resilience (a lancer APRES tests-api.bat, Tomcat demarre)
REM    P1. notification-service arrete  -> la commande est quand meme enregistree
REM    P2. catalogue-service arrete      -> 503 sur le catalogue, les commandes restent consultables
REM    P3. panne de commande_db pendant une commande -> compensation (stock rendu)
REM  Un service est "arrete" en retirant son WAR de webapps (Tomcat le decharge).
REM ============================================================================
setlocal
chcp 65001 >nul
if "%CATALINA_HOME%"=="" if exist "C:\Dev\SOA\Serveurs\apache-tomcat-11.0.27\lib\servlet-api.jar" set "CATALINA_HOME=C:\Dev\SOA\Serveurs\apache-tomcat-11.0.27"
if "%MYSQL%"=="" set "MYSQL=C:\xampp\mysql\bin\mysql.exe"
set "GW=http://localhost:8586/unishop-v4"
set "W=%CATALINA_HOME%\webapps"
set "ARRET=%~dp0..\target\arretes"
if not exist "%ARRET%" mkdir "%ARRET%"
cd /d "%~dp0requetes"

echo ================ P1. notification-service arrete ================
move /Y "%W%\notification-service.war" "%ARRET%\" >nul
echo Attente du dechargement par Tomcat... & timeout /t 12 >nul
curl -s "%GW%/api/health" & echo. & echo.
curl -s -i -X POST "%GW%/api/commandes" -H "Content-Type: application/json" --data-binary @commande-panne.json & echo. & echo.
curl -s -i "%GW%/api/notifications" & echo. & echo.
move /Y "%ARRET%\notification-service.war" "%W%\" >nul
echo Redemarrage de notification-service... & timeout /t 15 >nul

echo ================ P2. catalogue-service arrete ================
move /Y "%W%\catalogue-service.war" "%ARRET%\" >nul
timeout /t 12 >nul
curl -s -i "%GW%/api/produits" & echo. & echo.
curl -s -i -X POST "%GW%/api/commandes" -H "Content-Type: application/json" --data-binary @commande-simple.json & echo. & echo.
curl -s -i "%GW%/api/commandes/1" & echo. & echo.
curl -s "http://localhost:8586/commande-service/api/health" & echo. & echo.
move /Y "%ARRET%\catalogue-service.war" "%W%\" >nul
echo Redemarrage de catalogue-service... & timeout /t 15 >nul

echo ================ P3. panne de commande_db : compensation ================
"%MYSQL%" -uroot -t -e "SELECT id, nom, stock FROM catalogue_db.Produit WHERE id = 4;"
"%MYSQL%" -uroot -e "RENAME TABLE commande_db.LigneCommande TO commande_db.LigneCommande_panne;"
curl -s -i -X POST "%GW%/api/commandes" -H "Content-Type: application/json" --data-binary @commande-panne.json & echo. & echo.
"%MYSQL%" -uroot -e "RENAME TABLE commande_db.LigneCommande_panne TO commande_db.LigneCommande;"
"%MYSQL%" -uroot -t -e "SELECT id, nom, stock FROM catalogue_db.Produit WHERE id = 4;"
"%MYSQL%" -uroot -t -e "SELECT id, statut, commande_id, montant_total FROM catalogue_db.Reservation ORDER BY id;"
pause
