@echo off
setlocal EnableDelayedExpansion

cd /d "%~dp0" || exit /b 1

where javac >nul 2>&1
if errorlevel 1 (
    echo Agregue el bin del JDK 17 o superior al PATH.
    pause
    exit /b 1
)

if not exist build mkdir build
if not exist build\classes mkdir build\classes

(for /d %%p in (src\main\java\fidecompro\*) do for %%f in ("%%p\*.java") do (
    set "ruta=%%~f"
    echo "!ruta:\=/!"
)) > build\sources.txt

javac -encoding UTF-8 --release 17 -d build\classes @build\sources.txt

if errorlevel 1 (
    echo Error de compilacion. Revise las clases y el JDK.
    pause
    exit /b 1
)

echo Compilacion completada.