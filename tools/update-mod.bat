@echo off
chcp 65001 >nul
title Heartstrings - свежий мод в один клик
set "MC=%APPDATA%\.minecraft"
if not exist "%MC%" set /p "MC=Не нашёл .minecraft. Введи путь к папке Minecraft: "
if not exist "%MC%" set "MC=%APPDATA%\.minecraft"
set "MODS=%MC%\mods"
if not exist "%MODS%" mkdir "%MODS%"
echo Качаю свежий heartstrings.jar в %MODS% ...
curl -fL --retry 2 -o "%MODS%\heartstrings.jar" "https://github.com/ttretijakkaunt-beep/bot/releases/latest/download/heartstrings.jar"
if errorlevel 1 (
  echo ОШИБКА: не скачалось. Проверь интернет и запусти ещё раз.
) else (
  echo Готово! Можно запускать игру.
)
pause
