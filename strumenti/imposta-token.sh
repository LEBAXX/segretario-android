#!/bin/bash
# Inserisce il token del bot Telegram sul telefono SENZA mostrarlo e senza farlo passare da Claude.
# Uso (lo lancia l'utente): bash strumenti/imposta-token.sh chiavi/telefono [ip]
CHIAVE="$1"; IP="${2:-127.0.0.1}"
[ -z "$CHIAVE" ] && { echo "Uso: bash strumenti/imposta-token.sh chiavi/telefono [ip]"; exit 1; }
read -r -s -p "Incolla il token del bot (da @BotFather), poi Invio (non si vede): " T; echo
[[ "$T" =~ ^[0-9]+:[A-Za-z0-9_-]{30,}$ ]] || { echo "Non sembra un token valido (formato 123456:ABC...)."; exit 1; }
DEST='$PREFIX/var/lib/proot-distro/containers/debian/rootfs/root/.claude/channels/telegram'
printf 'TELEGRAM_BOT_TOKEN=%s\n' "$T" | ssh -i "$CHIAVE" -p 8022 -o StrictHostKeyChecking=accept-new "$IP" \
  "mkdir -p $DEST && umask 077 && cat > $DEST/.env && chmod 600 $DEST/.env && echo SALVATO" \
  && echo "Token salvato sul telefono." || echo "Errore: telefono non raggiungibile via SSH."
unset T
