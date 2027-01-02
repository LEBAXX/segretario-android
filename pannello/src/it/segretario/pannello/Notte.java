package it.segretario.pannello;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.PendingIntent;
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
 * Di notte lo schermo e' spento. Questo servizio lo riaccende se il telefono viene toccato o preso
 * in mano, o se si avvicina una mano al sensore in alto, e al mattino. In primo piano perche' Android non da' l'accelerometro alle app ferme.
 */
public class Notte extends Service implements SensorEventListener {
    static final int INIZIO = 23, FINE = 9;

    private PowerManager pm;
    private PowerManager.WakeLock sveglio;
    private final Colpo colpo = new Colpo();
    private long ultimaMisura;
    private boolean primaVicinanza;
    private final Handler orologio = new Handler();
    private final BroadcastReceiver schermo = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) { ascolta(); }
    };
    private final Runnable mattina = new Runnable() {
        @Override
        public void run() {
            if (!eNotte()) {
                accendi(Notte.this);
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
        mettiSveglia();
    }

    /**
     * Seconda strada per il mattino: il Realme puo' togliere il wake lock o chiudere l'app durante
     * la notte, e allora "mattina" non gira. Una sveglia di sistema arriva lo stesso.
     */
    private void mettiSveglia() {
        int ora = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        boolean notteVera = ora >= INIZIO || ora < FINE; // una prova fatta di notte non sposta la sveglia
        long quando = notteVera ? prossimaFine(Calendar.getInstance()) : provaFino;
        PendingIntent p = PendingIntent.getBroadcast(this, 0, new Intent(this, Sveglia.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        ((AlarmManager) getSystemService(ALARM_SERVICE))
                .setAlarmClock(new AlarmManager.AlarmClockInfo(quando, null), p);
    }

    static long prossimaFine(Calendar c) {
        if (c.get(Calendar.HOUR_OF_DAY) >= FINE) c.add(Calendar.DAY_OF_MONTH, 1);
        c.set(Calendar.HOUR_OF_DAY, FINE);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    public static class Sveglia extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent i) {
            if (!eNotte()) accendi(c);
        }
    }

    @Override
    public int onStartCommand(Intent i, int flag, int id) {
        startForeground(1, notifica());
        return START_STICKY;
    }

    /** I canali di notifica non sono nell'android.jar 23 con cui si compila: si passa dal nome. */
    @SuppressWarnings("deprecation")
    private Notification notifica() {
        Notification.Builder b = new Notification.Builder(this).setSmallIcon(R.drawable.icona)
                .setContentTitle("Schermo spento per la notte")
                .setContentText("Si riaccende prendendo in mano il telefono");
        try {
            Class<?> canale = Class.forName("android.app.NotificationChannel");
            Object c = canale.getConstructor(String.class, CharSequence.class, int.class)
                    .newInstance("notte", "Notte", 1); // 1: importanza minima, nessun suono
            Object nm = getSystemService(NOTIFICATION_SERVICE);
            nm.getClass().getMethod("createNotificationChannel", canale).invoke(nm, c);
            Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, "notte");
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
            colpo.ricomincia();
            colpo.soglia = getSharedPreferences("pannello", MODE_PRIVATE).getFloat("sogliaColpo", (float) Colpo.SOGLIA);
            // 200 misure al secondo: un tocco dura pochi centesimi.
            sensori().registerListener(this, sensori().getDefaultSensor(Sensor.TYPE_ACCELEROMETER), 5000);
            primaVicinanza = true;
            Sensor vicino = sensori().getDefaultSensor(Sensor.TYPE_PROXIMITY);
            if (vicino != null) sensori().registerListener(this, vicino, SensorManager.SENSOR_DELAY_NORMAL);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        if (e.sensor.getType() == Sensor.TYPE_PROXIMITY) {
            boolean vicino = e.values[0] < Math.min(5, e.sensor.getMaximumRange());
            if (vicino && !primaVicinanza) sveglia("mano vicina");
            primaVicinanza = false; // la prima misura dice solo com'era gia'
            return;
        }
        long t = e.timestamp / 1000000L;
        double prima = colpo.picco;
        boolean toccato = colpo.misura(e.values[0], e.values[1], e.values[2], t);
        if (colpo.picco != prima) android.util.Log.i("Pannello", "scatto " + colpo.picco + (toccato ? " tocco" : ""));
        if (toccato) sveglia("tocco");
        if (t - ultimaMisura < 60) return; // a Movimento bastano poche misure
        ultimaMisura = t;
        Movimento m = Pannello.movimento;
        if (m.misura(e.values[0], e.values[1], e.values[2], t)) {
            if (m.inMano) accendi(this);
            if (Pannello.aperto != null) Pannello.aperto.pagina("inMano(" + m.inMano + ")");
        }
    }

    private void sveglia(String perche) {
        android.util.Log.i("Pannello", "acceso: " + perche);
        accendi(this);
    }

    @Override
    public void onAccuracyChanged(Sensor s, int precisione) { }

    @SuppressWarnings("deprecation")
    private static void accendi(Context c) {
        PowerManager pm = (PowerManager) c.getSystemService(POWER_SERVICE);
        pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "pannello:accendi").acquire(5000);
    }
}
