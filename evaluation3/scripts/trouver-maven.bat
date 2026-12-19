@echo off
REM ============================================================================
REM  Trouve Maven et le met dans la variable MVN (appele par lancer.bat et tester.bat,
REM  depuis le dossier du projet).
REM  1) mvn.cmd dans le PATH  2) copie locale dans .outils  3) telechargement automatique.
REM ============================================================================
set "MVN="
set "MAVEN_VERSION=3.9.9"
for /f "delims=" %%i in ('where mvn.cmd 2^>nul') do if not defined MVN set "MVN=%%i"
if defined MVN goto :verifier

if exist ".outils\apache-maven-%MAVEN_VERSION%\bin\mvn.cmd" goto maven_local

echo Maven introuvable dans le PATH : telechargement de Maven %MAVEN_VERSION% dans .outils ...
if not exist ".outils" mkdir ".outils"
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; [Net.ServicePointManager]::SecurityProtocol='Tls12'; Invoke-WebRequest -UseBasicParsing 'https://archive.apache.org/dist/maven/maven-3/%MAVEN_VERSION%/binaries/apache-maven-%MAVEN_VERSION%-bin.zip' -OutFile '.outils\maven.zip'; Expand-Archive -Force '.outils\maven.zip' '.outils'; Remove-Item '.outils\maven.zip'"
if exist ".outils\apache-maven-%MAVEN_VERSION%\bin\mvn.cmd" goto maven_local
echo [ERREUR] Impossible d installer Maven. Installez-le, ou ouvrez le projet dans IntelliJ / Eclipse.
goto :eof

:maven_local
set "MVN=%CD%\.outils\apache-maven-%MAVEN_VERSION%\bin\mvn.cmd"

:verifier
echo Maven utilise : %MVN%
call "%MVN%" -v
if errorlevel 1 (
    echo.
    echo [ERREUR] Maven ne demarre pas. Cause la plus frequente : JAVA_HOME absent ou incorrect.
    echo          Exemple : set JAVA_HOME=C:\Program Files\Java\jdk-17
    set "MVN="
)
