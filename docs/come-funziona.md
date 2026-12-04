# Come funziona

## I pezzi
| Pezzo | Dove | A cosa serve |
|---|---|---|
| **Termux** | app Android | Il terminale Linux su cui gira tutto |
| **Termux:Boot** | app Android | Esegue `~/.termux/boot/01-avvio` all'accensione |
| **Termux:API** | app Android | Batteria, Wi-Fi, notifiche dal terminale |
| **Debian** (proot-distro) | dentro Termux | Un Linux completo dove gira Claude Code |
| **Claude Code** + plugin `telegram` | Debian, `/root/segretario` | La chat: riceve i messaggi Telegram e risponde |
| **crond** | Termux | Lancia le automazioni agli orari stabiliti |
| **guardiano.sh** | Termux | Ogni 2 minuti ripara bot, server Telegram, SSH, cron e Wi-Fi |
| **Chromium headless** | Debian | Il browser, usato tramite `/root/bin/leggi-pagina.sh` |

## La chat
`~/avvia-bot.sh` apre una sessione **tmux** chiamata `bot` con un ciclo infinito. A ogni giro:
1. pulisce eventuali server Telegram rimasti orfani (`pulisci-bot.sh`);
2. avvia `claude --channels plugin:telegram@claude-plugins-official`;
3. se Claude si chiude, riparte dopo 30 secondi.

Ogni notte alle 4 un'operazione di cron chiude Claude, che riparte con una sessione "fresca" e veloce. Le cose da ricordare stanno in `/root/segretario/MEMORIA.md`. Le istruzioni del bot sono in `/root/segretario/CLAUDE.md`.

Per guardare il bot in diretta: `tmux attach -t bot` (esci con Ctrl+B, poi D).

## Le automazioni
- Una cartella per automazione: `/root/automazioni/<nome>/prompt.md`.
- `esegui-automazione.sh <nome>` la esegue con `claude -p` (modalità non interattiva, timeout 15 minuti) e scrive il risultato in `esecuzioni.log`.
- File facoltativi:
  - `modello`: quale modello usare;
  - `condizione`: uno script che decide se quella volta serve davvero chiamare Claude. Utile per non consumare il piano a vuoto.
- Gli orari si gestiscono con `cron.sh list | add | remove`, dentro la Debian.
- Per avvisarti, l'automazione scrive `messaggio-telegram.txt` e lo manda con `invia-telegram.sh`. Lo script chiama direttamente la Bot API, senza passare dal plugin.

## Il browser
`leggi-pagina.sh URL [foto.png]` avvia Chromium invisibile e aspetta che il JavaScript della pagina finisca. Poi stampa il testo e, se lo chiedi, salva uno screenshot. Si chiude da solo entro 90 secondi, quindi non occupa RAM quando non serve.

## Accesso dal PC (facoltativo)
In Termux:
1. Niente password: meglio una chiave. Sul PC: `ssh-keygen -t ed25519 -f chiave_telefono`.
2. Copia il contenuto di `chiave_telefono.pub` in `~/.ssh/authorized_keys` sul telefono.
3. Dal PC: `ssh -i chiave_telefono -p 8022 IP-DEL-TELEFONO`.
