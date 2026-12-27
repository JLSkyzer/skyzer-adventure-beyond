# Lance le client d'essai du pack sur cette machine depuis SSH : une session SSH n'a pas de bureau, la fenêtre s'ouvre donc
# par une tâche planifiée dans la session ouverte. Rend la main quand le jeu s'arrête, avec son code.
# Usage : powershell -File tools\pack\client-distant.ps1 <dossier client> <arguments de lancer-client.js…>
$ErrorActionPreference = 'Stop'
$projet = Split-Path (Split-Path $PSScriptRoot)
$nom = 'skyzer-client-essai'
$travail = Join-Path $projet 'build\client-distant'
New-Item -ItemType Directory -Force $travail | Out-Null
$fin = Join-Path $travail 'fin.txt'; $journal = Join-Path $travail 'sortie.txt'; $cmd = Join-Path $travail 'lance.cmd'
Remove-Item $fin, $journal -ErrorAction SilentlyContinue
$suite = ($args | ForEach-Object { '"' + $_ + '"' }) -join ' '
$install = if ($env:MC_INSTALL) { $env:MC_INSTALL } else { 'C:\srv\projet\skyzer-pack-test\install' }
Set-Content -Encoding ascii $cmd @(
    '@echo off', "cd /d `"$projet`"", "set `"MC_INSTALL=$install`"",
    "node tools\pack\lancer-client.js $suite > `"$journal`" 2>&1", "echo %errorlevel%> `"$fin`"")
$qui = (Get-CimInstance Win32_ComputerSystem).UserName
if (-not $qui) { throw 'Aucune session ouverte sur cette machine.' }
Unregister-ScheduledTask $nom -Confirm:$false -ErrorAction SilentlyContinue
$reglages = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -ExecutionTimeLimit (New-TimeSpan -Hours 1)
Register-ScheduledTask $nom -Action (New-ScheduledTaskAction -Execute $cmd) -Settings $reglages `
    -Principal (New-ScheduledTaskPrincipal -UserId $qui -LogonType Interactive) | Out-Null
try {
    Start-ScheduledTask $nom
    $limite = (Get-Date).AddMinutes(40)
    while (-not (Test-Path $fin)) {
        if ((Get-Date) -gt $limite) { Stop-ScheduledTask $nom; throw 'Le client tourne depuis 40 minutes : abandon.' }
        Start-Sleep 3
    }
    Start-Sleep 1
    $code = [int](Get-Content $fin)
} finally {
    Unregister-ScheduledTask $nom -Confirm:$false -ErrorAction SilentlyContinue
}
Get-Content $journal -Tail 5
exit $code
