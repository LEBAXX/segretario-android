package it.segretario.pannello;

/** Dall'accelerometro capisce se il telefono e' al suo posto o e' stato preso in mano. */
class Movimento {
    static final double ANGOLO_PRESA = 12;    // gradi rispetto alla posizione di riposo
    static final double TREMOLIO = 0.2;       // m/s2: sotto questo valore e' fermo
    static final long FERMO_PER = 3000;       // ms

    private double[] media, riposo;
    private long ultimoTremolio;
    boolean inMano;

    /** Restituisce true se inMano e' cambiato. */
    boolean misura(double x, double y, double z, long t) {
        double[] a = {x, y, z};
        if (media == null) {
            media = a.clone();
            ultimoTremolio = t;
        }
        double scarto = 0;
        for (int i = 0; i < 3; i++) {
            scarto = Math.max(scarto, Math.abs(a[i] - media[i]));
            media[i] += 0.2 * (a[i] - media[i]);
        }
        if (scarto > TREMOLIO) ultimoTremolio = t;

        boolean prima = inMano;
        if (t - ultimoTremolio >= FERMO_PER) {
            riposo = media.clone(); // appoggiato: questa e' la nuova posizione di riposo
            inMano = false;
        } else if (riposo != null && angolo(media, riposo) > ANGOLO_PRESA) {
            inMano = true;
        }
        return prima != inMano;
    }

    static double angolo(double[] a, double[] b) {
        double ab = 0, aa = 0, bb = 0;
        for (int i = 0; i < 3; i++) { ab += a[i] * b[i]; aa += a[i] * a[i]; bb += b[i] * b[i]; }
        if (aa == 0 || bb == 0) return 0;
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, ab / Math.sqrt(aa * bb)))));
    }
}
