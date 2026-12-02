@echo off
setlocal
cd /d "%~dp0"

if not exist "credencial\urna-cidada.json" (
    echo Credencial do Firebase nao encontrada.
    echo Coloque o arquivo urna-cidada.json dentro da pasta credencial.
    pause
    exit /b 1
)

if not exist "UrnaCidada\UrnaCidada.exe" (
    echo Aplicativo portatil nao encontrado.
    echo Gere a pasta UrnaCidada executando montar-pendrive.ps1 no projeto.
    pause
    exit /b 1
)

start "" /D "%~dp0" "%~dp0UrnaCidada\UrnaCidada.exe"
exit /b 0
