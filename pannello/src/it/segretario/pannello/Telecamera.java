package it.segretario.pannello;

import android.Manifest;
import android.app.Service;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.Image;
import android.media.ImageReader;
import android.media.MediaRecorder;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import android.util.Range;
import android.util.Size;
import android.view.WindowManager;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * Fotocamera frontale e microfono dal vivo per Home Assistant, solo mentre qualcuno guarda.
 *
 * Regola: si riprende solo con "Telecamera attiva" visibile sullo schermo. Se lo schermo e' spento
 * lo si accende; se l'avviso non compare, o sparisce, non si riprende. Vale anche per chi viene in visita.
 * Niente viene salvato e il telefono non apre porte: e' lui a chiamare Home Assistant.
 */
public class Telecamera extends Service {
    private static final int OGNI = 120;                  // ms tra un'immagine e l'altra, circa 8 al secondo
    private static final int CAMPIONI = 16000;            // audio al secondo, mono a 16 bit
    private static final long DURATA_MASSIMA = 30 * 60000; // una pagina dimenticata aperta scalda il telefono
    private static final double TROPPO_CALDO = 45;

    private static volatile Telecamera viva;

    private volatile boolean finito, guasto;
    private PowerManager pm;
    private PowerManager.WakeLock sveglio;
    private SharedPreferences memoria;
    private Thread giro;

    private final HandlerThread filo = new HandlerThread("fotocamera");
    private CameraDevice camera;
    private ImageReader lettore;
    private volatile AudioRecord microfono;
    private volatile byte[] foto;
    private long ultimaFoto;
    private final ByteArrayOutputStream audio = new ByteArrayOutputStream();

    static void spegniSubito() {
        Telecamera t = viva;
        if (t != null) t.spegni();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        viva = this;
        memoria = getSharedPreferences("pannello", MODE_PRIVATE);
        pm = (PowerManager) getSystemService(POWER_SERVICE);
        sveglio = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "pannello:telecamera");
        sveglio.acquire(); // a schermo spento deve poter sentire Home Assistant; il telefono e' in carica
        filo.start();
        giro = new Thread("telecamera") {
            @Override
            public void run() { aspetta(); }
        };
        giro.start();
    }

    @Override
    public int onStartCommand(Intent i, int flag, int id) {
        startForeground(2, Notte.notifica(this, "telecamera", "Telecamera", "Telecamera pronta",
                "Si accende solo quando la guardi da Home Assistant"));
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent i) { return null; }

    @Override
    public void onDestroy() {
        finito = true;
        giro.interrupt();
        spegni();
        filo.quitSafely();
        viva = null;
        sveglio.release();
        super.onDestroy();
    }

    private void aspetta() {
        while (!finito) {
            String url = memoria.getString("casaUrl", null), chiave = memoria.getString("casaChiave", null);
            try {
                if (url == null) {
                    Thread.sleep(30000);
                } else if (Casa.qualcunoGuarda(url, chiave)) {
                    String motivo = riprendi(url, chiave);
                    if (motivo != null) Casa.finita(url, chiave, motivo);
                }
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) { // Home Assistant spento, in riavvio o senza la parte telecamera
                SystemClock.sleep(e instanceof Casa.Rifiuto ? 60000 : 5000);
            }
        }
    }

    /** Restituisce il motivo per cui si e' fermata, o null se non guarda piu' nessuno. */
    private String riprendi(String url, String chiave) throws Exception {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return "Sul telefono manca il permesso per fotocamera o microfono";
        }
        if (gradi() >= TROPPO_CALDO) return "Il telefono è troppo caldo, riprova più tardi";
        try {
            if (!mostraAvviso()) return "Il telefono non riesce a mostrare l'avviso, quindi non riprende";
            accendi();
            long inizio = SystemClock.elapsedRealtime(), ultima = inizio;
            while (!finito) {
                long ora = SystemClock.elapsedRealtime();
                if (!Pannello.avvisoVisto) return "Fermata dal telefono";
                if (guasto || ora - ultima > 8000) return "La fotocamera non risponde";
                if (ora - inizio > DURATA_MASSIMA) return "In pausa dopo 30 minuti, per non scaldare il telefono";
                if (gradi() >= TROPPO_CALDO) return "Fermata: il telefono è troppo caldo";
                byte[] f = foto, a;
                foto = null;
                synchronized (audio) {
                    a = audio.toByteArray();
                    audio.reset();
                }
                if (f != null) ultima = ora;
                if (!Casa.diretta(url, chiave, a, f == null ? new byte[0] : f)) return null;
                Thread.sleep(Math.max(1, OGNI - (SystemClock.elapsedRealtime() - ora)));
            }
            return null;
        } finally {
            spegni(); // prima si smette di riprendere, poi si toglie l'avviso
            Pannello p = Pannello.aperto;
            if (p != null) p.avvisa(false);
        }
    }

    @SuppressWarnings("deprecation")
    private boolean mostraAvviso() throws InterruptedException {
        pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "pannello:avviso").acquire(10000);
        for (int i = 0; i < 40; i++) {
            Pannello p = Pannello.aperto;
            if (p != null) p.avvisa(true);
            if (i == 8 && (p == null || !p.inVista)) { // c'e' un'altra app davanti: Android puo' rifiutare
                startActivity(new Intent(this, Pannello.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
            Thread.sleep(200);
            if (Pannello.avvisoVisto && pm.isInteractive()) return true;
        }
        return false;
    }

    private double gradi() {
        Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return b == null ? 0 : b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0;
    }

    private synchronized void accendi() throws Exception {
        if (!Pannello.avvisoVisto) return;
        guasto = false;
        foto = null;
        synchronized (audio) { audio.reset(); }
        final Handler h = new Handler(filo.getLooper());

        CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
        String scelta = null;
        for (String id : cm.getCameraIdList()) {
            Integer verso = cm.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING);
            if (verso != null && verso == CameraCharacteristics.LENS_FACING_FRONT) { scelta = id; break; }
        }
        if (scelta == null) { guasto = true; return; }
        final CameraCharacteristics c = cm.getCameraCharacteristics(scelta);
        final int sensore = c.get(CameraCharacteristics.SENSOR_ORIENTATION);
        Size misura = misura(c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                .getOutputSizes(ImageFormat.YUV_420_888));
        final ImageReader mioLettore = ImageReader.newInstance(misura.getWidth(), misura.getHeight(),
                ImageFormat.YUV_420_888, 2);
        lettore = mioLettore;
        mioLettore.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() {
            @Override
            public void onImageAvailable(ImageReader r) {
                try (Image i = r.acquireLatestImage()) {
                    long ora = SystemClock.elapsedRealtime();
                    if (i == null || ora - ultimaFoto < OGNI - 10) return;
                    ultimaFoto = ora;
                    foto = jpeg(i, sensore);
                } catch (IllegalStateException chiusa) { /* si sta spegnendo */ }
            }
        }, h);

        cm.openCamera(scelta, new CameraDevice.StateCallback() {
            @Override
            public void onOpened(CameraDevice d) {
                synchronized (Telecamera.this) {
                    if (lettore != mioLettore) { d.close(); return; } // spenta nel frattempo
                    camera = d;
                    try {
                        avvia(d, c, h);
                    } catch (Exception e) {
                        Log.w("Pannello", e);
                        guasto = true;
                    }
                }
            }

            @Override
            public void onDisconnected(CameraDevice d) { d.close(); guasto = true; }

            @Override
            public void onError(CameraDevice d, int errore) {
                Log.w("Pannello", "fotocamera: errore " + errore);
                d.close();
                guasto = true;
            }
        }, h);
        ascolta();
    }

    private void avvia(final CameraDevice d, final CameraCharacteristics c, final Handler h) throws Exception {
        final CaptureRequest.Builder r = d.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
        r.addTarget(lettore.getSurface());
        // Poche immagini al secondo: meno calore, e al buio ogni immagine prende piu' luce.
        Range<Integer> ritmo = null;
        for (Range<Integer> x : c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)) {
            if (x.getUpper() >= 10 && (ritmo == null || x.getUpper() < ritmo.getUpper()
                    || x.getUpper().equals(ritmo.getUpper()) && x.getLower() < ritmo.getLower())) ritmo = x;
        }
        if (ritmo != null) r.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, ritmo);
        d.createCaptureSession(Arrays.asList(lettore.getSurface()), new CameraCaptureSession.StateCallback() {
            @Override
            public void onConfigured(CameraCaptureSession s) {
                try {
                    s.setRepeatingRequest(r.build(), null, h);
                } catch (Exception e) {
                    Log.w("Pannello", e);
                    guasto = true;
                }
            }

            @Override
            public void onConfigureFailed(CameraCaptureSession s) { guasto = true; }
        }, h);
    }

    /** La piu' grande fino a 1280x720. */
    private static Size misura(Size[] tutte) {
        Size meglio = null;
        for (Size s : tutte) {
            if (s.getWidth() > 1280 || s.getHeight() > 720) continue;
            if (meglio == null || s.getWidth() * s.getHeight() > meglio.getWidth() * meglio.getHeight()) meglio = s;
        }
        return meglio == null ? tutte[tutte.length - 1] : meglio;
    }

    @SuppressWarnings("deprecation")
    private byte[] jpeg(Image i, int sensore) {
        int schermo = ((WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRotation() * 90;
        int gira = (sensore + schermo) % 360; // vale per la fotocamera frontale
        int w = i.getWidth(), h = i.getHeight();
        Immagine.Piano[] p = new Immagine.Piano[3];
        for (int n = 0; n < 3; n++) {
            Image.Plane piano = i.getPlanes()[n];
            ByteBuffer b = piano.getBuffer();
            byte[] dati = new byte[b.remaining()];
            b.get(dati);
            p[n] = new Immagine.Piano(dati, piano.getRowStride(), piano.getPixelStride());
        }
        byte[] nv21 = Immagine.nv21(p[0], p[1], p[2], w, h, gira);
        boolean inPiedi = gira % 180 != 0;
        int largo = inPiedi ? h : w, alto = inPiedi ? w : h;
        ByteArrayOutputStream fuori = new ByteArrayOutputStream(150000);
        new YuvImage(nv21, ImageFormat.NV21, largo, alto, null).compressToJpeg(new Rect(0, 0, largo, alto), 70, fuori);
        return fuori.toByteArray();
    }

    private void ascolta() {
        int minimo = AudioRecord.getMinBufferSize(CAMPIONI, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT);
        final AudioRecord m = new AudioRecord(MediaRecorder.AudioSource.MIC, CAMPIONI,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(minimo, CAMPIONI));
        if (m.getState() != AudioRecord.STATE_INITIALIZED) {
            Log.w("Pannello", "microfono non disponibile"); // il video va avanti lo stesso
            m.release();
            return;
        }
        microfono = m;
        m.startRecording();
        new Thread("microfono") {
            @Override
            public void run() {
                byte[] b = new byte[CAMPIONI / 10]; // 50 ms
                for (int n; microfono == m && (n = m.read(b, 0, b.length)) > 0; ) {
                    synchronized (audio) {
                        if (audio.size() > CAMPIONI * 4) audio.reset(); // 2 secondi in ritardo: meglio saltare
                        audio.write(b, 0, n);
                    }
                }
                m.release();
            }
        }.start();
    }

    private synchronized void spegni() {
        AudioRecord m = microfono;
        microfono = null;
        if (m != null) {
            try { m.stop(); } catch (IllegalStateException giaFermo) { /* va bene cosi' */ }
        }
        if (camera != null) camera.close();
        camera = null;
        if (lettore != null) lettore.close();
        lettore = null;
        foto = null;
        synchronized (audio) { audio.reset(); }
    }
}
