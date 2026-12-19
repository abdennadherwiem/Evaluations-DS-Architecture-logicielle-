@echo off
REM Demonstration de bout en bout : orchestrateur (8080) + UniShopV2 sur Tomcat (8586).
REM Usage : scenarios.bat [url orchestrateur] [url api UniShop]
setlocal
cd /d "%~dp0"
set "ORCH=%~1"
if "%ORCH%"=="" set "ORCH=http://localhost:8080"
set "API=%~2"
if "%API%"=="" set "API=http://localhost:8586/UniShopV2/api"
powershell -NoProfile -ExecutionPolicy Bypass -File scripts\scenarios.ps1 -Orchestrateur "%ORCH%" -UniShop "%API%"
pause
