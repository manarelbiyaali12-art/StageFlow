@echo off
powershell -NoProfile -File "%~dp0start-local.ps1"
exit /b %errorlevel%
