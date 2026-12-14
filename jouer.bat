@echo off
REM Ouvre une fenetre de joueur
cd /d "%~dp0"
call compiler.bat || exit /b 1
start "" javaw -cp out drawguess.client.DrawGuess
