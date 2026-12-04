#!/data/data/com.termux/files/usr/bin/bash
# Avvia l'ascoltatore WhatsApp (sola lettura) in tmux "whatsapp". Per vederlo: tmux attach -t whatsapp
# Parte solo se WhatsApp è collegato (per collegarlo di nuovo: ~/avvia-whatsapp.sh collega)
[ -f ~/whatsapp/sessione/creds.json ] || [ "$1" = collega ] || exit 0
tmux has-session -t whatsapp 2>/dev/null && exit 0
tmux new-session -d -s whatsapp "cd ~/whatsapp; while true; do
  node ascolta.mjs; c=\$?
  [ \$c = 3 ] && break
  sleep 5
done"
