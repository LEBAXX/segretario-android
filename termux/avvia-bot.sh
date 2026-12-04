#!/data/data/com.termux/files/usr/bin/bash
# Avvia il Segretario (Claude Code + plugin Telegram) in una sessione tmux "bot".
# Per vederlo: tmux attach -t bot   (per uscire senza fermarlo: Ctrl+B poi D)
tmux has-session -t bot 2>/dev/null && exit 0
termux-wake-lock || true
[ -f ~/.segretario.conf ] && . ~/.segretario.conf
MODELLO=${MODELLO_CHAT:-claude-sonnet-5-5}
tmux new-session -d -s bot "while true; do
  ~/pulisci-bot.sh
  proot-distro login debian --shared-tmp -- bash -lc 'cd /root/segretario && claude --channels plugin:telegram@claude-plugins-official --model $MODELLO --permission-mode auto -n Segretario'
  echo \"\$(date) bot terminato, riparto tra 30 s\" >> ~/bot.log; sleep 30
done"
