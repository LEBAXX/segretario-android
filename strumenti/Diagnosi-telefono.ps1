# Diagnosi del Segretario dal PC Windows.
# Prova via Wi-Fi; se non va, usa il cavo USB (adb). Salva il rapporto nella cartella "diagnosi" accanto allo script.
# Uso: .\Diagnosi-telefono.ps1 -Ip 192.168.1.50 -Chiave C:\percorso\chiave_ssh [-Adb C:\percorso\adb.exe] [-Messaggi 30]
param(
    [Parameter(Mandatory)][string]$Ip,
    [Parameter(Mandatory)][string]$Chiave,
    [string]$Adb = 'adb',
    [int]$Messaggi = 30
)
$ErrorActionPreference = 'Continue'
[Console]::OutputEncoding = [Text.Encoding]::UTF8
$OutputEncoding = [Text.Encoding]::UTF8
New-Item -ItemType Directory -Force "$PSScriptRoot\diagnosi" | Out-Null
$out = "$PSScriptRoot\diagnosi\diagnosi-$(Get-Date -Format 'yyyy-MM-dd_HH-mm').txt"
$opz = @('-i', $Chiave, '-o', 'StrictHostKeyChecking=accept-new', '-o', "UserKnownHostsFile=$PSScriptRoot\known_hosts", '-o', 'BatchMode=yes', '-o', 'ConnectTimeout=8', '-p', '8022')

function Invoke-Diagnosi($hostName) {
    $r = & ssh @opz $hostName "python ~/diagnosi.py $Messaggi" 2>$null
    if ($LASTEXITCODE -eq 0 -and $r) { return ($r -join "`n") }
    return $null
}

$via = "Wi-Fi ($Ip)"
$rep = Invoke-Diagnosi $Ip
if (-not $rep -and (Get-Command $Adb -ErrorAction SilentlyContinue)) {
    $dev = (& $Adb devices) -match "`tdevice$"
    if ($dev) {
        $via = 'cavo USB'
        & $Adb forward tcp:8022 tcp:8022 | Out-Null
        $rep = Invoke-Diagnosi '127.0.0.1'
        if (-not $rep) {
            # Termux/SSH non risponde: informazioni base da Android
            $via = 'cavo USB (SSH NON risponde: Termux probabilmente fermo)'
            $rep = "SSH non risponde. Dati da Android:`n" +
                "--- processi Termux ---`n" + ((& $Adb shell 'ps -A | grep -i termux') -join "`n") +
                "`n--- batteria ---`n" + ((& $Adb shell 'dumpsys battery | grep -E \"level|status|powered|temperature\"') -join "`n") +
                "`n--- Wi-Fi ---`n" + ((& $Adb shell 'ip -4 addr show wlan0 | grep inet; ping -c1 -W3 8.8.8.8 | tail -2') -join "`n") +
                "`n--- uptime ---`n" + ((& $Adb shell uptime) -join "`n")
        }
    }
}
if (-not $rep) { $rep = "Telefono NON raggiungibile ne' via Wi-Fi ne' via cavo (cavo non collegato o debug USB non autorizzato)."; $via = 'nessuna' }
$testo = "Collegamento: $via`n$rep"
$testo | Out-File -Encoding utf8 $out
$testo
"`n(rapporto salvato in $out)"
