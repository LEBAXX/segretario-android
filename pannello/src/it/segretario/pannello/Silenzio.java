package it.segretario.pannello;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.util.Log;

/**
 * Il telefono a muro non deve fare rumore: se un volume sale, torna subito a zero.
 * Tiene anche acceso il silenzio totale di Android, che zittisce pure la sveglia. Chiede un permesso in piu': adb shell cmd notification allow_dnd it.segretario.pannello
 */
class Silenzio extends BroadcastReceiver {
    private static final int[] VOLUMI = {AudioManager.STREAM_MUSIC, AudioManager.STREAM_RING,
            AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_SYSTEM, AudioManager.STREAM_DTMF};
    private static boolean attivo;

    /** Resta in ascolto finche' vive l'app, anche a schermo spento. */
    static void attiva(Context c) {
        Context app = c.getApplicationContext();
        azzera(app);
        if (attivo) return;
        attivo = true;
        IntentFilter f = new IntentFilter("android.media.VOLUME_CHANGED_ACTION");
        f.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
        f.addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED);
        app.registerReceiver(new Silenzio(), f);
    }

    @Override
    public void onReceive(Context c, Intent i) { azzera(c); }

    private static void azzera(Context c) {
        NotificationManager n = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        try {
            if (!n.isNotificationPolicyAccessGranted()) Log.w("Pannello", "silenzio totale: manca il permesso");
            else if (n.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_NONE) {
                n.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE);
            }
        } catch (SecurityException senzaPermesso) {
            Log.w("Pannello", senzaPermesso);
        }
        AudioManager a = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        for (int v : VOLUMI) {
            try {
                if (a.getStreamVolume(v) > 0) a.setStreamVolume(v, 0, 0);
            } catch (SecurityException senzaPermesso) {
                Log.w("Pannello", "volume " + v + ": manca il permesso");
            }
        }
    }
}
