# Heartstrings: авто-обновление мода в папке mods.
# Один раз выполни в PowerShell — мод будет обновляться каждые 15 минут.
$mc = Join-Path $env:APPDATA '.minecraft'
if (-not (Test-Path (Join-Path $mc 'mods'))) {
    $mc = Read-Host 'Папка .minecraft не найдена. Введи путь к папке Minecraft (без \mods)'
}
$mods = Join-Path $mc 'mods'
New-Item -ItemType Directory -Force -Path $mods | Out-Null
$jar = Join-Path $mods 'heartstrings.jar'
$ps1 = Join-Path $mods 'update-heartstrings.ps1'
$url = 'https://github.com/ttretijakkaunt-beep/bot/releases/latest/download/heartstrings.jar'
# Задача запускает готовый файл: в самой команде нет встроенных кавычек
# и фигурных скобок (schtasks на них падает), а -ExecutionPolicy Bypass
# разрешает запуск локального скрипта.
Set-Content -Path $ps1 -Value "try { Invoke-WebRequest -UseBasicParsing '$url' -OutFile '$jar' } catch {}" -Encoding UTF8
Invoke-WebRequest -UseBasicParsing $url -OutFile $jar
schtasks /create /f /tn HeartstringsModUpdate /sc minute /mo 15 /tr "powershell.exe -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File $ps1"
Get-Item $jar | Format-List Name, Length
Write-Host "Готово! Мод: $jar — обновляется каждые 15 минут." -ForegroundColor Green
