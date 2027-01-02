package it.segretario.pannello;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.util.Log;

/**
 * Il telefono a muro non deve fare rumore: se un volume sale, torna subito a zero.
 * La suoneria silenziosa chiede un permesso in piu': adb shell cmd notification allow_dnd it.segretario.pannello
 */
class Silenzio extends BroadcastReceiver {
    private static final int[] VOLUMI = {AudioManager.STREAM_MUSIC, AudioManager.STREAM_RING,
            AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_SYSTEM, AudioManager.STREAM_ALARM,
            AudioManager.STREAM_DTMF};
    private static boolean attivo;

    /** Resta in ascolto finche' vive l'app, anche a schermo spento. */
    static void attiva(Context c) {
        Context app = c.getApplicationContext();
        azzera(app);
        if (attivo) return;
        attivo = true;
        IntentFilter f = new IntentFilter("android.media.VOLUME_CHANGED_ACTION");
        f.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
        app.registerReceiver(new Silenzio(), f);
    }

    @Override
    public void onReceive(Context c, Intent i) { azzera(c); }

    private static void azzera(Context c) {
        AudioManager a = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        try {
            if (a.getRingerMode() != AudioManager.RINGER_MODE_SILENT) a.setRingerMode(AudioManager.RINGER_MODE_SILENT);
        } catch (SecurityException senzaPermesso) {
            Log.w("Pannello", "suoneria: manca il permesso");
        }
        for (int v : VOLUMI) {
            try {
                // Android tiene la sveglia almeno a 1: si chiede zero una volta sola, senza insistere.
                if (a.getStreamVolume(v) > (v == AudioManager.STREAM_ALARM ? 1 : 0)) a.setStreamVolume(v, 0, 0);
            } catch (SecurityException senzaPermesso) {
                Log.w("Pannello", "volume " + v + ": manca il permesso");
            }
        }
    }
}
