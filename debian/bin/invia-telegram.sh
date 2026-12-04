#!/bin/bash
# Manda un messaggio al proprietario del bot (Bot API sendMessage), senza disturbare il plugin.
# Uso: invia-telegram.sh "testo"   oppure   invia-telegram.sh -f file.txt
# Il token si legge da solo dal file .env: non stamparlo mai.
set -a; . /root/.claude/channels/telegram/.env; . /data/data/com.termux/files/home/.segretario.conf; set +a
if [ "$1" = "-f" ]; then TESTO=$(cat "$2"); else TESTO="$*"; fi
[ -z "$TESTO" ] && { echo "niente da inviare"; exit 1; }
R=$(curl -s -m 20 "https://api.telegram.org/bot${TELEGRAM_BOT_TOKEN}/sendMessage" \
     --data-urlencode "chat_id=$CHAT_ID" --data-urlencode "text=$TESTO")
echo "$R" | grep -q '"ok":true' && echo "inviato" || { echo "ERRORE invio Telegram"; exit 1; }
