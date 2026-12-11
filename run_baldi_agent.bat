@echo off
setlocal
cd /d "%~dp0"

where python >nul 2>&1
if errorlevel 1 (
    echo Python not found. Install Python 3.10 or later and add it to PATH.
    goto :fail
)

if not exist ".venv\Scripts\python.exe" (
    echo Creating Python virtual environment...
    python -m venv .venv
    if errorlevel 1 goto :fail
)

.venv\Scripts\python.exe -m pip install -r requirements-baldi.txt
if errorlevel 1 goto :fail

echo.
echo Start Baldi's Basics Classic Remastered and leave it open.
echo The script does not use Ollama or download any AI model.
echo.
.venv\Scripts\python.exe .\baldi_scripted.py --steps 300
set "RESULT=%ERRORLEVEL%"
echo.
echo Agent exited with code %RESULT%.
pause
exit /b %RESULT%

:fail
echo.
echo Setup did not complete. Read the message above, fix the issue, then run this file again.
pause
exit /b 1
