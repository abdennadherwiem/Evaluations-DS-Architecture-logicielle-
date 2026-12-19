@echo off
REM ============================================================================
REM  UniShop v2 - compile, construit UniShopV2.war et le deploie dans Tomcat.
REM  Prerequis : JDK 17+, variable CATALINA_HOME (la meme qu a l evaluation 1).
REM  L application v1 (webapps\UniShop) n est PAS modifiee : la v2 est a cote.
REM ============================================================================
setlocal
chcp 65001 >nul
cd /d "%~dp0"
if "%CATALINA_HOME%"=="" if exist "C:\Dev\SOA\Serveurs\apache-tomcat-11.0.27\lib\servlet-api.jar" set "CATALINA_HOME=C:\Dev\SOA\Serveurs\apache-tomcat-11.0.27"
echo CATALINA_HOME = %CATALINA_HOME%

if "%CATALINA_HOME%"=="" goto sans_tomcat
if not exist "%CATALINA_HOME%\lib\servlet-api.jar" goto sans_tomcat
where javac >nul 2>&1
if errorlevel 1 goto sans_jdk

echo [1/5] Compilation...
if exist target rmdir /s /q target
mkdir target\war\WEB-INF\classes target\war\WEB-INF\lib
javac -encoding UTF-8 -cp "%CATALINA_HOME%\lib\servlet-api.jar;lib\*" -d target\war\WEB-INF\classes src\main\java\tn\unishop\api\*.java src\main\java\tn\unishop\config\*.java src\main\java\tn\unishop\exception\*.java src\main\java\tn\unishop\model\*.java src\main\java\tn\unishop\notification\*.java src\main\java\tn\unishop\repository\*.java src\main\java\tn\unishop\repository\jdbc\*.java src\main\java\tn\unishop\repository\memoire\*.java src\main\java\tn\unishop\service\*.java src\main\java\tn\unishop\web\*.java
if errorlevel 1 goto echec

echo [2/5] Configuration...
copy /Y src\main\resources\db.properties target\war\WEB-INF\classes\ >nul
set "V1=%CATALINA_HOME%\webapps\UniShop\WEB-INF\classes"
if exist "config\db.properties" goto db_local
if exist "%V1%\db.properties" goto db_v1
echo       db.properties par defaut (XAMPP : root sans mot de passe)
goto mail
:db_local
copy /Y "config\db.properties" target\war\WEB-INF\classes\ >nul
echo       db.properties : config\db.properties
goto mail
:db_v1
copy /Y "%V1%\db.properties" target\war\WEB-INF\classes\ >nul
echo       db.properties : repris de l application v1 deployee (evaluation 1)
:mail
if exist "config\mail.properties" copy /Y "config\mail.properties" target\war\WEB-INF\classes\ >nul
if not exist "config\mail.properties" if exist "%V1%\mail.properties" copy /Y "%V1%\mail.properties" target\war\WEB-INF\classes\ >nul
if exist target\war\WEB-INF\classes\mail.properties echo       mail.properties : trouve, envoi d e-mails reels active
if not exist target\war\WEB-INF\classes\mail.properties echo       pas de mail.properties : confirmations ecrites dans les logs Tomcat

echo [3/5] Pages web et bibliotheques...
xcopy /E /Y /I /Q src\main\webapp target\war >nul
copy /Y lib\*.jar target\war\WEB-INF\lib\ >nul

echo [4/5] Construction de target\UniShopV2.war...
pushd target\war
jar cf ..\UniShopV2.war .
popd
if not exist target\UniShopV2.war goto echec

echo [5/5] Deploiement dans %CATALINA_HOME%\webapps...
if exist "%CATALINA_HOME%\webapps\UniShopV2" rmdir /s /q "%CATALINA_HOME%\webapps\UniShopV2"
copy /Y target\UniShopV2.war "%CATALINA_HOME%\webapps\" >nul

echo.
echo [OK] UniShopV2.war deploye.
echo      Si Tomcat tourne, il le charge tout seul en quelques secondes ; sinon :
echo      "%CATALINA_HOME%\bin\startup.bat"
echo.
echo      Site web : http://localhost:8586/UniShopV2/produits
echo      API REST : http://localhost:8586/UniShopV2/api/health
echo      (remplacez 8586 par le port de votre Tomcat si besoin)
pause
exit /b 0

:sans_tomcat
echo [ERREUR] CATALINA_HOME n est pas defini ou ne pointe pas vers Tomcat.
echo          Exemple : set CATALINA_HOME=C:\apache-tomcat-11.0.0
pause
exit /b 1
:sans_jdk
echo [ERREUR] javac introuvable : installez un JDK 17+ et ajoutez son dossier bin au PATH.
pause
exit /b 1
:echec
echo [ERREUR] La construction a echoue (voir les messages ci-dessus).
pause
exit /b 1
