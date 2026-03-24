@echo off
REM Script para compilar el proyecto TCP Cliente-Servidor con balanceador

cd /d "%~dp0"
echo Compilando proyecto...
javac -cp src src/common/*.java src/balancer/*.java src/server/*.java src/client/*.java src/*.java

if errorlevel 1 (
    echo Error durante la compilacion.
    pause
    exit /b 1
)

echo Compilacion exitosa.
echo.
echo Para ejecutar:
echo   - Servidor: java -cp src ServerMain
echo   - Clientes: java -cp src ClientMain
pause
