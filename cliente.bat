@echo off
setlocal

cd /d "%~dp0" || exit /b 1

title Fidecompro - Cliente

REM Configurar el JDK instalado en el equipo.
if exist "%ProgramFiles%\Java\jdk-22\bin\javac.exe" (
    set "PATH=%ProgramFiles%\Java\jdk-22\bin;%PATH%"
)

REM Verificar los certificados digitales.
if not exist certs\truststore.p12 (
    echo No se encontraron los certificados TLS.
    echo Inicie primero el archivo servidor.bat.
    pause
    exit /b 1
)

echo Iniciando cliente Fidecompro...
echo.

REM Compilar las clases del proyecto.
call compilar.bat

if errorlevel 1 (
    echo Error durante la compilacion.
    pause
    exit /b 1
)

echo.
echo Certificado disponible.
echo Abriendo la aplicacion...
echo.

REM Iniciar la aplicacion cliente.
java "-Djavax.net.ssl.trustStore=certs/truststore.p12" "-Djavax.net.ssl.trustStoreType=PKCS12" "-Djavax.net.ssl.trustStorePassword=cambioLocal2026" -cp "build/classes" fidecompro.cliente.ClienteApp

set "FIDE_RESULTADO=%errorlevel%"

if not "%FIDE_RESULTADO%"=="0" (
    echo.
    echo La aplicacion finalizo con un error.
    pause
)

exit /b %FIDE_RESULTADO%