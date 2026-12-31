"""Telecamera e microfono del pannello da muro, dal vivo.

La pagina "Telecamera" di Home Assistant apre la diretta; il telefono, che sta in attesa,
mostra l'avviso sullo schermo e comincia a mandare. Chiusa la pagina, smette.

Solo utenti amministratori. Niente viene salvato: audio e immagini passano e basta. Non e'
un'entita' "camera" di proposito, cosi' non esistono foto, registrazioni o anteprime.
"""

import asyncio
import json
from pathlib import Path

from aiohttp import web
import voluptuous as vol

from homeassistant.components.http import HomeAssistantView, StaticPathConfig
from homeassistant.components.http.decorators import require_admin
from homeassistant.components.panel_custom import async_register_panel
from homeassistant.core import HomeAssistant
from homeassistant.helpers import config_validation as cv

DOMAIN = "telecamera_pannello"
CONFIG_SCHEMA = vol.Schema({DOMAIN: cv.empty_config_schema(DOMAIN)}, extra=vol.ALLOW_EXTRA)

ATTESA = 25  # secondi: quanto resta aperta la chiamata del telefono in attesa
SILENZIO = 25  # secondi senza nulla dal telefono, poi la diretta si chiude
CODA = 40  # pezzi in attesa per chi guarda da una rete lenta


class Diretta:
    """Chi sta guardando, e il passaggio dei pezzi dal telefono a loro."""

    def __init__(self) -> None:
        self.code: set[asyncio.Queue] = set()
        self.qualcuno = asyncio.Event()

    def entra(self) -> asyncio.Queue:
        coda = asyncio.Queue(CODA)
        self.code.add(coda)
        self.qualcuno.set()
        return coda

    def esce(self, coda: asyncio.Queue) -> None:
        self.code.discard(coda)
        if not self.code:
            self.qualcuno.clear()

    def manda(self, tipo: bytes, dati: bytes) -> None:
        for coda in self.code:
            if coda.full():  # rete lenta: si salta, non si accumula ritardo
                while not coda.empty():
                    coda.get_nowait()
            coda.put_nowait((tipo, dati))

    def chiudi(self, motivo: str) -> None:
        self.manda(b"f", motivo.encode())
        self.code.clear()
        self.qualcuno.clear()


class Attesa(HomeAssistantView):
    """Il telefono aspetta qui che qualcuno apra la pagina."""

    url = "/api/telecamera_pannello/attesa"
    name = "api:telecamera_pannello:attesa"

    def __init__(self, diretta: Diretta) -> None:
        self.diretta = diretta

    @require_admin
    async def post(self, request: web.Request) -> web.Response:
        try:
            async with asyncio.timeout(ATTESA):
                await self.diretta.qualcuno.wait()
        except TimeoutError:
            pass
        return self.json({"guarda": bool(self.diretta.code)})


class Fine(HomeAssistantView):
    """Il telefono dice che si e' fermato, e perche'."""

    url = "/api/telecamera_pannello/fine"
    name = "api:telecamera_pannello:fine"

    def __init__(self, diretta: Diretta) -> None:
        self.diretta = diretta

    @require_admin
    async def post(self, request: web.Request) -> web.Response:
        self.diretta.chiudi(str((await request.json())["motivo"])[:200])
        return self.json({"guarda": False})


class Immagini(HomeAssistantView):
    """POST: il telefono manda. GET: la pagina guarda.

    Dal telefono: 4 byte con la lunghezza dell'audio, l'audio (PCM 16 bit, 16 kHz, mono), un JPEG.
    Alla pagina: per ogni pezzo 1 byte di tipo (a audio, v immagine, s ancora in attesa, f finita),
    4 byte di lunghezza, i dati.
    """

    url = "/api/telecamera_pannello/diretta"
    name = "api:telecamera_pannello:diretta"

    def __init__(self, diretta: Diretta) -> None:
        self.diretta = diretta

    @require_admin
    async def post(self, request: web.Request) -> web.Response:
        corpo = await request.read()
        fine_audio = 4 + int.from_bytes(corpo[:4])
        if fine_audio > len(corpo):
            return self.json_message("Dati incompleti", 400)
        if fine_audio > 4:
            self.diretta.manda(b"a", corpo[4:fine_audio])
        if fine_audio < len(corpo):
            self.diretta.manda(b"v", corpo[fine_audio:])
        return self.json({"guarda": bool(self.diretta.code)})

    @require_admin
    async def get(self, request: web.Request) -> web.StreamResponse:
        risposta = web.StreamResponse(
            headers={"Content-Type": "application/octet-stream", "Cache-Control": "no-store"}
        )
        await risposta.prepare(request)
        orologio = asyncio.get_running_loop().time
        coda = self.diretta.entra()
        ultimo = orologio()
        try:
            while True:
                try:
                    async with asyncio.timeout(2):
                        tipo, dati = await coda.get()
                    ultimo = orologio()
                except TimeoutError:
                    tipo, dati = b"s", b""  # serve anche ad accorgersi che la pagina e' stata chiusa
                    if orologio() - ultimo > SILENZIO:
                        tipo, dati = b"f", "Il telefono non risponde".encode()
                async with asyncio.timeout(10):  # chi e' sparito dalla rete non tiene accesa la telecamera
                    await risposta.write(tipo + len(dati).to_bytes(4) + dati)
                if tipo == b"f":
                    break
        except (ConnectionError, TimeoutError):
            pass
        finally:
            self.diretta.esce(coda)
        return risposta


async def async_setup(hass: HomeAssistant, config: dict) -> bool:
    """Aggiunge la pagina e gli indirizzi, tutti dietro l'accesso di Home Assistant."""
    diretta = Diretta()
    for vista in (Attesa, Fine, Immagini):
        hass.http.register_view(vista(diretta))
    file = Path(__file__).parent / "pagina.js"
    indirizzo = "/telecamera_pannello/pagina.js"
    await hass.http.async_register_static_paths([StaticPathConfig(indirizzo, str(file), False)])
    versione = json.loads(
        await hass.async_add_executor_job((Path(__file__).parent / "manifest.json").read_text)
    )["version"]
    await async_register_panel(
        hass,
        frontend_url_path="telecamera",
        webcomponent_name="telecamera-pannello",
        module_url=f"{indirizzo}?v={versione}",
        sidebar_title="Telecamera",
        sidebar_icon="mdi:cctv",
        require_admin=True,
    )
    return True
