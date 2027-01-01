@echo off
cd /d "%~dp0.." || exit /b 1
call node sync.mjs --stop
timeout /t 4 /nobreak >nul
node sync.mjs
pause
