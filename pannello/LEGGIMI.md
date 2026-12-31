# Pannello da muro

Una piccola app Android per un telefono appeso al muro.

- **A riposo**: ora, data, meteo, prossimi impegni e una riga per il PC.
- **Preso in mano, o toccato**: i comandi della casa. Torna a riposo 20 secondi dopo l'ultimo tocco
  se il telefono e' al suo posto, 2 minuti se e' ancora in mano.
- **Verso**: a riposo sempre orizzontale, da qualunque lato stia la presa USB; i comandi seguono
  come tieni il telefono, anche in verticale.
- **Luce**: 25% a riposo, 60% in uso, 2% dalle 23 alle 7, minima se la batteria arriva a 42 °C.
- **Meteo**: Open-Meteo.com, senza account. **Calendario**: quelli sincronizzati
  sul telefono o, se non ce ne sono, quelli di Home Assistant. Solo in lettura.

## Collegare Home Assistant
1. In Home Assistant crea il gruppo `group.pannello` con le entita' da mostrare, nell'ordine voluto.
   La stanza e' l'area dell'entita'. Chi ha `assumed_state` (per esempio via Alexa) riceve due tasti,
   Accendi e Spegni, perche' lo stato vero non si conosce.
   Senza aree i dispositivi sono divisi per tipo. Gli script chiamati "Nome: azione" con lo stesso nome
   finiscono in un riquadro solo, con un tasto per azione.
2. Se vuoi il PC, aggiungi al gruppo un interruttore di nome `switch.pc` che lo accende e lo spegne.
3. Con un utente amministratore crea un token di accesso a lunga durata (Profilo, Sicurezza) e lancia `collega-casa.ps1`:
   lo inserisce l'utente, non si vede e non passa da Claude.

Tipi ammessi: luci, interruttori, ventole, tapparelle, termostati, TV, scene, script e pulsanti.
Serrature e allarmi no, di proposito: chiunque prenda in mano il telefono puo' toccare il pannello.

## Costruire e installare
`pannello.apk` e' gia' pronto; costruirlo serve solo se cambi qualcosa (con una chiave tua).
```
CHIAVE=/percorso/fuori/dal/repo/pannello.jks bash costruisci.sh
adb install -r pannello.apk
adb shell pm grant it.segretario.pannello android.permission.READ_CALENDAR
adb shell "am start -n it.segretario.pannello/.Pannello --es luogo 'Roma' --es lat 41.9 --es lon 12.5"
```
Per farlo ripartire da solo dopo un riavvio, impostarlo come schermata Home (annota prima quella attuale):
```
adb shell cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN
adb shell cmd package set-home-activity it.segretario.pannello/.Pannello
```
Per tornare indietro: `set-home-activity` con la schermata annotata, poi `adb uninstall it.segretario.pannello`.

Carattere: Barlow Condensed (SIL Open Font License, `assets/LICENZA-FONT.txt`).
