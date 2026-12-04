#!/data/data/com.termux/files/usr/bin/bash
# Pubblica la pagina del QR sulla rete di casa per 10 minuti, poi si chiude da sola
pkill -f 'http.server 8099' 2>/dev/null
cd ~/whatsapp && mkdir -p qr && (timeout 600 python -m http.server 8099 --directory qr >/dev/null 2>&1 &)
