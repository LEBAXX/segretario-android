# Collega il pannello a Home Assistant. Telefono col cavo USB e pannello gia' installato.
# Uso: powershell -ExecutionPolicy Bypass -File collega-casa.ps1 -Adb percorso\adb.exe [-Indirizzo http://127.0.0.1:8123]
# La chiave si crea in Home Assistant: Profilo, Sicurezza, Token di accesso a lunga durata.
param([string]$Adb = 'adb', [string]$Indirizzo = 'http://127.0.0.1:8123')
$ErrorActionPreference = 'Stop'
$segreta = Read-Host 'Incolla la chiave di Home Assistant (non si vede)' -AsSecureString
$p = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($segreta)
try {
    $chiave = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($p).Trim()
    if ($chiave -notmatch '^[A-Za-z0-9_\-\.]{20,}$') { throw 'La chiave non sembra giusta: riprova.' }
    $OutputEncoding = [Text.Encoding]::ASCII
    # Passa dall'ingresso del comando, cosi' non resta scritta da nessuna parte sul PC.
    @{ url = $Indirizzo; chiave = $chiave } | ConvertTo-Json -Compress |
        & $Adb shell 'cat > /sdcard/Android/data/it.segretario.pannello/files/casa.json'
    if ($LASTEXITCODE) { throw 'Il telefono non ha accettato la chiave: controlla il cavo.' }
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($p)
    $chiave = $null
}
& $Adb shell am start -n it.segretario.pannello/.Pannello | Out-Null
Write-Host 'Fatto. Il pannello legge la chiave e cancella il file.'
