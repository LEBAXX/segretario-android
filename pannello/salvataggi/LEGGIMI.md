# Versioni salvate

`pannello-2026-12-31.apk` è la 9.0 (commit 2b4bc28), identica nell'aspetto e nel funzionamento.
Ha un numero di versione interno alto (1000), così Android la installa sopra qualunque versione più recente
senza disinstallare: `adb install -r pannello-2026-12-31.apk`. Restano il collegamento a Home Assistant e il luogo del meteo.
Non disinstallare l'app: si perderebbero entrambi. Gli aggiornamenti fatti dopo un ripristino devono avere un numero sopra 1000.

Impostazioni del telefono, se servono di nuovo:

- schermata Home: `adb shell cmd package set-home-activity it.segretario.pannello/.Pannello`
- niente risparmio batteria per l'app: `adb shell dumpsys deviceidle whitelist +it.segretario.pannello`
- spegnimento schermo di sistema: 30 secondi (`screen_off_timeout` 30000)
- schermo buio dalle 23 alle 10 (in `Notte.java`)

`pannello-11.0.apk`: 10.0 (telecamera) piu' la riaccensione corretta alle 10. La versione salvata il
31/12 ha ancora quel difetto: al mattino puo' restare spenta finche' non si tocca il tasto.
