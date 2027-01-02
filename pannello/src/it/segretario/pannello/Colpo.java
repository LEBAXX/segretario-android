package it.segretario.pannello;

/**
 * Sente un dito che picchietta sul telefono a schermo spento, quando il vetro non sente il tocco.
 * Un tocco e' uno scatto secco dell'accelerometro che si spegne subito; un movimento lungo non lo e'.
 */
class Colpo {
    static final double SOGLIA = 0.6;     // m/s2, da regolare sul telefono
    static final long QUIETE = 80;        // ms di calma che chiudono lo scatto
    static final long DURATA = 500;       // ms: oltre non e' piu' un tocco

    double soglia = SOGLIA;
    /** Forza dell'ultimo scatto finito, per la taratura. */
    double picco;
    private double[] media;
    private double massimo;
    private long inizio = -1, ultimo;
    private int campioni;

    void ricomincia() { media = null; inizio = -1; campioni = 0; }

    /** Restituisce true quando e' appena finito un tocco. t in millisecondi. */
    boolean misura(double x, double y, double z, long t) {
        double[] a = {x, y, z};
        if (media == null) media = a.clone();
        double scarto = 0;
        for (int i = 0; i < 3; i++) {
            scarto = Math.max(scarto, Math.abs(a[i] - media[i]));
            media[i] += 0.05 * (a[i] - media[i]);
        }
        if (campioni < 100) { campioni++; return false; } // la media non e' ancora buona
        if (scarto > soglia / 3) {
            if (inizio < 0) { inizio = t; massimo = 0; }
            ultimo = t;
            massimo = Math.max(massimo, scarto);
        } else if (inizio >= 0 && t - ultimo >= QUIETE) {
            long durata = ultimo - inizio;
            picco = massimo;
            inizio = -1;
            return picco >= soglia && durata <= DURATA;
        }
        return false;
    }
}
