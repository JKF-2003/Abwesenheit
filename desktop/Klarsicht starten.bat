@echo off
title Klarsicht
set "HERE=%~dp0"
cd /d "%HERE%"

rem --- Administratorrechte anfordern (fuer die Webseiten-Sperre) ---
net session >nul 2>&1
if %errorlevel% neq 0 (
    powershell -NoProfile -Command "Start-Process -FilePath '%~f0' -WorkingDirectory '%HERE%' -Verb RunAs"
    exit /b
)

set "VENV=%HERE%.venv"
set "VPY=%VENV%\Scripts\python.exe"
set "VPYW=%VENV%\Scripts\pythonw.exe"

rem --- Schon eingerichtet? Dann direkt starten ---
if exist "%VENV%\klarsicht-ok.txt" goto starten

if not exist "%HERE%klarsicht\ui.py" (
    echo Die Klarsicht-Dateien wurden nicht gefunden in:
    echo %HERE%
    echo Bitte die ZIP zuerst mit "Alle extrahieren" entpacken und die Datei im entpackten Ordner starten.
    pause
    exit /b 1
)

rem --- Passende Python-Version suchen (das Erkennungsmodul gibt es fuer 3.11 bis 3.14) ---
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
    echo Bitte Python 3.14 installieren: https://www.python.org/downloads/release/python-31411/
    echo dort "Windows installer (64-bit)" waehlen und "Add python.exe to PATH" ankreuzen.
    echo Danach diese Datei erneut starten.
    pause
    exit /b 1
)
:gefunden
echo Verwende %PY%
echo Ordner: %HERE%

rem --- Einmalige Einrichtung ---
echo Ersteinrichtung, das dauert 1-3 Minuten ...
if exist "%VENV%" rmdir /s /q "%VENV%"
%PY% -m venv "%VENV%" || goto fehler
"%VPY%" -m pip install --upgrade pip >nul
"%VPY%" -m pip install "onnxruntime>=1.17" "numpy>=1.24" "mss>=9.0" "Pillow>=10.0" "psutil>=5.9" || goto fehler
if not exist "%HERE%klarsicht\models\320n.onnx" (
    "%VPY%" "%HERE%fetch_model.py" || goto fehler
)
echo ok > "%VENV%\klarsicht-ok.txt"
echo Fertig eingerichtet.

:starten
cd /d "%HERE%"
start "" "%VPYW%" -m klarsicht
exit /b 0

:fehler
echo.
echo Bei der Einrichtung ist ein Fehler aufgetreten (siehe oben).
echo Bitte einen Screenshot davon an Claude schicken.
pause
exit /b 1
