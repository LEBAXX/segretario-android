# Pannello da scrivania

Una piccola app Android che trasforma il telefono in un pannello sempre acceso: ora, meteo,
prossimi impegni e stato del PC. Non ha bisogno di Termux, del bot o di programmi sul PC.

- **Meteo**: Open-Meteo.com, senza account. Il luogo si imposta all'avvio (sotto).
- **Calendario**: legge i calendari sincronizzati sul telefono, solo in lettura.
- **PC acceso/spento**: guarda se il cavo USB porta dati, quindi il telefono deve stare collegato al PC.
- **Luce**: 40% di giorno, 12% a PC spento, 2% dalle 23 alle 7, minima se la batteria supera 42 °C.
  Un tocco la alza per un minuto.

## Costruire e installare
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
