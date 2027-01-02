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

`pannello-12.0.apk`: volumi sempre a zero, piu' la 11.0, cioe' la 10.0 (telecamera), con riaccensione alle 9 invece che alle 10 e un minuto di luce
quando la si usa di notte. La riaccensione ha anche una sveglia di sistema di riserva.
