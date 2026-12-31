# Modulo Home Assistant (facoltativo)

Home Assistant sul telefono, accanto ad Alexa. Ognuno dei due funziona da solo: Alexa non passa mai da Home Assistant.

- **Dispositivi con un'app propria** (Tapo, Smart Life, Hue...): si collegano direttamente a Home Assistant.
- **Dispositivi che solo Alexa sa comandare**: Home Assistant manda ad Alexa la frase che diresti a voce, con l'integrazione ufficiale [Alexa Devices](https://www.home-assistant.io/integrations/alexa_devices). Per questi servono internet e Alexa, e lo stato mostrato è solo l'ultimo comando dato da Home Assistant.

## Stato
Configurazione provata su Linux con Home Assistant 2026.12.4 e un'Alexa finta. **Non ancora provata su un telefono né con un Echo vero.**

## File
| File | A cosa serve |
|---|---|
| `configuration.yaml` | configurazione leggera |
| `alexa-script.yaml` | manda una frase ad Alexa |
| `alexa-dispositivi.yaml` | una luce per ogni dispositivo che passa da Alexa |

Il pannello mostra le entità con etichetta `pannello`, raggruppate per stanza (area), e usa come PC l'interruttore con etichetta `pc`. Etichette e stanze si assegnano dalle impostazioni di Home Assistant.

Serve anche `secrets.yaml` (da non pubblicare) con `alexa_echo: <id dell'Echo>`.

## Accesso ad Amazon
Lo inserisce l'utente nella pagina di Home Assistant, mai Claude. L'account Amazon deve avere la verifica in due passaggi con **app di autenticazione** come metodo preferito: gli SMS non bastano.

## Da sapere
- L'installazione "Core" usata su Termux non è più supportata ufficialmente da Home Assistant.
- Staccato dalla corrente, Android può sospendere Termux: va provato sul telefono vero.
