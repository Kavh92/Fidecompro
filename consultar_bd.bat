@echo off
setlocal

cd /d "%~dp0" || exit /b 1

title Fidecompro - Consulta de base de datos H2

REM Configurar el JDK instalado.
if exist "%ProgramFiles%\Java\jdk-22\bin\java.exe" (
    set "PATH=%ProgramFiles%\Java\jdk-22\bin;%PATH%"
)

REM Localizar el controlador de H2.
set "H2=%USERPROFILE%\.m2\repository\com\h2database\h2\2.3.232\h2-2.3.232.jar"

if not exist "%H2%" (
    set "H2=%~dp0lib\h2.jar"
)

if not exist "%H2%" (
    echo No se encontro el controlador H2.
    pause
    exit /b 1
)

REM Verificar que exista la base de datos.
if not exist "datos\fidecompro.mv.db" (
    echo No se encontro la base de datos.
    pause
    exit /b 1
)

echo ================================================
echo       FIDECOMPRO - CONSULTA DE BASE DE DATOS
echo ================================================
echo.

set "URL=jdbc:h2:file:./datos/fidecompro;IFEXISTS=TRUE;ACCESS_MODE_DATA=r"

echo TABLAS DE LA BASE DE DATOS
echo.

java -cp "%H2%" org.h2.tools.Shell -url "%URL%" -user sa -password "" -sql "SHOW TABLES;"

echo.
echo USUARIOS REGISTRADOS
echo.

java -cp "%H2%" org.h2.tools.Shell -url "%URL%" -user sa -password "" -sql "SELECT id, nombre FROM usuarios;"

echo.
echo CLIENTES REGISTRADOS
echo.

java -cp "%H2%" org.h2.tools.Shell -url "%URL%" -user sa -password "" -sql "SELECT * FROM clientes;"

echo.
echo CATEGORIAS REGISTRADAS
echo.

java -cp "%H2%" org.h2.tools.Shell -url "%URL%" -user sa -password "" -sql "SELECT * FROM categorias;"

echo.
echo PRODUCTOS Y EXISTENCIAS
echo.

java -cp "%H2%" org.h2.tools.Shell -url "%URL%" -user sa -password "" -sql "SELECT * FROM productos;"

echo.
echo FACTURAS REGISTRADAS
echo.

java -cp "%H2%" org.h2.tools.Shell -url "%URL%" -user sa -password "" -sql "SELECT * FROM facturas ORDER BY fecha;"

echo.
echo DETALLES DE FACTURAS
echo.

java -cp "%H2%" org.h2.tools.Shell -url "%URL%" -user sa -password "" -sql "SELECT * FROM detalles;"

echo.
echo MOVIMIENTOS DE INVENTARIO
echo.

java -cp "%H2%" org.h2.tools.Shell -url "%URL%" -user sa -password "" -sql "SELECT * FROM movimientos ORDER BY id;"

echo.
echo TOTAL DE VENTAS REGISTRADAS
echo.

java -cp "%H2%" org.h2.tools.Shell -url "%URL%" -user sa -password "" -sql "SELECT COUNT(*) AS CANTIDAD_FACTURAS, SUM(total) AS TOTAL_VENTAS FROM facturas;"

echo.
echo ================================================
echo             FIN DE LAS CONSULTAS
echo ================================================

pause