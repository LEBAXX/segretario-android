"""Prese e interruttori."""

from homeassistant.components.switch import SwitchEntity

from .entita import Dispositivo, prepara


class Presa(Dispositivo, SwitchEntity):
    """Una presa o un interruttore."""

    async def async_turn_on(self, **kwargs) -> None:
        await self._accendi(True)


async def async_setup_platform(hass, config, async_add_entities, discovery_info=None) -> None:
    prepara(hass, "switch", Presa, async_add_entities)
