@echo off
REM Lance les tests automatiques (unitaires + HTTP). Sans MySQL ni Tomcat demarre.
REM   lancer-tests.bat          -> 32 tests
REM   lancer-tests.bat --mysql  -> + 3 tests sur la vraie base unishop_db (XAMPP demarre)
setlocal
chcp 65001 >nul
cd /d "%~dp0"
if "%CATALINA_HOME%"=="" if exist "C:\Dev\SOA\Serveurs\apache-tomcat-11.0.27\lib\servlet-api.jar" set "CATALINA_HOME=C:\Dev\SOA\Serveurs\apache-tomcat-11.0.27"
echo CATALINA_HOME = %CATALINA_HOME%
if "%CATALINA_HOME%"=="" goto sans_tomcat
if exist target\tests rmdir /s /q target\tests
mkdir target\tests\main target\tests\test
set "CP=%CATALINA_HOME%\lib\servlet-api.jar;lib\*"
javac -encoding UTF-8 -cp "%CP%" -d target\tests\main src\main\java\tn\unishop\api\*.java src\main\java\tn\unishop\config\*.java src\main\java\tn\unishop\exception\*.java src\main\java\tn\unishop\model\*.java src\main\java\tn\unishop\notification\*.java src\main\java\tn\unishop\repository\*.java src\main\java\tn\unishop\repository\jdbc\*.java src\main\java\tn\unishop\repository\memoire\*.java src\main\java\tn\unishop\service\*.java src\main\java\tn\unishop\web\*.java
if errorlevel 1 goto echec
javac -encoding UTF-8 -cp "target\tests\main;%CP%" -d target\tests\test src\test\java\tn\unishop\*.java src\test\java\tn\unishop\support\*.java src\test\java\tn\unishop\unit\*.java src\test\java\tn\unishop\integration\*.java
if errorlevel 1 goto echec
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "target\tests\main;target\tests\test;%CP%" tn.unishop.AllTests %*
pause
exit /b 0
:sans_tomcat
echo [ERREUR] CATALINA_HOME n est pas defini (necessaire pour servlet-api.jar).
pause
exit /b 1
:echec
echo [ERREUR] Compilation echouee.
pause
exit /b 1
