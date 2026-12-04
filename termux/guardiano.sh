#!/data/data/com.termux/files/usr/bin/bash
# Guardiano leggero: ogni 2 minuti controlla bot Telegram, SSH, cron e Wi-Fi e li ripara.
PIDF=~/.guardiano.pid
if [ -f $PIDF ] && kill -0 "$(cat $PIDF)" 2>/dev/null; then exit 0; fi
echo $$ > $PIDF
termux-wake-lock || true
WIFI_KO=0
[ -f ~/.segretario.conf ] && . ~/.segretario.conf   # PING_HOST (es. il router di casa)
SRV_KO=0
log() { echo "$(date '+%F %T') $*" >> ~/guardiano.log; }
log "guardiano avviato"
while true; do
  tmux has-session -t bot 2>/dev/null || { log "bot fermo: riavvio"; ~/avvia-bot.sh; }
  [ -f ~/whatsapp/sessione/creds.json ] && ! tmux has-session -t whatsapp 2>/dev/null && { log "WhatsApp fermo: riavvio"; ~/avvia-whatsapp.sh; }
  # bot acceso ma senza server Telegram (non riceve messaggi): dopo 2 controlli lo riavvio
  if pgrep -f '^claude --channels' >/dev/null && ! pgrep -f 'bun server.ts' >/dev/null; then SRV_KO=$((SRV_KO + 1)); else SRV_KO=0; fi
  [ "$SRV_KO" -ge 2 ] && { log "server Telegram fermo: riavvio bot"; pkill -f '^claude --channels'; SRV_KO=0; }
  pgrep -x sshd  >/dev/null || { log "sshd fermo: riavvio"; sshd; }
  pgrep -x crond >/dev/null || { log "crond fermo: riavvio"; crond; }
  if ping -c 1 -W 3 "${PING_HOST:-1.1.1.1}" >/dev/null 2>&1; then WIFI_KO=0; else WIFI_KO=$((WIFI_KO + 1)); fi
  if [ "$WIFI_KO" -eq 3 ] || [ "$WIFI_KO" -eq 15 ]; then
    log "Wi-Fi non risponde: lo riavvio"; termux-wifi-enable false; sleep 5; termux-wifi-enable true
  fi
  [ -f ~/guardiano.log ] && [ "$(stat -c %s ~/guardiano.log)" -gt 1000000 ] && tail -c 200000 ~/guardiano.log > ~/g.tmp && mv ~/g.tmp ~/guardiano.log
  sleep 120
done
