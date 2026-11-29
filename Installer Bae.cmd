@echo off
rem Installe Bae best bae cuisine sur le Monsieur Cuisine Connect (assistant en francais).
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -Command "Get-ChildItem -Recurse -LiteralPath '%~dp0tools' | Unblock-File" >nul 2>&1
start "" powershell -NoProfile -STA -ExecutionPolicy Bypass -WindowStyle Hidden -File "%~dp0tools\setup\installeur.ps1"
