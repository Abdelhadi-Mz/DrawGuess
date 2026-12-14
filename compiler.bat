@echo off
REM Compile toutes les sources de src\ dans out\
cd /d "%~dp0"
where javac >nul 2>nul
if errorlevel 1 (
  echo Java JDK introuvable. Installez un JDK 11 ou plus recent : https://adoptium.net
  pause
  exit /b 1
)
dir /s /b src\*.java > "%TEMP%\drawguess-sources.txt"
javac -encoding UTF-8 -d out @"%TEMP%\drawguess-sources.txt"
if errorlevel 1 (
  echo Erreur de compilation.
  pause
  exit /b 1
)
echo Compilation terminee : out\
