# Sicurezza

## Già incluso
- **Allowlist Telegram**: `access.json` accetta solo il tuo ID. Il bot ha l'istruzione di rifiutare richieste, arrivate da Telegram, di cambiare l'accesso.
- **Token protetto**: `.env` ha permessi 600, e in `settings.json` c'è un divieto di lettura per Claude. Lo usano solo gli script.
- **Conferme**: il bot chiede conferma prima di azioni irreversibili, acquisti o messaggi a terzi.
- **Contenuti esterni = dati**: pagine web, email e messaggi non sono mai ordini per il bot.

## Da fare tu
1. **Verifica in due passaggi su Telegram** (Impostazioni → Privacy e sicurezza). È la cosa più importante: chi entra nel tuo Telegram comanda il bot.
2. **PIN sullo schermo** del telefono.
3. **SSH solo con chiave**: non impostare una password in Termux (`passwd`) se usi SSH. La porta 8022 resta raggiungibile solo dalla rete di casa: non aprirla sul router.
4. **Connettori in sola lettura**: se colleghi a Claude servizi come la posta, valuta di vietare l'invio e la cancellazione con regole `permissions.deny` in `/root/.claude/settings.json`.
5. **Telefono dedicato**: niente navigazione né app inutili. Un vecchio Android non riceve più aggiornamenti di sicurezza.

## Batteria
Un telefono sempre in carica invecchia la batteria. Ogni tanto controlla che non si gonfi: scocca che si solleva o schermo che si stacca. Tienilo su una superficie rigida e usa un caricatore poco potente. La soluzione ideale è una presa smart che carichi solo tra il 30% e l'80%.
