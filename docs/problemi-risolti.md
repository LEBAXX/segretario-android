# Problemi già risolti (lezioni imparate)

Errori incontrati davvero mettendo in piedi il progetto, e come sono stati risolti. Se modifichi gli script, tienili a mente.

### 1. Il bot diventa "sordo" ogni ora
**Causa:** ogni `claude -p` delle automazioni caricava anche il plugin Telegram. Il suo server, all'avvio, chiude il "vecchio" ascoltatore, perché Telegram ne accetta uno solo per bot. Risultato: il server del bot veniva ucciso e il bot non riceveva più messaggi.
**Soluzione:** `esegui-automazione.sh` avvia Claude con `--settings '{"enabledPlugins":{"telegram@claude-plugins-official":false}}'`. In più il guardiano controlla che il server Telegram sia vivo.

### 2. Due server Telegram insieme si rubano i messaggi
**Causa:** uccidendo solo `claude`, il suo server Telegram (`bun server.ts`) può restare vivo come processo orfano.
**Soluzione:** `pulisci-bot.sh` prima di ogni avvio. Per contarli: `ps -eo args | grep "[s]erver\.ts"`.

### 3. `pkill -f 'claude --channels'` uccide anche tmux
**Causa:** la riga di comando della sessione tmux contiene lo stesso testo.
**Soluzione:** usare sempre l'ancora `^`, cioè `pkill -f '^claude --channels'`.

### 4. Le automazioni non partono anche se sono nel crontab
**Causa:** dentro la Debian si è `root`, quindi `crontab -e` scrive il file `root`. Ma crond gira in Termux e legge solo il file dell'utente Termux (`u0_aNNN`).
**Soluzione:** `cron.sh` scrive direttamente `$PREFIX/var/spool/cron/<utente Termux>`.

### 5. `claude -p` si lamenta dello stdin
**Soluzione:** aggiungere `< /dev/null`.

### 6. Non togliere il Python di Termux
`proot-distro` è scritto in Python: senza, la Debian non si avvia più.

### 7. Android uccide Termux
- Impostazioni → App → Termux → Batteria: **Senza restrizioni**.
- `termux-wake-lock`, già incluso nell'avvio.
- Android 12 e successivi possono chiudere i processi "fantasma". Se il bot sparisce senza motivo, da PC con ADB: `adb shell settings put global settings_enable_monitor_phantom_procs false`.

### 8. Il QR di WhatsApp dà "controlla la connessione"
**Causa:** versione di WhatsApp Web troppo vecchia.
**Soluzione:** il modulo usa `fetchLatestWaWebVersion()` e un nome di browser standard.

### 9. Alcuni siti rifiutano la lettura delle pagine
La normale lettura delle pagine di Claude passa dai server di Anthropic, e alcuni siti la bloccano. Il browser del telefono apre le pagine dalla tua rete di casa. Se un sito mette comunque captcha o blocchi, il bot si ferma: non va aggirato.

### 10. Screenshot rovinati da Windows
Da PowerShell `adb exec-out screencap -p > file.png` produce un'immagine illeggibile, perché PowerShell converte i dati binari.
**Soluzione:** `adb shell screencap -p /sdcard/s.png` e poi `adb pull /sdcard/s.png`.

### 11. Comandi SSH con virgolette da PowerShell
PowerShell 5 rovina le virgolette annidate nei comandi passati a `ssh`.
**Soluzione:** scrivere uno script, copiarlo con `scp`, togliere i `\r` (`sed -i 's/\r$//'`) ed eseguirlo.
