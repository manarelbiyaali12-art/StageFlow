@echo off
powershell -NoProfile -File "%~dp0START_PRIVATE_WINDOWS.ps1" %*
exit /b %errorlevel%
