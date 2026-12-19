@echo off
REM ============================================================================
REM  UniShop v4 - construit les 4 WAR des microservices et les deploie dans Tomcat.
REM    catalogue-service.war     -> /catalogue-service     (base catalogue_db)
REM    commande-service.war      -> /commande-service      (base commande_db)
REM    notification-service.war  -> /notification-service  (pas de base)
REM    unishop-v4.war (api-gateway) -> /unishop-v4         (site web + /api/*)
REM  ATTENTION : la passerelle ne s appelle PAS unishop.war : sous Windows (noms de fichiers
REM  insensibles a la casse) ce nom ecraserait UniShop.war de l evaluation 1.
REM  Prerequis : JDK 17+, CATALINA_HOME, MySQL (XAMPP) avec catalogue_db et commande_db.
REM  Les applications des evaluations 1 et 2 (UniShop, UniShopV2) ne sont pas touchees.
REM ============================================================================
setlocal enabledelayedexpansion
chcp 65001 >nul
cd /d "%~dp0"
if "%CATALINA_HOME%"=="" if exist "C:\Dev\SOA\Serveurs\apache-tomcat-11.0.27\lib\servlet-api.jar" set "CATALINA_HOME=C:\Dev\SOA\Serveurs\apache-tomcat-11.0.27"
echo CATALINA_HOME = %CATALINA_HOME%
if "%CATALINA_HOME%"=="" goto sans_tomcat
if not exist "%CATALINA_HOME%\lib\servlet-api.jar" goto sans_tomcat
where javac >nul 2>&1
if errorlevel 1 goto sans_jdk

if exist target rmdir /s /q target
mkdir target
echo [1/2] Compilation et construction des WAR...
call :construire catalogue-service catalogue-service "lib\mysql-connector-j-*.jar" "catalogue-service\src\main\java\tn\unishop\catalogue\*.java"
if errorlevel 1 goto echec
call :construire commande-service commande-service "lib\mysql-connector-j-*.jar" "commande-service\src\main\java\tn\unishop\commande\*.java"
if errorlevel 1 goto echec
call :construire notification-service notification-service "lib\jakarta.mail-api-*.jar lib\angus-mail-*.jar lib\jakarta.activation-api-*.jar lib\angus-activation-*.jar" "notification-service\src\main\java\tn\unishop\notification\*.java"
if errorlevel 1 goto echec
call :construire api-gateway unishop-v4 "" "api-gateway\src\main\java\tn\unishop\gateway\*.java api-gateway\src\main\java\tn\unishop\gateway\web\*.java"
if errorlevel 1 goto echec

echo [2/2] Deploiement dans %CATALINA_HOME%\webapps...
for %%W in (catalogue-service commande-service notification-service unishop-v4) do (
  if exist "%CATALINA_HOME%\webapps\%%W" rmdir /s /q "%CATALINA_HOME%\webapps\%%W"
  copy /Y target\%%W.war "%CATALINA_HOME%\webapps\" >nul
  echo       %%W.war -^> /%%W
)
echo.
echo [OK] 4 microservices deployes.
echo      Site web (via api-gateway) : http://localhost:8586/unishop-v4/produits
echo      Etat des services          : http://localhost:8586/unishop-v4/etat
echo      API (point d entree unique): http://localhost:8586/unishop-v4/api/health
pause
exit /b 0

:construire
REM %1 = dossier du service, %2 = nom du WAR, %3 = jars a inclure, %4 = sources (chemins relatifs)
set "D=%~1"
set "OUT=target\%~1\WEB-INF\classes"
mkdir "%OUT%" "target\%~1\WEB-INF\lib"
javac -encoding UTF-8 -nowarn -cp "%CATALINA_HOME%\lib\servlet-api.jar;lib\*" -d "%OUT%" commun\src\main\java\tn\unishop\commun\*.java %~4
if errorlevel 1 exit /b 1
if exist "%D%\src\main\resources" xcopy /E /Y /I /Q "%D%\src\main\resources" "%OUT%" >nul
if exist "%D%\src\main\webapp" xcopy /E /Y /I /Q "%D%\src\main\webapp" "target\%~1" >nul
for %%J in (%~3) do copy /Y "%%J" "target\%~1\WEB-INF\lib\" >nul
pushd target\%~1
jar cf ..\%~2.war .
popd
echo       %~2.war construit
exit /b 0

:sans_tomcat
echo [ERREUR] CATALINA_HOME n est pas defini ou ne pointe pas vers Tomcat.
pause
exit /b 1
:sans_jdk
echo [ERREUR] javac introuvable : installez un JDK 17+.
pause
exit /b 1
:echec
echo [ERREUR] La construction a echoue (voir les messages ci-dessus).
pause
exit /b 1
