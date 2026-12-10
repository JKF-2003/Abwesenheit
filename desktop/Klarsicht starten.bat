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

rem --- Schon eingerichtet? Dann direkt starten ---
if exist ".venv\klarsicht-ok.txt" goto starten

rem --- Passende Python-Version suchen (das Erkennungsmodul gibt es für 3.11 bis 3.14) ---
set PY=
for %%V in (3.14 3.13 3.12 3.11) do (
    if not defined PY (
        py -%%V -c "import sys" >nul 2>&1 && set PY=py -%%V
    )
)
if defined PY goto gefunden
where py >nul 2>&1 || goto keinpython
echo Keine passende Python-Version gefunden - installiere Python 3.14 ...
py install 3.14
py -3.14 -c "import sys" >nul 2>&1 && set PY=py -3.14
:keinpython
if not defined PY (
    echo.
    echo Es wird Python 3.11, 3.12, 3.13 oder 3.14 benoetigt ^(64-Bit^).
    echo Neuere Versionen wie 3.15 werden vom Erkennungsmodul noch nicht unterstuetzt.
    echo.
    echo Bitte Python 3.14 installieren: https://www.python.org/downloads/release/python-31411/
    echo dort "Windows installer (64-bit)" waehlen und "Add python.exe to PATH" ankreuzen.
    echo Danach diese Datei erneut starten.
    pause
    exit /b 1
)
:gefunden
echo Verwende %PY%

rem --- Einmalige Einrichtung ---
echo Ersteinrichtung, das dauert 1-3 Minuten ...
if exist ".venv" rmdir /s /q ".venv"
%PY% -m venv .venv || goto fehler
".venv\Scripts\python.exe" -m pip install --upgrade pip >nul
".venv\Scripts\python.exe" -m pip install -r requirements.txt || goto fehler
if not exist "klarsicht\models\320n.onnx" (
    ".venv\Scripts\python.exe" fetch_model.py || goto fehler
)
echo ok > ".venv\klarsicht-ok.txt"

:starten
start "" ".venv\Scripts\pythonw.exe" -m klarsicht
exit /b 0

:fehler
echo.
echo Bei der Einrichtung ist ein Fehler aufgetreten (siehe oben).
echo Bitte einen Screenshot davon an Claude schicken.
pause
exit /b 1
