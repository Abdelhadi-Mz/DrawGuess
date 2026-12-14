@echo off
REM Test sur un seul PC : le serveur + 2 fenetres de joueur
cd /d "%~dp0"
call compiler.bat || exit /b 1
start "DrawGuess - Serveur" cmd /k "chcp 65001 >nul & java -Dstdout.encoding=UTF-8 -cp out drawguess.serveur.Serveur"
timeout /t 2 /nobreak >nul
start "" javaw -cp out drawguess.client.DrawGuess
start "" javaw -cp out drawguess.client.DrawGuess
