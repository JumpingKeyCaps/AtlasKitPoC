@echo off
setlocal
cd /d "%~dp0"

if "%~1"=="" (
    echo Glisse un ou plusieurs PNG sur pack_notrim.bat
    pause
    exit /b 1
)

python packer.py %* --no-trim --pot --prefix kiera_notrim
if errorlevel 1 pause