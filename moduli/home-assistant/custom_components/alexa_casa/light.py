"""Luci."""

from homeassistant.components.light import ATTR_BRIGHTNESS, ColorMode, LightEntity

from .entita import Dispositivo, prepara


class Luce(Dispositivo, LightEntity):
    """Una luce, regolabile se Alexa lo permette."""

    def __init__(self, casa, ident) -> None:
        super().__init__(casa, ident)
        modo = ColorMode.BRIGHTNESS if "setBrightness" in self._stato.get("funzioni", ()) else ColorMode.ONOFF
        self._attr_color_mode = modo
        self._attr_supported_color_modes = {modo}

    def _leggi(self) -> None:
        super()._leggi()
        if "luce" in self._stato:
            self._attr_brightness = round(float(self._stato["luce"]) * 255 / 100)

    async def async_turn_on(self, **kwargs) -> None:
        if ATTR_BRIGHTNESS in kwargs and self._attr_color_mode is ColorMode.BRIGHTNESS:
            percento = max(1, round(kwargs[ATTR_BRIGHTNESS] * 100 / 255))
            if not self._attr_is_on:
                await self.coordinator.comanda(self._ident, "power", "turnOn")
            await self.coordinator.comanda(
                self._ident, "brightness", "setBrightness", {"brightness": percento}
            )
            self._attr_is_on = True
            self._attr_brightness = kwargs[ATTR_BRIGHTNESS]
            self.async_write_ha_state()
            self.coordinator.rileggi_tra_poco()
        else:
            await self._accendi(True)


async def async_setup_platform(hass, config, async_add_entities, discovery_info=None) -> None:
    prepara(hass, "light", Luce, async_add_entities)
