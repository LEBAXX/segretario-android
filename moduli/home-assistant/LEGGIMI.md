# Modulo Home Assistant (facoltativo)

Home Assistant sul telefono, accanto ad Alexa. Ognuno dei due funziona da solo: Alexa non passa mai da Home Assistant.

- **Dispositivi con un'app propria** (Tapo, Smart Life, Hue...): si collegano direttamente a Home Assistant.
- **Dispositivi che solo Alexa sa comandare**: Home Assistant manda ad Alexa la frase che diresti a voce, con l'integrazione ufficiale [Alexa Devices](https://www.home-assistant.io/integrations/alexa_devices). Per questi servono internet e Alexa, e lo stato mostrato è solo l'ultimo comando dato da Home Assistant.

## Stato
Configurazione provata su Linux con Home Assistant 2026.12.4 e un'Alexa finta. Su un Realme 8 5G Home Assistant si installa e riparte dopo un riavvio; **i comandi a un Echo vero non sono ancora provati.**

## Senza voce: `custom_components/alexa_casa`
Comanda luci, prese e interruttori dell'app Alexa senza mandare frasi all'Echo e ne legge lo stato vero. Usa l'accesso di Alexa Devices, quindi non ne serve un altro. Si copia in `custom_components` e si attiva con la riga `alexa_casa:` in `configuration.yaml`. Usa parti interne di una libreria: dopo un aggiornamento di Home Assistant va ricontrollato. Provato su un impianto vero il 31/12/2026 (Home Assistant 2026.12.4): Amazon conferma i comandi in circa 0,25 secondi. Lo stato viene riletto ogni 60 secondi.

## Telecamera del pannello: `custom_components/telecamera_pannello`
Aggiunge la pagina "Telecamera", solo per gli amministratori, con video e audio dal vivo del telefono a muro.
Si copia in `custom_components` e si attiva con la riga `telecamera_pannello:` in `configuration.yaml`. Serve l'app
`pannello` dalla versione 10. Non salva nulla e non crea un'entita' `camera`, quindi non esistono foto o registrazioni.
Il traffico segue l'indirizzo di Home Assistant: con `http://` passa in chiaro sulla rete di casa.

## File
| File | A cosa serve |
|---|---|
| `configuration.yaml` | configurazione leggera |
| `alexa-script.yaml` | manda una frase ad Alexa |
| `alexa-dispositivi.yaml` | una luce per ogni dispositivo che passa da Alexa |
| `pannello-gruppo.yaml` | cosa mostra il pannello, e in che ordine |

Il pannello divide i dispositivi per stanza (area), che si assegna dalle impostazioni di Home Assistant.

Serve anche `secrets.yaml` (da non pubblicare) con `alexa_echo: <id dell'Echo>`.

## Accesso ad Amazon
Lo inserisce l'utente nella pagina di Home Assistant, mai Claude. L'account Amazon deve avere la verifica in due passaggi con **app di autenticazione** come metodo preferito: gli SMS non bastano.

## Da sapere
- Le impostazioni di accesso (`http`, per esempio il blocco dopo troppe password sbagliate) si cambiano dall'interfaccia: Home Assistant 2026.12 non le tiene dal file.
- L'installazione "Core" usata su Termux non è più supportata ufficialmente da Home Assistant.
- Staccato dalla corrente, Android può sospendere Termux: va provato sul telefono vero.
