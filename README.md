# 📱 Segretario Android

**Trasforma un vecchio telefono Android in un assistente personale con Claude, sempre acceso, che comandi da Telegram.**

*[English version](README.en.md)*

Quel telefono dimenticato in un cassetto ha ancora un processore, il Wi-Fi e la batteria: bastano per far girare **Claude Code** 24 ore su 24. Senza PC acceso, senza root, senza server a pagamento.

Gli scrivi su Telegram come a una persona. Lui risponde, cerca, legge pagine web, ricorda le tue preferenze e fa lavori da solo a orari fissi, poi ti avvisa sempre su Telegram.

---

## ✨ Cosa sa fare

- 💬 **Chat su Telegram**: fai domande, chiedigli ricerche e confronti, fagli leggere una pagina o creare un promemoria.
- ⏰ **Automazioni a orario**: descrivi in italiano cosa deve fare ("ogni mattina alle 8 mandami…"), lui crea la routine e la esegue da solo.
- 🌐 **Un vero browser**: dentro c'è Chromium "invisibile", che legge anche le pagine moderne fatte in JavaScript e scatta screenshot.
- 🧠 **Memoria**: annota preferenze e decisioni in un file, così le ricorda anche dopo il riavvio notturno.
- 🛟 **Si ripara da solo**: un "guardiano" controlla ogni 2 minuti bot, rete e servizi e riavvia quello che si blocca. All'accensione del telefono riparte tutto in automatico.
- 🔒 **Risponde solo a te**: il bot accetta messaggi solo dal tuo account Telegram.

### 🧩 Si può estendere quasi all'infinito
Il progetto è una base. C'è già un **modulo facoltativo per WhatsApp** (in [`moduli/whatsapp`](moduli/whatsapp/LEGGIMI.md)), e se ne possono aggiungere tanti altri.

Siccome il telefono ha un browser, **tutto quello che funziona in una pagina web può potenzialmente funzionare anche qui**. I limiti sono la RAM del telefono e le regole dei siti: niente aggiramento di captcha o blocchi anti-bot.

---

## 🧰 Cosa serve

| | |
|---|---|
| 📱 Un telefono Android | 64 bit (arm64), consigliati 3 GB di RAM o più. Testato su Android 13. Non serve il root |
| 🔌 Un caricatore e il Wi-Fi di casa | Resta sempre acceso |
| 🤖 Un account Claude | Con abbonamento (es. **Claude Pro**): Claude Code lo usa per funzionare |
| ✈️ Telegram | Per creare il tuo bot personale (gratis, con @BotFather) |

---

## 🚀 Installazione

### ⭐ Il modo più semplice: lascia fare a Claude
Se hai **Claude Code** sul computer (Windows, Mac o Linux), è lui a configurare il telefono:

1. Scarica questo progetto sul computer (pulsante verde **Code → Download ZIP**, poi estrai), oppure `git clone`.
2. Collega il telefono al computer col cavo USB.
3. Apri la cartella con Claude Code e scrivigli: **"Installa il Segretario sul mio telefono"**.

Claude legge le istruzioni del progetto ([`CLAUDE.md`](CLAUDE.md)) e fa tutto lui: controlla il telefono, installa le app, prepara Linux e il bot, protegge il telefono dalla chiusura automatica di Android e verifica che tutto funzioni. A te chiede solo le cose che puoi fare solo tu: toccare il telefono, creare il bot su Telegram e fare l'accesso. Il token del bot lo inserisci tu con uno script, senza mai incollarlo in chat.

### Installazione a mano (senza computer)
1. **Installa Termux, Termux:API e Termux:Boot** da [F-Droid](https://f-droid.org/packages/com.termux/) o dalla [pagina GitHub di Termux](https://github.com/termux/termux-app/releases). Non dal Play Store: quella versione è vecchia.
2. Apri Termux e scarica il progetto:
   ```bash
   pkg install -y git
   git clone https://github.com/LEBAXX/segretario-android
   cd segretario-android
   bash installa.sh
   ```
3. L'installatore ti chiede:
   - il **token del bot**: su Telegram scrivi a **@BotFather**, comando `/newbot`;
   - il tuo **ID Telegram**: scrivi a **@userinfobot**;
   - di fare **l'accesso a Claude** una volta sola.
4. Apri una volta l'app **Termux:Boot**. In *Impostazioni → App → Termux → Batteria* scegli **"Senza restrizioni"**.
5. Scrivi "ciao" al tuo bot. 🎉

Ci vogliono circa 20–30 minuti, quasi tutti di download.

---

## 🗣️ Come si usa

Parlagli normalmente su Telegram:

- *"Ogni giorno alle 8 mandami il meteo di Milano e una curiosità"* → crea l'automazione da solo.
- *"Leggi questa pagina e dimmi quando arriva il pacco: https://…"*
- *"Ricordati che preferisco risposte brevi"*
- *"Che automazioni ho attive?"*
- *"Annota tra le cose da migliorare: …"* → lo segna in una lista, da sistemare poi con calma.

C'è un esempio pronto in [`debian/automazioni/esempio-buongiorno`](debian/automazioni/esempio-buongiorno/prompt.md). Per attivarlo: *"attiva l'automazione esempio-buongiorno alle 8"*.

---

## 🏗️ Come funziona (in breve)

```
Android ─ Termux ─┬─ Termux:Boot  → avvio automatico
                  ├─ crond        → orari delle automazioni
                  ├─ guardiano    → ripara bot / Wi-Fi / servizi
                  └─ Debian (proot)
                       ├─ Claude Code + plugin Telegram  → la chat
                       ├─ claude -p (automazioni)         → i lavori a orario
                       └─ Chromium headless              → il browser
```

Dettagli in [`docs/come-funziona.md`](docs/come-funziona.md). Problemi già risolti (e come evitarli) in [`docs/problemi-risolti.md`](docs/problemi-risolti.md).

---

## 🔒 Sicurezza

- Il bot risponde solo al tuo ID Telegram e rifiuta richieste di cambiare chi può usarlo.
- Il token del bot è protetto: Claude non ha il permesso di leggerlo, lo usano solo gli script.
- Attiva la **verifica in due passaggi su Telegram**: chi entra nel tuo Telegram comanda il bot.
- Metti un **PIN** sullo schermo del telefono.

Tutto in [`docs/sicurezza.md`](docs/sicurezza.md).

---

## 🩺 Se qualcosa non va

- Sul telefono, in Termux: `python ~/diagnosi.py`. Mostra lo stato di tutto, le ultime chat Telegram e i log.
- Dal PC Windows: [`strumenti/Diagnosi-telefono.ps1`](strumenti/Diagnosi-telefono.ps1) fa la stessa cosa via Wi-Fi o via cavo USB.

---

## ⚖️ Note

Progetto personale e non ufficiale, **non affiliato ad Anthropic, Telegram o WhatsApp**. Rispetta i termini dei servizi che colleghi. Il modulo WhatsApp usa una libreria non ufficiale: leggi gli avvisi nel suo [LEGGIMI](moduli/whatsapp/LEGGIMI.md) prima di usarlo.

Licenza [MIT](LICENSE).
