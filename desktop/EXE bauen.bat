@echo off
chcp 65001 >nul
cd /d "%~dp0"
if not exist ".venv\Scripts\python.exe" (
    echo Bitte zuerst "Klarsicht starten.bat" einmal ausführen.
    pause
    exit /b 1
)
".venv\Scripts\python.exe" -m pip install pyinstaller || goto ende
if not exist "klarsicht\blocked_domains.txt" copy "..\shared\blocked_domains.txt" "klarsicht\" >nul
".venv\Scripts\python.exe" fetch_model.py
".venv\Scripts\pyinstaller.exe" --noconfirm Klarsicht.spec
echo.
echo Fertig: dist\Klarsicht.exe
:ende
pause
