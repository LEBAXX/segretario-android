package it.segretario.pannello;

import android.app.Notification;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.PowerManager;
import java.util.Calendar;

/**
 * Di notte lo schermo e' spento. Questo servizio lo riaccende se il telefono viene preso
 * in mano, e al mattino. In primo piano perche' Android non da' l'accelerometro alle app ferme.
 */
public class Notte extends Service implements SensorEventListener {
    static final int INIZIO = 23, FINE = 10;

    private PowerManager pm;
    private PowerManager.WakeLock sveglio;
    private final Handler orologio = new Handler();
    private final BroadcastReceiver schermo = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) { ascolta(); }
    };
    private final Runnable mattina = new Runnable() {
        @Override
        public void run() {
            if (!eNotte()) {
                accendi();
                stopSelf();
            } else {
                orologio.postDelayed(this, 15000);
            }
        }
    };

    /** Per provare di giorno: am start -n it.segretario.pannello/.Pannello --ez provaNotte true */
    static long provaFino;

    static boolean eNotte() {
        int ora = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return ora >= INIZIO || ora < FINE || System.currentTimeMillis() < provaFino;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        pm = (PowerManager) getSystemService(POWER_SERVICE);
        // A muro il telefono e' in carica: tenere sveglio il processore non costa nulla.
        sveglio = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "pannello:notte");
        sveglio.acquire();
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(schermo, f);
        ascolta();
        orologio.post(mattina);
    }

    @Override
    public int onStartCommand(Intent i, int flag, int id) {
        startForeground(1, notifica(this, "notte", "Notte", "Schermo spento per la notte",
                "Si riaccende prendendo in mano il telefono"));
        return START_STICKY;
    }

    /** I canali di notifica non sono nell'android.jar 23 con cui si compila: si passa dal nome. */
    @SuppressWarnings("deprecation")
    static Notification notifica(Context ctx, String id, String nome, String titolo, String testo) {
        Notification.Builder b = new Notification.Builder(ctx).setSmallIcon(R.drawable.icona)
                .setContentTitle(titolo).setContentText(testo);
        try {
            Class<?> canale = Class.forName("android.app.NotificationChannel");
            Object c = canale.getConstructor(String.class, CharSequence.class, int.class)
                    .newInstance(id, nome, 1); // 1: importanza minima, nessun suono
            Object nm = ctx.getSystemService(NOTIFICATION_SERVICE);
            nm.getClass().getMethod("createNotificationChannel", canale).invoke(nm, c);
            Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, id);
        } catch (Exception senzaCanali) {
            android.util.Log.w("Pannello", senzaCanali);
        }
        return b.build();
    }

    @Override
    public void onDestroy() {
        orologio.removeCallbacks(mattina);
        unregisterReceiver(schermo);
        sensori().unregisterListener(this);
        sveglio.release();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) { return null; }

    private SensorManager sensori() { return (SensorManager) getSystemService(SENSOR_SERVICE); }

    /** A schermo acceso ci pensa gia' il pannello. */
    private void ascolta() {
        sensori().unregisterListener(this);
        if (!pm.isInteractive()) {
            sensori().registerListener(this, sensori().getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
                    SensorManager.SENSOR_DELAY_UI);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        Movimento m = Pannello.movimento;
        if (m.misura(e.values[0], e.values[1], e.values[2], e.timestamp / 1000000L)) {
            if (m.inMano) accendi();
            if (Pannello.aperto != null) Pannello.aperto.pagina("inMano(" + m.inMano + ")");
        }
    }

    @Override
    public void onAccuracyChanged(Sensor s, int precisione) { }

    @SuppressWarnings("deprecation")
    private void accendi() {
        pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "pannello:accendi").acquire(5000);
    }
}
