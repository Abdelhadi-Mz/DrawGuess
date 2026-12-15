@echo off
REM Compile toutes les sources de src\ dans out\
cd /d "%~dp0"
where javac >nul 2>nul
if errorlevel 1 (
  echo Java JDK introuvable. Installez un JDK 11 ou plus recent : https://adoptium.net
  pause
  exit /b 1
)
javac -encoding UTF-8 -d out src\drawguess\commun\*.java src\drawguess\serveur\*.java src\drawguess\client\*.java
if errorlevel 1 (
  echo Erreur de compilation.
  pause
  exit /b 1
)
echo Compilation terminee : out\
