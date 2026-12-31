"""Luci e prese dell'app Alexa, comandate senza frasi a voce.

Usa il collegamento gia' fatto dall'integrazione ufficiale "Alexa Devices": nessun
altro accesso ad Amazon. Si appoggia a parti interne della sua libreria
(aioamazondevices), quindi un aggiornamento di Home Assistant puo' romperlo.
Espone solo luci, prese e interruttori: mai serrature, allarmi o Echo.
"""

import asyncio
from datetime import timedelta
from http import HTTPMethod
import logging

from aioamazondevices.const.http import REQUEST_AGENT, URI_NEXUS_GRAPHQL
from aioamazondevices.const.queries import QUERY_DEVICE_DATA
from aioamazondevices.exceptions import AmazonError
from aioamazondevices.utils import (
    check_and_log_graphql_errors,
    validate_graphql_endpoint_shape,
)
import voluptuous as vol
from yarl import URL

from homeassistant.config_entries import ConfigEntryState
from homeassistant.core import HomeAssistant
from homeassistant.exceptions import HomeAssistantError
from homeassistant.helpers import config_validation as cv
from homeassistant.helpers.discovery import async_load_platform
from homeassistant.helpers.event import async_call_later
from homeassistant.helpers.update_coordinator import DataUpdateCoordinator, UpdateFailed

DOMAIN = "alexa_casa"
CONFIG_SCHEMA = vol.Schema({DOMAIN: cv.empty_config_schema(DOMAIN)}, extra=vol.ALLOW_EXTRA)
_LOGGER = logging.getLogger(__name__)

TIPI = {"LIGHT": "light", "SMARTPLUG": "switch", "SWITCH": "switch"}
OGNI = timedelta(seconds=60)
RILEGGI_ELENCO = 60  # letture dello stato tra un elenco e l'altro (circa un'ora)

# Solo quello che serve: e' molto piu' leggera di quella della libreria
QUERY_STATO = """
query getEndpointFeatures($endpointIds: [String]!) {
  listEndpoints(listEndpointsInput: {
    latencyTolerance: LOW, endpointIds: $endpointIds, includeHouseholdDevices: true
  }) {
    endpoints {
      endpointId: id
      features {
        name
        properties {
          name
          error { type message }
          ... on Power { powerStateValue }
          ... on Brightness { brightnessStateValue }
          ... on Reachability { reachabilityStatusValue }
        }
        operations { name }
      }
    }
  }
}
"""


def _testo(oggetto: dict | None) -> str:
    return ((oggetto or {}).get("value") or {}).get("text") or ""


class Casa(DataUpdateCoordinator[dict[str, dict]]):
    """Elenco dei dispositivi e loro stato, per id."""

    def __init__(self, hass: HomeAssistant) -> None:
        super().__init__(
            hass, _LOGGER, config_entry=None, name=DOMAIN, update_interval=OGNI
        )
        self.elenco: dict[str, dict] = {}
        self._giri = 0
        self._rileggi = None

    @property
    def api(self):
        """Il collegamento ad Amazon di Alexa Devices, anche dopo un suo riavvio."""
        for entry in self.hass.config_entries.async_entries("alexa_devices"):
            if entry.state is ConfigEntryState.LOADED:
                return entry.runtime_data.api
        raise UpdateFailed("Alexa Devices non e' ancora collegata")

    async def _chiedi(self, nome: str, query: str, variabili: dict | None = None) -> list:
        api = self.api
        corpo = {"operationName": nome, "query": query}
        if variabili:
            corpo["variables"] = variabili
        _, risposta = await api._http_wrapper.session_request(  # noqa: SLF001
            method=HTTPMethod.POST,
            url=URL.joinpath(
                api._session_state_data.alexa_website_url,  # noqa: SLF001
                URI_NEXUS_GRAPHQL,
            ),
            input_data=corpo,
            json_data=True,
            extended_headers={"User-Agent": REQUEST_AGENT["Amazon"]},
        )
        dati = await api._http_wrapper.response_to_json(risposta, DOMAIN)  # noqa: SLF001
        righe = validate_graphql_endpoint_shape(nome, dati)
        if righe is None:
            check_and_log_graphql_errors(nome, dati)
            raise UpdateFailed(f"Amazon non ha risposto bene a {nome}")
        return righe

    async def _leggi_elenco(self) -> None:
        elenco = {}
        for riga in await self._chiedi("getDevicesBaseData", QUERY_DEVICE_DATA):
            categoria = ((riga.get("displayCategories") or {}).get("primary") or {}).get("value")
            nome = _testo(riga.get("friendlyNameObject"))
            # alexaEnabledMetadata c'e' solo su Echo e app: quelli restano fuori
            if categoria in TIPI and nome and not riga.get("alexaEnabledMetadata"):
                elenco[riga["endpointId"]] = {
                    "nome": nome,
                    "tipo": TIPI[categoria],
                    "marca": _testo(riga.get("manufacturer")) or None,
                    "modello": _testo(riga.get("model")) or None,
                }
        self.elenco = elenco

    async def _async_update_data(self) -> dict[str, dict]:
        try:
            async with asyncio.timeout(30):
                if not self.elenco or self._giri % RILEGGI_ELENCO == 0:
                    await self._leggi_elenco()
                if not self.elenco:
                    return {}
                righe = await self._chiedi(
                    "getEndpointFeatures", QUERY_STATO, {"endpointIds": list(self.elenco)}
                )
        except (AmazonError, TimeoutError, ValueError, KeyError) as err:
            raise UpdateFailed(f"Amazon: {err!r}") from err
        self._giri += 1
        stati = {}
        for riga in righe:
            if riga.get("endpointId") not in self.elenco:
                continue
            stato = {"funzioni": set()}
            for funzione in riga.get("features") or []:
                stato["funzioni"] |= {o["name"] for o in funzione.get("operations") or []}
                for p in funzione.get("properties") or []:
                    if p.get("error"):
                        continue
                    for chiave, campo in (
                        ("accesa", "powerStateValue"),
                        ("luce", "brightnessStateValue"),
                        ("raggiungibile", "reachabilityStatusValue"),
                    ):
                        if p.get(campo) is not None:
                            stato[chiave] = p[campo]
            stati[riga["endpointId"]] = stato
        return stati

    async def comanda(self, ident: str, funzione: str, operazione: str, dati: dict | None = None) -> None:
        """Manda il comando e aspetta la conferma di Amazon."""
        try:
            async with asyncio.timeout(15):
                await self.api._feature_handler.set_feature(  # noqa: SLF001
                    ident, funzione, operazione, dati
                )
        except (AmazonError, TimeoutError, ValueError, UpdateFailed) as err:
            raise HomeAssistantError(f"Amazon non ha accettato il comando: {err!r}") from err

    def rileggi_tra_poco(self) -> None:
        """Rilegge lo stato vero, una volta sola anche dopo molti tocchi."""
        if self._rileggi:
            self._rileggi()

        async def _ora(_adesso) -> None:
            self._rileggi = None
            await self.async_refresh()

        self._rileggi = async_call_later(self.hass, 4, _ora)


async def async_setup(hass: HomeAssistant, config: dict) -> bool:
    """Avvia la lettura e carica luci e prese."""
    casa = hass.data[DOMAIN] = Casa(hass)
    for piattaforma in ("light", "switch"):
        hass.async_create_task(async_load_platform(hass, piattaforma, DOMAIN, {}, config))
    hass.async_create_background_task(casa.async_refresh(), "alexa_casa prima lettura")
    return True
