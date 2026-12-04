#!/data/data/com.termux/files/usr/bin/bash
# =====================================================================
#  Segretario Android - installazione
#  Trasforma un vecchio telefono Android in un assistente Claude sempre
#  acceso, che si comanda da Telegram.
#  Da lanciare in Termux (installato da F-Droid o GitHub, NON dal Play Store):
#     bash installa.sh
#  Modalità senza domande (la usa Claude quando installa dal computer):
#     CHAT_ID=<id telegram> SALTA_ACCESSO=1 bash installa.sh
#     (il token lo inserisce l'utente con strumenti/imposta-token.*, il login a Claude
#      e l'avvio li fa Claude: vedi CLAUDE.md nella cartella del progetto)
# =====================================================================
set -e
QUI="$(cd "$(dirname "$0")" && pwd)"
R=$PREFIX/var/lib/proot-distro/containers/debian/rootfs
verde() { printf '\n\033[1;32m== %s\033[0m\n' "$*"; }
giallo() { printf '\033[1;33m%s\033[0m\n' "$*"; }

verde "1/7  Pacchetti di Termux"
yes | pkg update -y
yes | pkg install -y proot-distro tmux cronie termux-api termux-services openssh python jq curl
command -v termux-battery-status >/dev/null || giallo "Ricorda di installare anche l'app Termux:API (stessa fonte di Termux)."

verde "2/7  Debian (un piccolo Linux dentro Termux)"
[ -d "$R/root" ] || proot-distro install debian

verde "3/7  Claude Code, Bun e browser dentro la Debian"
proot-distro login debian --shared-tmp -- bash -c '
set -e
export DEBIAN_FRONTEND=noninteractive
apt-get update -q
apt-get install -y -q --no-install-recommends curl git unzip ca-certificates procps python3 python3-requests python3-bs4 chromium fonts-dejavu-core
command -v bun >/dev/null || [ -x ~/.bun/bin/bun ] || curl -fsSL https://bun.sh/install | bash
[ -x ~/.local/bin/claude ] || curl -fsSL https://claude.ai/install.sh | bash
grep -q ".local/bin" ~/.bashrc || echo "export PATH=\$HOME/.local/bin:\$HOME/.bun/bin:\$PATH" >> ~/.bashrc
export PATH=$HOME/.local/bin:$HOME/.bun/bin:$PATH
claude plugin marketplace add anthropics/claude-plugins-official || true
claude plugin install telegram@claude-plugins-official --scope user
'

verde "4/7  Il tuo bot Telegram"
[ -z "$SALTA_ACCESSO" ] && echo "Serve un bot tuo: su Telegram scrivi a @BotFather, comando /newbot, e copia il token."
[ -z "$SALTA_ACCESSO" ] && echo "Serve anche il tuo ID numerico Telegram: scrivi a @userinfobot e copia il numero \"Id\"."
mkdir -p $R/root/.claude/channels/telegram
if [ -z "$SALTA_ACCESSO" ] && [ ! -s $R/root/.claude/channels/telegram/.env ]; then
  read -r -s -p "Incolla il token del bot (non si vede mentre scrivi): " TOKEN; echo
  printf 'TELEGRAM_BOT_TOKEN=%s\n' "$TOKEN" > $R/root/.claude/channels/telegram/.env
  unset TOKEN
fi
[ -f $R/root/.claude/channels/telegram/.env ] && chmod 600 $R/root/.claude/channels/telegram/.env
if [ ! -f ~/.segretario.conf ]; then
  ID="$CHAT_ID"; [ -z "$ID" ] && read -r -p "Il tuo ID numerico Telegram: " ID
  printf 'CHAT_ID=%s\nTERMUX_USER=%s\nPING_HOST=1.1.1.1\nMODELLO_CHAT=claude-sonnet-5-5\n' "$ID" "$(id -un)" > ~/.segretario.conf
fi
. ~/.segretario.conf
# solo tu puoi parlare col bot
printf '{"dmPolicy":"allowlist","allowFrom":["%s"],"groups":{},"pending":{}}\n' "$CHAT_ID" > $R/root/.claude/channels/telegram/access.json

verde "5/7  Script, istruzioni del bot e protezioni"
mkdir -p $R/root/bin $R/root/segretario $R/root/automazioni ~/.termux/boot
for f in "$QUI"/debian/bin/*; do sed 's/\r$//' "$f" > $R/root/bin/$(basename "$f"); chmod +x $R/root/bin/$(basename "$f"); done
[ -f $R/root/segretario/CLAUDE.md ] || sed 's/\r$//' "$QUI/debian/segretario/CLAUDE.md" > $R/root/segretario/CLAUDE.md
[ -f $R/root/segretario/MEMORIA.md ] || sed 's/\r$//' "$QUI/debian/segretario/MEMORIA.md" > $R/root/segretario/MEMORIA.md
cp -rn "$QUI"/debian/automazioni/* $R/root/automazioni/
for f in avvia-bot.sh pulisci-bot.sh guardiano.sh; do sed 's/\r$//' "$QUI/termux/$f" > ~/$f; chmod +x ~/$f; done
sed 's/\r$//' "$QUI/termux/01-avvio" > ~/.termux/boot/01-avvio; chmod +x ~/.termux/boot/01-avvio
sed 's/\r$//' "$QUI/strumenti/diagnosi.py" > ~/diagnosi.py
# Claude non può leggere il token (lo usano solo gli script)
S=$R/root/.claude/settings.json; [ -f $S ] || echo '{}' > $S
jq '.permissions.deny = ((.permissions.deny // []) + ["Read(/root/.claude/channels/telegram/.env)"] | unique)' $S > $S.tmp && mv $S.tmp $S
# riavvio notturno alle 4 (sessione fresca e veloce)
F=$PREFIX/var/spool/cron/$(id -un); touch $F; chmod 600 $F
grep -q riavvio-notturno $F || echo "0 4 * * * pkill -f '^claude --channels' # riavvio-notturno" >> $F

if [ -n "$SALTA_ACCESSO" ]; then
  verde "Installazione dei file completata."
  echo "Restano: token del bot, login a Claude e avvio (passi 7-9 di CLAUDE.md)."
  exit 0
fi
verde "6/7  Accesso a Claude (una volta sola)"
echo "Ora si apre Claude: fai l'accesso col tuo account (serve un abbonamento Claude, es. Pro),"
echo "conferma che ti fidi della cartella, poi scrivi /exit per tornare qui."
read -r -p "Premi Invio per continuare..." _
proot-distro login debian --shared-tmp -- bash -lc 'cd /root/segretario && claude' || true

verde "7/7  Avvio"
sshd || true
crond || true
~/avvia-bot.sh
(nohup ~/guardiano.sh >/dev/null 2>&1 &)
echo
echo "Fatto! Scrivi qualcosa al tuo bot su Telegram: tra qualche secondo ti risponde."
echo "Consigli finali:"
echo " - Apri una volta l'app Termux:Boot (così parte tutto da solo all'accensione)."
echo " - Impostazioni Android > App > Termux: batteria 'Senza restrizioni'."
echo " - Modulo WhatsApp (facoltativo): leggi moduli/whatsapp/LEGGIMI.md"
echo " - Guida completa: README.md"
