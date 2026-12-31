package it.segretario.pannello;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.content.pm.ActivityInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.BatteryManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.io.File;
import java.io.RandomAccessFile;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

/** Pannello da muro: una pagina locale a tutto schermo, sempre accesa. */
public class Pannello extends Activity implements SensorEventListener {
    private static final String PAGINA = "file:///android_asset/index.html";
    private WebView web;
    private SharedPreferences memoria;
    /** In comune con Notte, che lo segue a schermo spento. */
    static final Movimento movimento = new Movimento();
    static volatile Pannello aperto;
    /** Vero solo mentre "Telecamera attiva" e' davvero disegnato sullo schermo: senza, niente riprese. */
    static volatile boolean avvisoVisto;
    private TextView avviso;
    volatile boolean inVista;
    private boolean buioChiesto;
    private float luceChiesta = 0.35f;
    private final ExecutorService fuori = Executors.newCachedThreadPool();

    @Override
    protected void onCreate(Bundle stato) {
        super.onCreate(stato);
        aperto = this;
        memoria = getSharedPreferences("pannello", MODE_PRIVATE);
        leggiLuogo(getIntent());

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
        // Usa anche la striscia della fotocamera (campo presente da Android 9).
        try {
            WindowManager.LayoutParams p = getWindow().getAttributes();
            WindowManager.LayoutParams.class.getField("layoutInDisplayCutoutMode").setInt(p, 1);
            getWindow().setAttributes(p);
        } catch (Exception senzaRitaglio) { /* Android 8: niente da fare */ }

        web = new WebView(this);
        web.setBackgroundColor(0xFF0A0E17);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setTextZoom(100);
        web.setVerticalScrollBarEnabled(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String url) {
                return true; // il pannello non naviga da nessuna parte
            }
        });
        web.addJavascriptInterface(new Telefono(), "Telefono");
        FrameLayout tutto = new FrameLayout(this);
        tutto.addView(web);
        tutto.addView(creaAvviso());
        setContentView(tutto);
        web.loadUrl(PAGINA);
        schermoIntero();
    }

    @Override
    protected void onResume() {
        super.onResume();
        inVista = true;
        avviso.invalidate();
        startService(new Intent(this, Telecamera.class));
        importaCasa();
        pagina("window.risveglio && risveglio()");
        SensorManager sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        sm.registerListener(this, sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
                SensorManager.SENSOR_DELAY_UI);
    }

    @Override
    protected void onPause() {
        super.onPause();
        inVista = false;
        avvisoVisto = false;
        Telecamera.spegniSubito(); // l'avviso non si vede piu': basta riprendere
        ((SensorManager) getSystemService(SENSOR_SERVICE)).unregisterListener(this);
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        if (movimento.misura(e.values[0], e.values[1], e.values[2], e.timestamp / 1000000L)) {
            pagina("inMano(" + movimento.inMano + ")");
        }
    }

    @Override
    public void onAccuracyChanged(Sensor s, int precisione) { }

    /** Sta sopra la pagina e non dipende da lei, cosi' un errore nella pagina non puo' nasconderlo. */
    private View creaAvviso() {
        avviso = new TextView(this) {
            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                if (inVista) avvisoVisto = true;
            }
        };
        float dp = getResources().getDisplayMetrics().density;
        android.text.SpannableString testo = new android.text.SpannableString("\u25CF  Telecamera attiva");
        testo.setSpan(new android.text.style.ForegroundColorSpan(0xFFFF3B30), 0, 1, 0);
        avviso.setText(testo);
        avviso.setTextColor(Color.WHITE);
        avviso.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 18);
        avviso.setPadding((int) (18 * dp), (int) (8 * dp), (int) (18 * dp), (int) (8 * dp));
        GradientDrawable sfondo = new GradientDrawable();
        sfondo.setColor(0xF0201014);
        sfondo.setStroke((int) dp, 0xFFFF3B30);
        sfondo.setCornerRadius(24 * dp);
        avviso.setBackground(sfondo);
        avviso.setVisibility(View.GONE);
        FrameLayout.LayoutParams dove = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        dove.topMargin = (int) (6 * dp);
        avviso.setLayoutParams(dove);
        return avviso;
    }

    void avvisa(final boolean attiva) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (!attiva) avvisoVisto = false;
                avviso.setVisibility(attiva ? View.VISIBLE : View.GONE);
                avviso.invalidate();
                regolaSchermo();
            }
        });
    }

    /** Con la telecamera attiva lo schermo resta acceso e leggibile, anche di notte o col telefono caldo. */
    private void regolaSchermo() {
        boolean attiva = avviso.getVisibility() == View.VISIBLE;
        if (buioChiesto && !attiva) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams p = getWindow().getAttributes();
        p.screenBrightness = Math.max(attiva ? 0.35f : 0.01f, Math.min(1f, luceChiesta));
        getWindow().setAttributes(p);
    }

    void pagina(final String js) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() { web.evaluateJavascript(js, null); }
        });
    }

    /** Il file lo scrive collega-casa.ps1. Si legge una volta, poi si cancella. */
    private void importaCasa() {
        File f = new File(getExternalFilesDir(null), "casa.json");
        if (!f.exists()) return;
        try {
            RandomAccessFile r = new RandomAccessFile(f, "r");
            byte[] b = new byte[(int) r.length()];
            r.readFully(b);
            r.close();
            JSONObject o = new JSONObject(new String(b, "UTF-8").trim());
            memoria.edit().putString("casaUrl", o.getString("url").replaceAll("/+$", ""))
                    .putString("casaChiave", o.getString("chiave")).apply();
        } catch (Exception fileSbagliato) { /* resta il collegamento di prima */ }
        f.delete();
    }

    /** adb shell am start -n .../.Pannello --es luogo "Roma" --es lat 41.9 --es lon 12.5 */
    private void leggiLuogo(Intent i) {
        if (i == null || i.getStringExtra("luogo") == null) return;
        try {
            double lat = Double.parseDouble(i.getStringExtra("lat"));
            double lon = Double.parseDouble(i.getStringExtra("lon"));
            memoria.edit().putString("luogo", i.getStringExtra("luogo"))
                    .putString("lat", "" + lat).putString("lon", "" + lon).apply();
        } catch (Exception datiSbagliati) { /* resta il luogo di prima */ }
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (i.getBooleanExtra("provaNotte", false)) Notte.provaFino = System.currentTimeMillis() + 180000;
        if (i.getStringExtra("luogo") != null) {
            leggiLuogo(i);
            web.reload();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean attiva) {
        super.onWindowFocusChanged(attiva);
        if (attiva) schermoIntero();
    }

    @Override
    protected void onDestroy() {
        if (aperto == this) aperto = null;
        super.onDestroy();
    }

    @Override
    public void onBackPressed() { /* il pannello resta aperto */ }

    private void schermoIntero() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    /** Quello che la pagina puo' chiedere al telefono (sola lettura, piu' la luminosita'). */
    private class Telefono {
        @JavascriptInterface
        public String luogo() throws Exception {
            JSONObject o = new JSONObject();
            if (memoria.contains("luogo")) {
                o.put("nome", memoria.getString("luogo", ""));
                o.put("lat", memoria.getString("lat", ""));
                o.put("lon", memoria.getString("lon", ""));
            }
            return o.toString();
        }

        @JavascriptInterface
        public String stato() throws Exception {
            JSONObject o = new JSONObject();
            Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (b != null) {
                o.put("gradi", b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0);
                o.put("carica", b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100
                        / Math.max(1, b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)));
                o.put("corrente", b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0);
            }
            NetworkInfo n = ((ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE))
                    .getActiveNetworkInfo();
            o.put("rete", n != null && n.isConnected());
            return o.toString();
        }

        /** Risponde chiamando casaRisposta(n, errore, testo). */
        @JavascriptInterface
        public void casaStati(int n) {
            chiediCasa(n, null, null, null);
        }

        @JavascriptInterface
        public void casaComando(int n, String entita, String servizio, String dati) {
            chiediCasa(n, entita, servizio, dati);
        }

        private void chiediCasa(final int n, final String entita, final String servizio, final String dati) {
            fuori.execute(new Runnable() {
                @Override
                public void run() {
                    String errore = "", testo = "";
                    String url = memoria.getString("casaUrl", null);
                    String chiave = memoria.getString("casaChiave", null);
                    try {
                        if (url == null) errore = "da collegare";
                        else if (entita != null) Casa.comanda(url, chiave, entita, servizio, dati);
                        else testo = Casa.stati(url, chiave);
                    } catch (Casa.Rifiuto e) {
                        errore = "rifiutato";
                    } catch (java.net.SocketTimeoutException e) {
                        errore = "tempo";
                    } catch (Exception e) {
                        errore = "non risponde";
                    }
                    pagina("casaRisposta(" + n + "," + JSONObject.quote(errore) + ","
                            + JSONObject.quote(testo) + ")");
                }
            });
        }

        /** A riposo sempre orizzontale (da qualunque lato); con i comandi segue come lo si tiene. */
        @JavascriptInterface
        public void ruota(final boolean libero) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    setRequestedOrientation(libero ? ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                            : ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                }
            });
        }

        @JavascriptInterface
        public boolean eNotte() { return Notte.eNotte(); }

        /**
         * notte: siamo nelle ore di buio; buio: adesso lo schermo va spento.
         * A schermo LCD il nero fa comunque luce: si lascia che Android lo spenga davvero.
         */
        @JavascriptInterface
        public void notte(final boolean notte, final boolean buio) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    buioChiesto = buio;
                    regolaSchermo();
                    Intent i = new Intent(Pannello.this, Notte.class);
                    if (notte) startService(i); else stopService(i); // il pannello e' in vista: si puo'
                }
            });
        }

        /** Luminosita' della sola finestra del pannello, da 0.01 a 1. */
        @JavascriptInterface
        public void luce(final float quanta) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    luceChiesta = quanta;
                    regolaSchermo();
                }
            });
        }
    }
}
