# Inserisce il token del bot Telegram sul telefono SENZA mostrarlo e senza farlo passare da Claude.
# Uso (lo lancia l'utente): powershell -ExecutionPolicy Bypass -File strumenti\imposta-token.ps1 -Chiave chiavi\telefono [-Ip 127.0.0.1]
param([Parameter(Mandatory)][string]$Chiave, [string]$Ip = '127.0.0.1')
$OutputEncoding = New-Object Text.UTF8Encoding $false
Write-Host "Incolla il token del bot (da @BotFather). Non si vedra' mentre lo incolli, poi premi Invio." -ForegroundColor Cyan
$s = Read-Host -AsSecureString "Token"
$t = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($s))
if ($t -notmatch '^\d+:[A-Za-z0-9_-]{30,}$') { Write-Host "Non sembra un token valido (formato 123456:ABC...). Riprova." -ForegroundColor Red; exit 1 }
$dest = '$PREFIX/var/lib/proot-distro/containers/debian/rootfs/root/.claude/channels/telegram'
"TELEGRAM_BOT_TOKEN=$t`n" | & ssh -i $Chiave -p 8022 -o StrictHostKeyChecking=accept-new $Ip "mkdir -p $dest && umask 077 && cat > $dest/.env && chmod 600 $dest/.env && echo SALVATO"
$t = $null
if ($LASTEXITCODE -eq 0) { Write-Host "Token salvato sul telefono." -ForegroundColor Green } else { Write-Host "Errore: telefono non raggiungibile via SSH." -ForegroundColor Red }
