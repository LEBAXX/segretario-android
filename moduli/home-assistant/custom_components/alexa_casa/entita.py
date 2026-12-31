"""Parte comune di luci e prese."""

from homeassistant.core import callback
from homeassistant.helpers.update_coordinator import CoordinatorEntity
from homeassistant.util import slugify

from . import DOMAIN, Casa


class Dispositivo(CoordinatorEntity[Casa]):
    """Un dispositivo dell'app Alexa."""

    def __init__(self, casa: Casa, ident: str) -> None:
        super().__init__(casa)
        self._ident = ident
        info = casa.elenco[ident]
        self._attr_unique_id = ident
        self.entity_id = f"{info['tipo']}.alexa_{slugify(info['nome'])}"
        self._attr_name = info["nome"]
        self._attr_extra_state_attributes = {"marca": info["marca"], "modello": info["modello"]}
        self._attr_is_on = None
        self._leggi()

    @property
    def _stato(self) -> dict:
        return (self.coordinator.data or {}).get(self._ident, {})

    @property
    def available(self) -> bool:
        return (
            super().available
            and self._ident in (self.coordinator.data or {})
            and self._stato.get("raggiungibile") not in ("UNREACHABLE", "NOT_REACHABLE")
        )

    @property
    def assumed_state(self) -> bool:
        """Vero se Amazon non dice com'e' davvero."""
        return "accesa" not in self._stato

    def _leggi(self) -> None:
        if "accesa" in self._stato:
            self._attr_is_on = str(self._stato["accesa"]).upper() == "ON"

    @callback
    def _handle_coordinator_update(self) -> None:
        self._leggi()
        super()._handle_coordinator_update()

    async def _accendi(self, accesa: bool) -> None:
        await self.coordinator.comanda(self._ident, "power", "turnOn" if accesa else "turnOff")
        self._attr_is_on = accesa
        self.async_write_ha_state()
        self.coordinator.rileggi_tra_poco()

    async def async_turn_off(self, **kwargs) -> None:
        await self._accendi(False)


def prepara(hass, tipo, classe, aggiungi) -> None:
    """Aggiunge i dispositivi appena Amazon li elenca, anche quelli nuovi."""
    casa: Casa = hass.data[DOMAIN]
    noti: set[str] = set()

    @callback
    def _controlla() -> None:
        nuovi = [
            i for i, d in casa.elenco.items() if d["tipo"] == tipo and i not in noti and i in (casa.data or {})
        ]
        noti.update(nuovi)
        if nuovi:
            aggiungi(classe(casa, i) for i in nuovi)

    casa.async_add_listener(_controlla)
    _controlla()
