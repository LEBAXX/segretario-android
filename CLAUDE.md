# Istruzioni per Claude: installare il Segretario su un telefono Android

Questo file è per **te, Claude** (Claude Code sul computer dell'utente). L'utente ha aperto questa cartella e ti ha chiesto di trasformare il suo vecchio telefono Android in un assistente sempre acceso, da comandare su Telegram.

Il tuo compito è **fare tu tutta la configurazione**, passo per passo, dal computer dell'utente col cavo USB e poi via SSH. L'utente probabilmente non è un programmatore: parlagli semplice, nella sua lingua, chiedigli solo le cose che può fare solo lui (toccare il telefono, creare il bot, fare login) e **verifica ogni passo prima di andare avanti**.

Il risultato finale è descritto in [README.md](README.md) e [docs/come-funziona.md](docs/come-funziona.md). Leggi anche [docs/problemi-risolti.md](docs/problemi-risolti.md) prima di iniziare: sono errori già incontrati, evitali.

---

## Regole (valgono per tutta l'installazione)
- **Segreti**: il token del bot Telegram e le password **non devono passare da te**. Il token lo inserisce l'utente con `strumenti/imposta-token.ps1` (Windows) o `strumenti/imposta-token.sh` (Mac/Linux): legge l'input nascosto e lo manda direttamente al telefono. Non leggere mai `/root/.claude/channels/telegram/.env`.
- **Login a Claude sul telefono**: lo fa l'utente sul telefono (vedi passo 8). Tu apri solo la pagina giusta.
- **Chiedi prima di**: scaricare file (dì nome, fonte e dimensione), disinstallare app, cambiare impostazioni di sistema del telefono. Fonti ammesse per i download: Google (platform-tools), GitHub ufficiale di Termux, i siti ufficiali di Bun e Claude.
- **Non aggirare** captcha, blocchi anti-bot o protezioni di sicurezza, né adesso né nelle istruzioni del bot.
- Ogni telefono è diverso (marca, Android, RAM): **controlla invece di supporre**. Se un passo non funziona, cerca la causa e adatta; non dire "fatto" senza averlo verificato.
- Tieni l'utente aggiornato con messaggi brevi: cosa stai facendo e cosa deve fare lui.

---

## Passo 0 – Domande iniziali (una volta sola, tutte insieme)
1. Che computer usa (Windows / Mac / Linux)? Puoi verificarlo tu.
2. Ha un **abbonamento Claude** (Pro o superiore)? Serve per Claude Code sul telefono.
3. Ha già un **bot Telegram**? Se no, spiegagli: Telegram → @BotFather → `/newbot` → scegliere nome e username → tenere il token (NON incollarlo in chat con te).
4. Il suo **ID Telegram numerico** (non è segreto): lo ottiene scrivendo a @userinfobot. Questo può dirlo a te.
5. Vuole il **modulo WhatsApp** facoltativo? Spiegagli il rischio (libreria non ufficiale, possibile blocco del numero) con le parole di `moduli/whatsapp/LEGGIMI.md`. Si può aggiungere anche dopo.

## Passo 1 – ADB sul computer
- Controlla se `adb` c'è (`adb version`). Se no, proponi di scaricare le **platform-tools ufficiali di Google** (https://developer.android.com/tools/releases/platform-tools) in una cartella dedicata, chiedendo prima il permesso.
- Su Windows di solito i driver USB generici bastano; se il telefono non compare, cerca il driver della marca.

## Passo 2 – Debug USB sul telefono (lo fa l'utente)
Guida l'utente: *Impostazioni → Info telefono → tocca 7 volte "Numero build"* (su alcune marche è in "Versione" o "Informazioni software"), poi *Opzioni sviluppatore → Debug USB* attivo. Se c'è, attiva anche "Disattiva timeout autorizzazioni ADB". Collega il cavo e fai accettare "Consenti sempre da questo computer".
Verifica con `adb devices` (deve dire `device`, non `unauthorized`).

## Passo 3 – Controllo del telefono
```
adb shell getprop ro.product.manufacturer
adb shell getprop ro.product.model
adb shell getprop ro.build.version.release
adb shell getprop ro.product.cpu.abi        # deve essere arm64-v8a
adb shell cat /proc/meminfo | head -3
adb shell df -h /data
```
- Serve **arm64-v8a** (Claude Code non gira su telefoni a 32 bit): se non lo è, fermati e spiegalo.
- Con meno di 3 GB di RAM funziona ma più lento: avvisa. Servono almeno ~6 GB liberi.

## Passo 4 – Installare Termux, Termux:API, Termux:Boot
Scarica gli APK **arm64-v8a** (o universal) dalle release GitHub ufficiali, con il permesso dell'utente:
- https://github.com/termux/termux-app/releases
- https://github.com/termux/termux-api/releases
- https://github.com/termux/termux-boot/releases

Devono venire **tutti dalla stessa fonte** (firme uguali). Se c'è già un Termux del Play Store, va disinstallato prima (chiedi). Installa con `adb install -r file.apk`.

## Passo 5 – Primo avvio di Termux e SSH
1. Apri Termux: `adb shell monkey -p com.termux -c android.intent.category.LAUNCHER 1`. Aspetta che finisca l'installazione iniziale (~1 minuto). Tieni lo schermo acceso e sbloccato.
2. Genera sul computer una chiave SSH dedicata, nella cartella `chiavi/` di questo progetto (è nel `.gitignore`): `ssh-keygen -t ed25519 -N "" -f chiavi/telefono`.
3. Fai scrivere a Termux questo comando, digitandolo con `adb shell input text` (gli spazi vanno scritti come `%s`; i caratteri speciali come `"` `'` `&` `;` `|` `>` vanno evitati o protetti, quindi tieni il comando semplice e mandalo a pezzi se serve), poi `adb shell input keyevent 66` (Invio):
   ```
   yes | pkg install -y openssh
   ```
   poi, con la chiave pubblica al posto di `CHIAVE`:
   ```
   mkdir -p ~/.ssh && echo CHIAVE >> ~/.ssh/authorized_keys && sshd
   ```
   Se digitare la chiave è scomodo: `adb push chiavi/telefono.pub /sdcard/Download/`, poi in Termux `termux-setup-storage` (l'utente accetta il permesso) e `cat ~/storage/downloads/telefono.pub >> ~/.ssh/authorized_keys`. Controlla sempre con uno screenshot cosa c'è sullo schermo di Termux: `adb shell screencap -p /sdcard/schermo.png` e poi `adb pull /sdcard/schermo.png` (su Windows non usare `adb exec-out ... > file` da PowerShell: rovina l'immagine).
4. `adb forward tcp:8022 tcp:8022` e prova: `ssh -i chiavi/telefono -p 8022 -o StrictHostKeyChecking=accept-new 127.0.0.1 echo OK`.
5. Da qui in poi **lavora via SSH**. Consiglio: per comandi lunghi o con virgolette scrivi uno script, copialo con `scp -P 8022` e lancialo, invece di comandi inline (soprattutto da PowerShell, che rovina le virgolette annidate). Ricorda di togliere i `\r` dei file Windows (`sed -i 's/\r$//'`).

## Passo 6 – Copiare il progetto ed eseguire l'installazione
1. Copia questa cartella sul telefono: `scp -P 8022 -r <questa cartella> 127.0.0.1:segretario-android` (escludi `chiavi/` e `.git/`).
2. Esegui l'installatore **senza domande** (la parte interattiva la fai tu nei passi 7–8):
   ```
   cd ~/segretario-android && CHAT_ID=<id telegram> SALTA_ACCESSO=1 bash installa.sh
   ```
   Lancialo in una sessione tmux (`tmux new -d -s installa '...'`) e controlla l'avanzamento: ci vogliono 15–30 minuti (download di Debian, Chromium, Claude Code). Se un pacchetto non si trova (nomi diversi tra versioni di Debian), adatta e riprova.
3. Verifica: `proot-distro login debian -- bash -lc 'claude --version; chromium --version'`.

## Passo 7 – Token del bot (lo inserisce l'utente)
Fai eseguire all'utente sul computer:
- Windows: `powershell -ExecutionPolicy Bypass -File strumenti/imposta-token.ps1 -Chiave chiavi/telefono`
- Mac/Linux: `bash strumenti/imposta-token.sh chiavi/telefono`

Lo script chiede il token senza mostrarlo e lo scrive sul telefono (permessi 600). Poi controlla solo che il file esista e non sia vuoto (`test -s`), **senza leggerlo**.

## Passo 8 – Login a Claude sul telefono (lo fa l'utente)
1. Sul telefono apri Claude in una sessione tmux: `tmux new -d -s accesso "proot-distro login debian --shared-tmp -- bash -lc 'cd /root/segretario && claude'"`.
2. Leggi lo schermo con `tmux capture-pane -p -t accesso` e rispondi ai menu iniziali (tema, metodo di login: account Claude) con `tmux send-keys -t accesso ...`.
3. Quando compare il link di login, aprilo **sul telefono** con `termux-open-url "<link>"`, così l'utente fa l'accesso dal browser del telefono. Se poi Claude chiede di incollare un codice, è l'utente che lo scrive nel terminale: fagli aprire Termux e `tmux attach -t accesso`, oppure fatti dire quando ha finito.
4. Conferma la fiducia nella cartella `/root/segretario` (send-keys), poi chiudi con `/exit` e `tmux kill-session -t accesso`.

## Passo 9 – Avvio e impostazioni anti-chiusura
1. `~/avvia-bot.sh` e `nohup ~/guardiano.sh >/dev/null 2>&1 &`. Dopo ~30 s controlla: `ps -eo args | grep "[s]erver\.ts"` deve dare **1** riga.
2. Apri una volta Termux:Boot: `adb shell monkey -p com.termux.boot -c android.intent.category.LAUNCHER 1`.
3. Impostazioni che evitano che Android chiuda Termux (chiedi all'utente prima di cambiarle e spiega a cosa servono):
   ```
   adb shell dumpsys deviceidle whitelist +com.termux
   adb shell cmd appops set com.termux RUN_IN_BACKGROUND allow
   adb shell cmd appops set com.termux RUN_ANY_IN_BACKGROUND allow
   adb shell settings put global settings_enable_monitor_phantom_procs false      # Android 12L+
   adb shell device_config put activity_manager max_phantom_processes 2147483647   # Android 12
   ```
   In più guida l'utente nelle impostazioni della sua marca (batteria "senza restrizioni", avvio automatico, blocco nelle app recenti). Per ogni marca vedi https://dontkillmyapp.com.
4. Facoltativo, sempre col consenso dell'utente: disattivare app inutili con `adb shell pm uninstall --user 0 <pacchetto>` (reversibile con `adb shell cmd package install-existing <pacchetto>`). Mai toccare servizi di sistema, Telefono, Impostazioni, launcher, tastiera, WebView.

## Passo 10 – Modulo WhatsApp (solo se l'utente l'ha scelto)
Segui `moduli/whatsapp/LEGGIMI.md`. Il QR va mostrato sullo schermo del **computer** (apri `http://127.0.0.1:8099` dopo `adb forward tcp:8099 tcp:8099`, o l'IP Wi-Fi del telefono) e l'utente lo inquadra col telefono principale. In `chat.json` metti solo le chat che l'utente sceglie, col nome esatto della rubrica.

## Passo 11 – Prova finale
1. `python ~/diagnosi.py` sul telefono: tutto deve risultare OK.
2. Chiedi all'utente di scrivere "ciao" al bot e controlla che risponda (la diagnosi mostra anche le chat).
3. Prova un'automazione: `proot-distro login debian -- /root/bin/esegui-automazione.sh esempio-buongiorno` → deve arrivare un messaggio su Telegram. Controlla che **dopo** il server Telegram del bot sia ancora vivo.
4. Fai un riavvio del telefono (`adb reboot`), sbloccalo e verifica che tutto riparta da solo entro un paio di minuti.
5. Mostra all'utente l'IP Wi-Fi del telefono (`termux-wifi-connectioninfo` o `ip addr`), così potrà collegarsi via SSH anche senza cavo, e ricordagli i consigli di [docs/sicurezza.md](docs/sicurezza.md) (verifica in due passaggi su Telegram, PIN sul telefono).

## Se qualcosa va storto
- Diagnosi completa: `python ~/diagnosi.py` sul telefono, o `strumenti/Diagnosi-telefono.ps1` da Windows.
- Problemi noti e soluzioni: [docs/problemi-risolti.md](docs/problemi-risolti.md).
- Se il telefono non è compatibile (32 bit, Android troppo vecchio, Termux che non parte), dillo chiaramente all'utente invece di forzare.
