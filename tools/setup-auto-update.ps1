# Heartstrings: авто-обновление мода в папке mods.
# Один раз выполни в PowerShell — и jar будет обновляться каждые 15 минут сам.
$mc = Join-Path $env:APPDATA '.minecraft'
if (-not (Test-Path (Join-Path $mc 'mods'))) {
    $mc = Read-Host 'Папка .minecraft не найдена. Введи путь к папке Minecraft (без \mods), например C:\Users\Ivan\AppData\Roaming\.minecraft'
}
$mods = Join-Path $mc 'mods'
New-Item -ItemType Directory -Force -Path $mods | Out-Null
$jar = Join-Path $mods 'heartstrings.jar'
$url = 'https://github.com/ttretijakkaunt-beep/bot/releases/latest/download/heartstrings.jar'
# Сразу положить свежий jar...
Invoke-WebRequest -UseBasicParsing $url -OutFile $jar
# ...и поставить задачу: качать последнюю сборку каждые 15 минут
# (если игра запущена и файл занят — просто промахнётся и попробует дальше).
$act = "powershell.exe -NoProfile -WindowStyle Hidden -Command `"try { Invoke-WebRequest -UseBasicParsing '$url' -OutFile '$jar' } catch {}`""
schtasks /create /f /tn HeartstringsModUpdate /sc minute /mo 15 /tr $act
Write-Host "Готово! Мод лежит здесь: $jar" -ForegroundColor Green
Write-Host "Обновляется автоматически каждые 15 минут. Больше ничего делать не надо."
