#!/bin/bash
# Legge una pagina web con Chromium "invisibile" (esegue anche il JavaScript) e stampa il testo.
# Uso: leggi-pagina.sh URL            -> testo della pagina
#      leggi-pagina.sh URL foto.png   -> salva anche uno screenshot
# Si chiude da solo (max 90 s) e non lascia processi accesi: usarlo solo quando serve (poca RAM).
URL="$1"; FOTO="$2"
[ -z "$URL" ] && { echo "Uso: leggi-pagina.sh URL [foto.png]"; exit 1; }
P=$(mktemp -d /tmp/chromium-XXXX)
OPZ="--headless=new --no-sandbox --disable-gpu --disable-dev-shm-usage --no-first-run --disable-extensions --mute-audio --user-data-dir=$P --virtual-time-budget=15000 --window-size=1280,2000"
timeout 90 chromium $OPZ --dump-dom "$URL" 2>/dev/null > "$P/pagina.html"
R=$?
[ -n "$FOTO" ] && timeout 90 chromium $OPZ --screenshot="$FOTO" "$URL" >/dev/null 2>&1 && echo "(screenshot salvato in $FOTO)"
python3 - "$P/pagina.html" <<'PY'
import sys, re
from bs4 import BeautifulSoup
h = open(sys.argv[1], encoding='utf8', errors='replace').read()
if not h.strip():
    print('ERRORE: pagina vuota o non caricata (sito irraggiungibile o che blocca i browser automatici).'); sys.exit(0)
s = BeautifulSoup(h, 'html.parser')
for t in s(['script', 'style', 'noscript', 'svg']): t.decompose()
titolo = s.title.get_text(strip=True) if s.title else ''
testo = re.sub(r'\n\s*\n+', '\n', s.get_text('\n'))
testo = '\n'.join(r.strip() for r in testo.splitlines() if r.strip())
print('TITOLO:', titolo)
print(testo[:15000] + ('\n…(tagliato)' if len(testo) > 15000 else ''))
PY
rm -rf "$P"
pkill -f "user-data-dir=$P" 2>/dev/null
exit 0
