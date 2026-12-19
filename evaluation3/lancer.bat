@echo off
REM ============================================================================
REM  UniShop - Evaluation 3 : demarre l'orchestrateur BPMN (Spring Boot + Camunda 7)
REM  Prerequis : JDK 17+ ; UniShopV2 (evaluation 2) deploye sur Tomcat et MySQL demarre.
REM ============================================================================
setlocal
chcp 65001 >nul
cd /d "%~dp0"

where java >nul 2>&1
if errorlevel 1 (
    echo [ERREUR] java introuvable : installez un JDK 17+ et ajoutez son dossier bin au PATH.
    pause
    exit /b 1
)

call scripts\trouver-maven.bat
if not defined MVN (
    pause
    exit /b 1
)

echo.
echo Verification du service UniShop (evaluation 2) ...
curl -s -o nul -w "  GET /api/health -> HTTP %%{http_code}\n" --max-time 5 http://localhost:8586/UniShopV2/api/health
echo   (si ce n est pas 200 : demarrez Tomcat et MySQL, ou corrigez unishop.api.url dans
echo    src\main\resources\application.yaml)
echo.
echo Demarrage de l orchestrateur (le premier lancement telecharge les dependances : quelques minutes)
echo Attendez la ligne "Started OrchestrateurApplication", puis ouvrez :
echo.
echo   Camunda (Cockpit / Tasklist / Admin) : http://localhost:8080      demo / demo   et   john / john
echo   Facade REST de l orchestrateur      : http://localhost:8080/orchestration/commandes
echo   API REST du moteur                  : http://localhost:8080/engine-rest/process-definition
echo   Console H2 (tables du moteur)       : http://localhost:8080/h2-console   (JDBC URL : jdbc:h2:file:./camunda-h2-database, user sa)
echo.
REM On construit le JAR puis on le lance avec java -jar : "mvn spring-boot:run" echoue quand le
REM chemin du projet contient un accent (C:\2eme iit... avec e accent) car le classpath est mal encode.
call "%MVN%" -q -DskipTests clean package
if errorlevel 1 (
    echo.
    echo [ERREUR] La construction a echoue : lisez les lignes [ERROR] ci-dessus.
    pause
    exit /b 1
)

REM Meme Java que Maven (JAVA_HOME = JDK 17) : le "java" du PATH peut etre une version plus ancienne.
set "JAVA_EXE=java"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
echo Java utilise : %JAVA_EXE%
"%JAVA_EXE%" -version > target\java-version.txt 2>&1
type target\java-version.txt
echo.
REM Le JAR est lance depuis un dossier SANS accent : depuis "C:\2eme iit..." (e accent), Camunda ne
REM parvient pas a charger les schemas XSD de BPMN 2.0 ranges dans le JAR (erreur ENGINE-09005).
set "RUN_DIR=%LOCALAPPDATA%\unishop-orchestration"
if not exist "%RUN_DIR%" mkdir "%RUN_DIR%"
copy /Y target\unishop-orchestration.jar "%RUN_DIR%\unishop-orchestration.jar" >nul
echo JAR lance depuis : %RUN_DIR%
echo Journal complet : target\orchestrateur.log
echo.
"%JAVA_EXE%" -jar "%RUN_DIR%\unishop-orchestration.jar" --logging.file.name=target/orchestrateur.log
if errorlevel 1 (
    echo.
    echo [ERREUR] L orchestrateur s est arrete : lisez les erreurs ci-dessus ou target\orchestrateur.log
)
pause
