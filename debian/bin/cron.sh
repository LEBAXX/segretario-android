#!/bin/bash
# Gestisce gli orari delle automazioni nel crontab dell'utente Termux (crond gira in Termux, fuori dalla Debian).
# Uso: cron.sh list | cron.sh add "<min ora giorno mese settimana>" <nome> | cron.sh remove <nome>
# ATTENZIONE: dentro la Debian si è "root", ma crond legge solo il file dell'utente Termux (u0_aNNN).
T=/data/data/com.termux/files/usr
. /data/data/com.termux/files/home/.segretario.conf
F=$T/var/spool/cron/$TERMUX_USER
[ -f "$F" ] || { touch "$F"; chmod 600 "$F"; }
salva() { cat > "$F.tmp" && mv "$F.tmp" "$F" && chmod 600 "$F" && touch $T/var/spool/cron; }
case "$1" in
  list)   grep '# auto:' "$F" | sed "s|$T/bin/proot-distro login debian -- /root/bin/esegui-automazione.sh||" || echo "(nessuna)";;
  add)    [ -d "/root/automazioni/$3" ] || { echo "manca /root/automazioni/$3"; exit 1; }
          L="$2 $T/bin/proot-distro login debian -- /root/bin/esegui-automazione.sh $3 # auto:$3"
          { grep -v "# auto:$3\$" "$F"; echo "$L"; } | salva && echo "aggiunta: $2 $3";;
  remove) grep -v "# auto:$2\$" "$F" | salva && echo "rimossa: $2";;
  *)      echo "uso: cron.sh list | add \"0 8 * * *\" nome | remove nome";;
esac
