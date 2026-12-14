@echo off
REM Compile DrawGuess, start the server and 2 player windows.
chcp 65001 >nul
cd /d "%~dp0"
where javac >nul 2>nul
if errorlevel 1 (
  echo Java JDK introuvable. Installez un JDK 11 ou plus recent : https://adoptium.net
  pause
  exit /b 1
)
echo Compilation...
javac -encoding UTF-8 -d classes *.java
if errorlevel 1 (
  echo Erreur de compilation.
  pause
  exit /b 1
)
start "DrawGuess - Serveur" cmd /k java -Dstdout.encoding=UTF-8 -cp classes Serveur
timeout /t 2 /nobreak >nul
start "" javaw -cp classes DrawGuess
start "" javaw -cp classes DrawGuess
