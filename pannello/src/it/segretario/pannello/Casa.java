package it.segretario.pannello;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.List;
import org.json.JSONObject;

/**
 * Parla con Home Assistant. Mostra solo le entita' del gruppo group.pannello; switch.pc e' il PC.
 * La chiave di accesso resta qui: la pagina non la vede mai.
 */
class Casa {
    /** Home Assistant ha risposto, ma il comando non e' riuscito. */
    static class Rifiuto extends IOException {
        Rifiuto(String m) { super(m); }
    }

    /** Niente serrature ne' allarmi: chiunque prenda in mano il telefono puo' toccare il pannello. */
    static final List<String> TIPI = Arrays.asList("light", "switch", "input_boolean", "fan",
            "cover", "climate", "scene", "script", "media_player", "button", "input_button");
    static final List<String> SERVIZI = Arrays.asList("turn_on", "turn_off", "press",
            "open_cover", "close_cover", "stop_cover", "set_temperature");

    private static final String MODELLO =
        "{% set ns = namespace(l=[]) %}"
        + "{% for e in state_attr('group.pannello','entity_id') or [] %}"
        + "{% set ns.l = ns.l + [{'id': e, 'nome': state_attr(e,'friendly_name') or e,"
        + "'stato': states(e), 'stanza': area_name(e) or '',"
        + "'presunto': state_attr(e,'assumed_state') == true,"
        + "'luce': state_attr(e,'brightness'),"
        + "'regolabile': (state_attr(e,'supported_color_modes') or []) | reject('eq','onoff') | list | count > 0,"
        + "'gradi': state_attr(e,'current_temperature'), 'scelti': state_attr(e,'temperature')}] %}"
        + "{% endfor %}{{ ns.l | to_json }}";

    static String stati(String indirizzo, String chiave) throws Exception {
        return chiama(indirizzo + "/api/template", chiave, new JSONObject().put("template", MODELLO));
    }

    static boolean permesso(String entita, String servizio) {
        return entita.matches("[a-z_]+\\.[a-z0-9_]+") && SERVIZI.contains(servizio)
                && TIPI.contains(entita.substring(0, entita.indexOf('.')));
    }

    static void comanda(String indirizzo, String chiave, String entita, String servizio, String dati)
            throws Exception {
        if (!permesso(entita, servizio)) throw new IOException("comando non permesso");
        JSONObject corpo = new JSONObject(dati).put("entity_id", entita);
        chiama(indirizzo + "/api/services/" + entita.substring(0, entita.indexOf('.')) + "/" + servizio,
                chiave, corpo);
    }

    /** Aspetta che qualcuno apra la telecamera in Home Assistant (al massimo circa 25 secondi). */
    static boolean qualcunoGuarda(String indirizzo, String chiave) throws Exception {
        return guarda(chiama(indirizzo + "/api/telecamera_pannello/attesa", chiave, new JSONObject()));
    }

    /** Manda audio e immagine; risponde se c'e' ancora qualcuno che guarda. */
    static boolean diretta(String indirizzo, String chiave, byte[] audio, byte[] foto) throws Exception {
        ByteArrayOutputStream corpo = new ByteArrayOutputStream(4 + audio.length + foto.length);
        for (int i = 24; i >= 0; i -= 8) corpo.write(audio.length >> i);
        corpo.write(audio);
        corpo.write(foto);
        return guarda(chiama(indirizzo + "/api/telecamera_pannello/diretta", chiave,
                "application/octet-stream", corpo.toByteArray(), 5000));
    }

    static void finita(String indirizzo, String chiave, String motivo) throws Exception {
        chiama(indirizzo + "/api/telecamera_pannello/fine", chiave, new JSONObject().put("motivo", motivo));
    }

    private static boolean guarda(String risposta) throws Exception {
        return new JSONObject(risposta).getBoolean("guarda");
    }

    private static String chiama(String url, String chiave, JSONObject corpo) throws Exception {
        return chiama(url, chiave, "application/json", corpo.toString().getBytes("UTF-8"), 45000);
    }

    private static String chiama(String url, String chiave, String tipo, byte[] corpo, int attesa)
            throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setInstanceFollowRedirects(false); // la chiave non deve finire altrove
            c.setConnectTimeout(4000);
            c.setReadTimeout(attesa);
            c.setRequestProperty("Authorization", "Bearer " + chiave);
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", tipo);
            c.setDoOutput(true);
            c.setFixedLengthStreamingMode(corpo.length);
            c.getOutputStream().write(corpo);
            if (c.getResponseCode() != 200) throw new Rifiuto("risposta " + c.getResponseCode());
            InputStream in = c.getInputStream();
            ByteArrayOutputStream tutto = new ByteArrayOutputStream();
            byte[] pezzo = new byte[8192];
            for (int n; (n = in.read(pezzo)) > 0; ) tutto.write(pezzo, 0, n);
            return tutto.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }
}
