@echo off
chcp 65001 >nul
title Klarsicht
cd /d "%~dp0"

rem --- Administratorrechte anfordern (für die Webseiten-Sperre) ---
net session >nul 2>&1
if %errorlevel% neq 0 (
    powershell -Command "Start-Process -FilePath '%~f0' -Verb RunAs"
    exit /b
)

rem --- Python prüfen ---
where py >nul 2>&1
if %errorlevel% equ 0 ( set PY=py ) else ( set PY=python )
%PY% --version >nul 2>&1
if %errorlevel% neq 0 (
    echo Python ist nicht installiert.
    echo Bitte Python 3.10 oder neuer von https://www.python.org/downloads/ installieren
    echo und dabei "Add python.exe to PATH" ankreuzen. Danach diese Datei erneut starten.
    pause
    exit /b 1
)

rem --- Einmalige Einrichtung ---
if not exist ".venv\Scripts\pythonw.exe" (
    echo Ersteinrichtung, das dauert einen Moment ...
    %PY% -m venv .venv || goto fehler
    ".venv\Scripts\python.exe" -m pip install --upgrade pip >nul
    ".venv\Scripts\python.exe" -m pip install -r requirements.txt || goto fehler
)
if not exist "klarsicht\models\320n.onnx" (
    ".venv\Scripts\python.exe" fetch_model.py || goto fehler
)

start "" ".venv\Scripts\pythonw.exe" -m klarsicht
exit /b 0

:fehler
echo.
echo Bei der Einrichtung ist ein Fehler aufgetreten (siehe oben).
pause
exit /b 1
