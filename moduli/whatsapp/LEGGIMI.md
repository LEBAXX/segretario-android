# Modulo WhatsApp (facoltativo)

Collega il telefono al tuo WhatsApp come **dispositivo collegato**, come fa WhatsApp Web, e salva i messaggi **solo delle chat che scegli tu**. Il Segretario li può leggere, per esempio per aggiornare il calendario quando qualcuno sposta un appuntamento, e ti avvisa su Telegram.

## ⚠️ Prima di usarlo
- Usa una libreria **non ufficiale** ([Baileys](https://github.com/WhiskeySockets/Baileys)), quindi va contro i termini di servizio di WhatsApp. In sola lettura il rischio è basso, ma **WhatsApp potrebbe bloccare il tuo numero**. Lo usi a tuo rischio.
- Le chat delle altre persone sono dati personali: tieni d'occhio solo chat per cui ha senso farlo.

## Cosa fa e cosa NON fa
- ✅ Salva solo le chat elencate in `chat.json`. Tutti gli altri messaggi vengono scartati subito, senza salvarli.
- ✅ **Non può inviare messaggi**: la funzione è disattivata nel codice.
- ✅ Niente spunte blu e non risulta "online", quindi le notifiche continuano ad arrivarti sul telefono principale.
- ✅ Lo stacchi quando vuoi: WhatsApp → Impostazioni → Dispositivi collegati → Disconnetti.

## Installazione (in Termux)
```bash
pkg install -y nodejs-lts git
mkdir -p ~/whatsapp && cp ascolta.mjs ~/whatsapp/ && cp chat.esempio.json ~/whatsapp/chat.json
cd ~/whatsapp && npm init -y >/dev/null && npm install baileys qrcode pino
cp avvia-whatsapp.sh mostra-qr.sh ~/ && chmod +x ~/avvia-whatsapp.sh ~/mostra-qr.sh
```
1. Modifica `~/whatsapp/chat.json`: in `nomeRubrica` scrivi il nome **esatto** del contatto come lo hai salvato in rubrica.
2. Avvia con `~/avvia-whatsapp.sh collega` e pubblica il QR con `~/mostra-qr.sh`.
3. Dal PC apri `http://IP-DEL-TELEFONO:8099` e inquadra il QR col telefono principale: *Dispositivi collegati → Collega un dispositivo*. La pagina si chiude da sola dopo 10 minuti.
4. Fatto. I messaggi finiscono in `~/whatsapp/messaggi/*.jsonl`, lo stato in `~/whatsapp/stato.json`. Il guardiano lo riavvia se si ferma.

Per proteggere la sessione, aggiungi `Read(/data/data/com.termux/files/home/whatsapp/sessione/**)` ai divieti in `/root/.claude/settings.json` della Debian.

Poi crea un'automazione che legge `~/whatsapp/messaggi/` (vedi il README principale). Con un file `condizione` puoi farla partire solo quando arrivano messaggi nuovi.
