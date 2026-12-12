@echo off
setlocal

cd /d "%~dp0" || exit /b 1

title Fidecompro - Servidor

REM Configurar el JDK instalado en el equipo.
if exist "%ProgramFiles%\Java\jdk-22\bin\javac.exe" (
    set "PATH=%ProgramFiles%\Java\jdk-22\bin;%PATH%"
)

REM Buscar el controlador H2 descargado por Maven.
set "H2=%USERPROFILE%\.m2\repository\com\h2database\h2\2.3.232\h2-2.3.232.jar"

REM Buscar una copia local del controlador.
if not exist "%H2%" (
    set "H2=%~dp0lib\h2.jar"
)

REM Verificar la existencia del controlador.
if not exist "%H2%" (
    echo No se encontro el controlador H2.
    echo Verifique el archivo pom.xml.
    echo Ejecute Clean and Build desde NetBeans.
    pause
    exit /b 1
)

echo Iniciando servidor Fidecompro...
echo.

REM Compilar las clases del proyecto.
call compilar.bat

if errorlevel 1 (
    echo Error durante la compilacion.
    pause
    exit /b 1
)

REM Preparar los certificados digitales.
call preparar_tls.bat

if errorlevel 1 (
    echo No fue posible preparar los certificados TLS.
    pause
    exit /b 1
)

REM Crear la carpeta de datos.
if not exist datos mkdir datos

echo.
echo Controlador H2 encontrado.
echo Certificados TLS disponibles.
echo Iniciando servicio de inventario y facturacion...
echo.

REM Iniciar el servidor con acceso a la base de datos.
java "-Djavax.net.ssl.keyStore=certs/servidor.p12" "-Djavax.net.ssl.keyStoreType=PKCS12" "-Djavax.net.ssl.keyStorePassword=cambioLocal2026" -cp "build/classes;%H2%" fidecompro.red.Servidor

set "FIDE_RESULTADO=%errorlevel%"

if not "%FIDE_RESULTADO%"=="0" (
    echo.
    echo El servidor finalizo con un error.
    pause
)

exit /b %FIDE_RESULTADO%