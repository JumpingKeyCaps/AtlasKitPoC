@echo off
setlocal
cd /d "%~dp0"

if "%~1"=="" (
    echo Glisse un ou plusieurs PNG sur pack_trim.bat
    pause
    exit /b 1
)

python packer.py %* --pot --prefix kiera_trim
if errorlevel 1 pause