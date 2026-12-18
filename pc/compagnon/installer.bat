@echo off
rem Compile envoyer.exe avec le csc.exe de Windows, verifie les tests puis lance l'assistant d'installation.
cd /d "%~dp0"
call "%~dp0construire.bat" || goto :fin
echo.
"%~dp0envoyer.exe" installer
:fin
echo.
pause
