#!/data/data/com.termux/files/usr/bin/bash
# Chiude eventuali server Telegram rimasti orfani da un riavvio precedente del bot
# (due server insieme si rubano i messaggi). I modelli con ^ non toccano la sessione tmux.
pkill -f '^(/tmp/bun-node[^ ]*|/root/.bun/bin)/bun server.ts' 2>/dev/null
pkill -f '^bun run --cwd /root/.claude/plugins' 2>/dev/null
sleep 1
