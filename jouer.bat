@echo off
REM Open one player window only (when the server runs on another PC).
cd /d "%~dp0"
javac -encoding UTF-8 -d classes *.java
if errorlevel 1 (
  echo Erreur de compilation.
  pause
  exit /b 1
)
start "" javaw -cp classes DrawGuess
