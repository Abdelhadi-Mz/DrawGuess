@echo off
REM Lance le serveur DrawGuess (port 5000, ou : serveur.bat 6000)
cd /d "%~dp0"
call compiler.bat || exit /b 1
chcp 65001 >nul
java -Dstdout.encoding=UTF-8 -cp out drawguess.serveur.Serveur %*
pause
