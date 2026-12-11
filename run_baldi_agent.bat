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
echo Experimental open-loop map route: the agent will focus the Baldi window and move automatically.
echo Start a fresh Classic Style game at the starting intersection before continuing.
echo The Think Pad fallback chooses 0; this is not a guaranteed solver or victory run.
echo Press F8 to stop at any time.
echo.
.venv\Scripts\python.exe .\baldi_route.py --execute
set "RESULT=%ERRORLEVEL%"
echo.
echo Route controller exited with code %RESULT%.
pause
exit /b %RESULT%

:fail
echo.
echo Setup failed. Read the message above, correct the issue, then run this file again.
pause
exit /b 1
