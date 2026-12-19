@echo off
REM Teste tous les endpoints de l API UniShop v2 deployee sur Tomcat.
REM Usage : tests-api.bat [URL]   (defaut : http://localhost:8586/UniShopV2)
chcp 65001 >nul
cd /d "%~dp0requetes"
set "BASE=%~1"
if "%BASE%"=="" set "BASE=http://localhost:8586/UniShopV2"
where curl >nul 2>&1
if errorlevel 1 goto pas_de_curl
curl -s -o nul -f "%BASE%/api/health"
if errorlevel 1 goto api_absente
echo L API repond sur %BASE%, lancement des 19 tests...
echo.
call :appel "1. Sante de l API"                   GET  /api/health
call :appel "2. Catalogue complet"                 GET  /api/produits
call :appel "3. Recherche nom ou categorie"        GET  "/api/produits?q=accessoires"
call :appel "4. Detail d un produit"               GET  /api/produits/2
call :appel "5. Categories"                        GET  /api/categories
call :appel "6. Commande d un produit"             POST /api/commandes commande-simple.json
call :appel "7. Commande de plusieurs produits"    POST /api/commandes commande-multi.json
call :appel "8. Stock apres commande"              GET  /api/produits/2
call :appel "9. Liste des commandes"               GET  /api/commandes
call :appel "10. Detail d une commande"            GET  /api/commandes/1
call :appel "11. Commandes d un client"            GET  "/api/commandes?email=karim@exemple.tn"
call :appel "12. ERREUR produit inexistant"        GET  /api/produits/999
call :appel "13. ERREUR identifiant invalide"      GET  /api/produits/abc
call :appel "14. ERREUR donnees invalides"         POST /api/commandes commande-invalide.json
call :appel "15. ERREUR stock insuffisant"         POST /api/commandes commande-stock-insuffisant.json
call :appel "16. ERREUR produit commande inconnu"  POST /api/commandes commande-produit-inexistant.json
call :appel "17. ERREUR JSON mal forme"            POST /api/commandes json-mal-forme.json
call :appel "18. ERREUR methode non autorisee"     DELETE /api/produits/1
call :appel "19. ERREUR route inconnue"            GET  /api/clients
pause
exit /b 0

:pas_de_curl
echo ERREUR : curl est introuvable sur ce PC.
pause
exit /b 1

:api_absente
echo.
echo ERREUR : l API ne repond pas sur %BASE%/api/health
echo Verifiez que Tomcat est demarre et que UniShopV2.war est deploye.
echo Voir build_and_deploy.bat et les logs dans %%CATALINA_HOME%%\logs
pause
exit /b 1

:appel
echo ------------------------------------------------------------
echo ### %~1
echo ^> %2 %~3
if "%~4"=="" goto sans_corps
curl -sS -i -X %2 "%BASE%%~3" -H "Content-Type: application/json" --data-binary @%4
goto fin_appel
:sans_corps
curl -sS -i -X %2 "%BASE%%~3"
:fin_appel
echo.
echo.
exit /b 0
