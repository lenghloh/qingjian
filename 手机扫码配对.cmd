@echo off
cd /d "%~dp0"
node pair.mjs
if errorlevel 1 pause
