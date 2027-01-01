@echo off
cd /d "%~dp0.." || exit /b 1
node desktop/pair.mjs
if errorlevel 1 pause
