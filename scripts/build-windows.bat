@echo off
REM Compila Zigurat Player en Windows. Ejecutar desde CMD:  scripts\build-windows.bat
REM Resultado: dist\main\app\Zigurat Player\Zigurat Player.exe
setlocal enabledelayedexpansion
cd /d "%~dp0\.."

REM Busca un JDK 21 si JAVA_HOME no apunta a uno
echo %JAVA_HOME% | findstr /i "21" >nul
if errorlevel 1 (
  set "JAVA_HOME="
  for /d %%D in ("C:\Program Files\Eclipse Adoptium\jdk-21*") do set "JAVA_HOME=%%D"
  if not defined JAVA_HOME for /d %%D in ("C:\Program Files\Java\jdk-21*") do set "JAVA_HOME=%%D"
  if not defined JAVA_HOME for /d %%D in ("C:\Program Files\Microsoft\jdk-21*") do set "JAVA_HOME=%%D"
)
if not defined JAVA_HOME (
  echo No se encontro JDK 21. Instalalo ^(Temurin 21^) o define JAVA_HOME.
  exit /b 1
)
echo Usando JAVA_HOME=%JAVA_HOME%

python scripts\fetch-engine.py windows
if errorlevel 1 exit /b 1
call gradlew.bat :composeApp:createDistributable
if errorlevel 1 exit /b 1

echo.
echo Listo: dist\main\app\Zigurat Player\Zigurat Player.exe
if /i "%~1"=="run" start "" "dist\main\app\Zigurat Player\Zigurat Player.exe"
