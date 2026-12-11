@echo off
setlocal
cd /d "%~dp0"

set "MODEL=qwen2.5vl:3b"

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

where ollama >nul 2>&1
if errorlevel 1 (
    echo Ollama not found. Install Ollama for Windows and start it first.
    goto :fail
)

ollama list >nul 2>&1
if errorlevel 1 (
    echo Ollama is not responding. Start the Ollama app, then run this file again.
    goto :fail
)

ollama list | findstr /I /C:"%MODEL%" >nul
if errorlevel 1 (
    echo Downloading %MODEL%...
    ollama pull %MODEL%
    if errorlevel 1 goto :fail
)

echo.
echo Start Baldi's Basics and leave it open. The agent will ask for PLAY.
echo During the 8-second countdown, minimize this window so the game is visible.
echo.
.venv\Scripts\python.exe .\baldi_agent.py --model %MODEL% --steps 200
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
