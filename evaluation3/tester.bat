@echo off
REM ============================================================================
REM  UniShop - Evaluation 3 : tests automatiques du processus BPMN
REM  Le vrai moteur Camunda execute le vrai fichier .bpmn ; UniShop est remplace par un
REM  faux serveur qui respecte le meme contrat REST. Ni Tomcat ni MySQL ne sont necessaires.
REM ============================================================================
setlocal
chcp 65001 >nul
cd /d "%~dp0"
call scripts\trouver-maven.bat
if not defined MVN (
    pause
    exit /b 1
)
call "%MVN%" test
if errorlevel 1 (
    echo.
    echo [ERREUR] Des tests ont echoue ou la compilation a echoue : lisez les lignes [ERROR] ci-dessus.
)
pause
