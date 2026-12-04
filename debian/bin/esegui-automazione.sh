#!/bin/bash
# Esegue un'automazione: /root/automazioni/<nome>/prompt.md viene dato a Claude in modalità non interattiva.
# Uso (da cron di Termux): proot-distro login debian -- /root/bin/esegui-automazione.sh <nome>
export PATH=/root/.local/bin:/root/.bun/bin:/root/bin:$PATH
N="$1"; D=/root/automazioni/$N
[ -f "$D/prompt.md" ] || { echo "$(date '+%F %T') $N: prompt.md mancante" >> /root/automazioni/errori.log; exit 1; }
cd "$D"
# Il plugin Telegram va SPENTO nelle automazioni: altrimenti avvia un secondo server che "ruba" il bot
# (Telegram accetta un solo ascoltatore per token) e il bot resta sordo finché il guardiano non lo riavvia.
# file "condizione" opzionale: se esiste e risponde "no" (uscita diversa da 0) non serve chiamare Claude
if [ -x ./condizione ]; then ./condizione || exit 0; fi
MODELLO=$(cat modello 2>/dev/null || echo claude-opus-5-5)   # file "modello" opzionale nella cartella
echo "=== $(date '+%F %T') $MODELLO ===" >> esecuzioni.log
timeout 900 claude -p "$(cat prompt.md)" --model "$MODELLO" --permission-mode auto \
  --settings '{"enabledPlugins":{"telegram@claude-plugins-official":false}}' < /dev/null >> esecuzioni.log 2>&1 \
  || echo "$(date '+%F %T') $N: uscita con errore $?" >> /root/automazioni/errori.log
# tiene il log piccolo
[ "$(stat -c %s esecuzioni.log)" -gt 500000 ] && tail -c 100000 esecuzioni.log > e.tmp && mv e.tmp esecuzioni.log
