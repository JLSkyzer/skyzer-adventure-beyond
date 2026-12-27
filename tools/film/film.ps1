# Film de preuve d'un jalon : serveur dédié (runServer) + client automate (runClientFilm), puis montage MP4.
#   powershell -File tools/film/film.ps1 -Jalon m0a
# Prérequis : avoir pris le verrou Minecraft (docs/LANCER.md). Le script ne touche pas au verrou.
# Résultat : videos/<jalon>.mp4 et run-film/film-<jalon>/termine.json (bilan : images, échec).
param(
    [Parameter(Mandatory = $true)][string]$Jalon,
    [int]$AttenteServeurSec = 420,
    [int]$AttenteClientSec = 900,
    [string]$Pseudo = 'Dev',
    [string]$SceauToml = '',
    [string[]]$ArgsGradle = @(),
    [switch]$Grand,
    [string]$Monde = '',
    [switch]$Garder
)
$ErrorActionPreference = 'Stop'
$largeur = 1280; $hauteur = 720; $suffixe = ''
if ($Grand) { $ArgsGradle += @('-PfilmW=1920', '-PfilmH=1016'); $largeur = 1920; $hauteur = 1080; $suffixe = '-grand' }
$racine = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Set-Location $racine
$serveur = Join-Path $racine 'run-server'
if (-not $Monde) { $Monde = $Jalon }
$monde = "film-$Monde"
New-Item -ItemType Directory -Force $serveur | Out-Null

# Le script n'arrête que les processus qu'il a lui-même lancés, désignés par leur numéro : ceux qui descendent
# de son serveur ou de son client. Un reste d'un lancement précédent fait refuser le film, sans rien arrêter.
$restes = @(Get-CimInstance Win32_Process | Where-Object { $_.Name -match 'java' -and $_.CommandLine -like "*$racine*" })
if ($restes.Count -gt 0) {
    Write-Host "[film] ÉCHEC : des JVM de ce projet tournent déjà (pid $(($restes | ForEach-Object { $_.ProcessId }) -join ', ')) ; rien n'est arrêté"
    exit 4
}
$lances = @{}
function Add-Lances([int]$id) {
    $tous = @(Get-CimInstance Win32_Process)
    $file = New-Object System.Collections.Queue
    $tous | Where-Object { $_.ProcessId -eq $id } | ForEach-Object { $file.Enqueue($_) }
    while ($file.Count -gt 0) {
        $parent = $file.Dequeue()
        $lances[[int]$parent.ProcessId] = $parent.CreationDate
        # La date de création écarte un processus étranger qui hériterait d'un numéro de parent réutilisé.
        $tous | Where-Object { $_.ParentProcessId -eq $parent.ProcessId -and $_.CreationDate -ge $parent.CreationDate } |
            ForEach-Object { $file.Enqueue($_) }
    }
}
function Stop-Lances([int[]]$ids) {
    foreach ($id in $ids) {
        $p = Get-CimInstance Win32_Process -Filter "ProcessId=$id"
        if ($p -and $p.CreationDate -eq $lances[$id]) { Stop-Process -Id $id -Force -ErrorAction SilentlyContinue }
    }
}

function UuidHorsLigne([string]$nom) {
    $md5 = [System.Security.Cryptography.MD5]::Create()
    $h = $md5.ComputeHash([System.Text.Encoding]::UTF8.GetBytes("OfflinePlayer:$nom"))
    $h[6] = ($h[6] -band 0x0f) -bor 0x30
    $h[8] = ($h[8] -band 0x3f) -bor 0x80
    $hex = ($h | ForEach-Object { $_.ToString('x2') }) -join ''
    return "$($hex.Substring(0,8))-$($hex.Substring(8,4))-$($hex.Substring(12,4))-$($hex.Substring(16,4))-$($hex.Substring(20,12))"
}

# 1. Préparer le serveur : EULA, propriétés (hors ligne, monde plat neuf), opérateur du pseudo.
Set-Content -Encoding ASCII (Join-Path $serveur 'eula.txt') 'eula=true'
$props = [ordered]@{
    'online-mode' = 'false'; 'level-name' = $monde; 'level-type' = 'minecraft\:flat'; 'spawn-protection' = '0'
    'difficulty' = 'peaceful'; 'spawn-monsters' = 'false'; 'spawn-animals' = 'false'; 'gamemode' = 'survival'
    'force-gamemode' = 'true'; 'motd' = "Skyzer Beyond film $Jalon"; 'enable-command-block' = 'false'
    'view-distance' = '8'; 'simulation-distance' = '6'
}
# lot6 (M13, M15) : les Gardiens ne s'éveillent ni ne blessent en Paisible.
if ($Jalon -eq 'lot6') { $props['difficulty'] = 'normal'; $props['allow-flight'] = 'true' }   # combat contre un Gardien volant
# lot7 à lot9 (M14, M16, M17) : les créatures posées ne doivent pas disparaître ; lot7 se joue en monde normal.
if ($Jalon -in 'lot7', 'lot8', 'lot9') { $props['difficulty'] = 'normal'; $props['spawn-animals'] = 'true'; $props['spawn-monsters'] = 'true' }
$props['level-seed'] = ''
if ($Jalon -eq 'lot9') { $props['view-distance'] = '12' }
if ($Jalon -eq 'lot7') { $props['level-type'] = 'minecraft\:normal'; $props['level-seed'] = '20261210'; $props['view-distance'] = '10' }
# lot10 (M18 à M20) : maisons et Domaines dans un vrai paysage, sans créature.
if ($Jalon -eq 'lot10') { $props['level-type'] = 'minecraft\:normal'; $props['level-seed'] = '20261226'; $props['view-distance'] = '12'; $props['spawn-animals'] = 'true' }
$pf = Join-Path $serveur 'server.properties'
$lignes = @()
if (Test-Path $pf) { $lignes = Get-Content $pf | Where-Object { $k = ($_ -split '=', 2)[0]; -not $props.Contains($k) } }
foreach ($k in $props.Keys) { $lignes += "$k=$($props[$k])" }
Set-Content -Encoding ASCII $pf $lignes
$ops = "[{`"uuid`":`"$(UuidHorsLigne $Pseudo)`",`"name`":`"$Pseudo`",`"level`":4,`"bypassesPlayerLimit`":false}]"
[System.IO.File]::WriteAllText((Join-Path $serveur 'ops.json'), $ops)
# Config d'accueil et de Comptoir repartie des défauts à chaque film (le scénario la modifie, et d'anciennes copies traînent).
foreach ($d in 'accueil', 'shop', 'chronicles', 'contracts', 'codex', 'codex_loot.json', 'daily_rewards.json', 'city', 'titles') { $p = Join-Path $serveur "config\skyzer_beyond\$d"; if ((Test-Path $p) -and -not $Garder) { Remove-Item -Recurse -Force $p } }
# Contenu de monde (coupé par défaut) : activé pour le seul film lot6, retiré à chaque autre film et après lui.
$mondeToml = Join-Path $serveur 'config\skyzer_beyond-world.toml'
if ((Test-Path $mondeToml) -and -not $Garder) { Remove-Item -Force $mondeToml }
# Interrupteurs de contenu (config COMMON) propres à chaque film.
$contenus = @{ lot6 = 'ruins', 'sapGeodes', 'guardians', 'fusion'; lot7 = 'ruins', 'sapGeodes', 'guardians', 'fauna'; lot8 = @('space'); lot9 = 'space', 'city' }
if ($contenus.ContainsKey($Jalon)) {
    New-Item -ItemType Directory -Force (Split-Path $mondeToml) | Out-Null
    $texte = ($contenus[$Jalon] | ForEach-Object { $cle = if ($_ -in 'ruins', 'sapGeodes') { 'generate' } else { 'enabled' }; "[$_]`n`t$cle = true" }) -join "`n"
    Set-Content -Encoding ASCII $mondeToml $texte
}
$mondeDossier = Join-Path $serveur $monde
if ((Test-Path $mondeDossier) -and -not $Garder) { Remove-Item -Recurse -Force $mondeDossier }
# Le Sceau demande un mot de passe à tout client : les films des autres jalons le coupent, ceux du Sceau le règlent.
$cfg = Join-Path $mondeDossier 'serverconfig'
New-Item -ItemType Directory -Force $cfg | Out-Null
if ($Jalon -like 'm1*') {
    $toml = if ($SceauToml) { $SceauToml } elseif ($Jalon -eq 'm1b') { "[sceau]`n`tsessionHours = 0`n`tlockMinutes = [1, 5, 30]" } else { '' }
} elseif ($Jalon -like 'm4*') { $toml = "[sceau]`n`tenabled = false`n[messenger]`n`tspeedBlocksPerSecond = 8.0`n`tmaxLegSeconds = 60`ninterDimExtraSeconds = 8" }
else { $toml = "[sceau]`n`tenabled = false" }
if ($Jalon -eq 'lot9') { $toml += "`n[city]`n[city.frost_storm]`n`twarning_ticks = 100`n`tduration_ticks = 500" }
if ($Jalon -eq 'lot7') { $toml += "`n[fauna]`n`tbrass_beetle_shedTicks = 100" }
if ($Jalon -eq 'lot8') { $toml += "`n[space]`n[space.meteor_shower]`n`twarning_ticks = 100`n`tmeteors_per_minute = 40`n`tradius = 24" }
Set-Content -Encoding ASCII (Join-Path $cfg 'skyzer_beyond-server.toml') $toml
$logServeur = Join-Path $racine "run-film-serveur-$Jalon.log"
$logClient = Join-Path $racine "run-film-client-$Jalon.log"

# L'entrée standard du processus commence par un BOM : le serveur lirait « ﻿stop ». On écrit les octets nous-mêmes.
function Arreter { $b = [System.Text.Encoding]::ASCII.GetBytes("`nstop`n"); $srv.StandardInput.BaseStream.Write($b, 0, $b.Length); $srv.StandardInput.BaseStream.Flush() }

# 2. Serveur dédié, entrée standard ouverte pour le « stop » final.
$psi = New-Object System.Diagnostics.ProcessStartInfo
$psi.FileName = "cmd.exe"
$psi.Arguments = "/c `"`"$racine\gradlew.bat`" runServer -Pfilm=$Jalon $($ArgsGradle -join ' ') > `"$logServeur`" 2>&1`""
$psi.WorkingDirectory = $racine
$psi.RedirectStandardInput = $true
$psi.UseShellExecute = $false
$srv = [System.Diagnostics.Process]::Start($psi)
Write-Host "[film] serveur lancé (pid cmd $($srv.Id)), attente de « Done »"
$debut = Get-Date
$pret = $false
while (((Get-Date) - $debut).TotalSeconds -lt $AttenteServeurSec) {
    Start-Sleep -Seconds 3
    if ($srv.HasExited) { break }
    Add-Lances $srv.Id
    if ((Test-Path $logServeur) -and (Select-String -Path $logServeur -Pattern 'Done \(' -Quiet)) { $pret = $true; break }
}
if (-not $pret) {
    Write-Host "[film] ÉCHEC : le serveur n'est pas prêt (voir $logServeur)"
    if (-not $srv.HasExited) { Add-Lances $srv.Id; Arreter; $srv.WaitForExit(60000) | Out-Null }
    Stop-Lances @($lances.Keys)
    exit 2
}
Write-Host "[film] serveur prêt"

# 3. Client automate. Les images et le bilan de la prise précédente partent d'abord : sinon un client bloqué
# laisse assembler l'ancien film.
$prise = Join-Path $racine "run-film\film-$Jalon"
if (Test-Path $prise) { Remove-Item -Recurse -Force $prise }
for ($essai = 1; $essai -le 3; $essai++) {
    $cli = Start-Process -FilePath 'cmd.exe' -ArgumentList "/c `"`"$racine\gradlew.bat`" runClientFilm -Pfilm=$Jalon -Ppseudo=$Pseudo $($ArgsGradle -join ' ') > `"$logClient`" 2>&1`"" `
        -WorkingDirectory $racine -PassThru -WindowStyle Minimized
    $depart = Get-Date
    while (-not $cli.WaitForExit(5000) -and ((Get-Date) - $depart).TotalSeconds -lt $AttenteClientSec) { Add-Lances $cli.Id }
    if (-not $cli.HasExited) {
        Write-Host "[film] ÉCHEC : le client n'a pas fini en $AttenteClientSec s (arrêt de ce lancement-ci seulement)"
        $garde = $lances.Clone(); $lances.Clear()
        Add-Lances $cli.Id
        Stop-Lances @($lances.Keys)
        foreach ($k in $garde.Keys) { $lances[$k] = $garde[$k] }
        break
    }
    # Blocage connu de la connexion au premier lancement (30 s sans réponse) : jusqu'à deux nouveaux passages.
    $b = Join-Path $racine ("run-film" + [char]92 + "film-$Jalon" + [char]92 + "termine.json")
    if ($essai -lt 3 -and (Test-Path $b) -and ((Get-Content $b -Raw) -match 'Failed to connect|Connexion au monde')) {
        Write-Host '[film] connexion bloquée : nouveau passage du client'
        Remove-Item $b -Force
        continue
    }
    break
}

# 4. Arrêt propre du serveur.
if (-not $srv.HasExited) {
    Add-Lances $srv.Id
    Arreter
    if (-not $srv.WaitForExit(120000)) { Write-Host '[film] le serveur ne s''arrête pas : voir le log'; }
}

# Rien de ce que ce film a lancé ne doit lui survivre (un serveur oublié garde le port 25565).
Start-Sleep -Seconds 3
Stop-Lances @($lances.Keys)
if ($contenus.ContainsKey($Jalon) -and (Test-Path $mondeToml)) { Remove-Item -Force $mondeToml }

# 5. Bilan et montage.
$bilan = Join-Path $racine "run-film\film-$Jalon\termine.json"
$frames = Join-Path $racine "run-film\film-$Jalon\frames"
if (-not (Test-Path $bilan)) { Write-Host "[film] ÉCHEC : pas de termine.json (voir $logClient)"; exit 3 }
Write-Host "[film] bilan : $(Get-Content $bilan -Raw)"
$enc = Join-Path $racine 'build\film\MfEncoder.exe'
if (-not (Test-Path $enc)) {
    $fw = 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319'
    $um = (Get-ChildItem 'C:\Program Files (x86)\Windows Kits\10\UnionMetadata' -Directory | Where-Object Name -match '^10\.' | Sort-Object Name | Select-Object -Last 1).FullName + '\Windows.winmd'
    New-Item -ItemType Directory -Force (Split-Path $enc) | Out-Null
    & "$fw\csc.exe" /nologo /out:$enc "/r:$fw\System.Runtime.WindowsRuntime.dll" "/r:$fw\System.Runtime.dll" "/r:$fw\System.Threading.Tasks.dll" "/r:$fw\System.IO.dll" "/r:$um" (Join-Path $PSScriptRoot 'MfEncoder.cs')
}
New-Item -ItemType Directory -Force (Join-Path $racine 'videos') | Out-Null
$mp4 = Join-Path $racine "videos\$Jalon$suffixe.mp4"
& $enc $frames $mp4 10 $largeur $hauteur 6000000
Write-Host "[film] vidéo : $mp4"
