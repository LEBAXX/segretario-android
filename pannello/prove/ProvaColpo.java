package it.segretario.pannello;

/** javac -d /tmp/x src/it/segretario/pannello/Colpo.java prove/ProvaColpo.java && java -cp /tmp/x it.segretario.pannello.ProvaColpo */
public class ProvaColpo {
    static Colpo c = new Colpo();
    static long t = 0;
    static java.util.Random r = new java.util.Random(1);

    /** forza: ampiezza iniziale; smorza: ms in cui cala; gradi: inclinazione raggiunta alla fine. */
    static int per(int ms, double forza, double smorza, double gradi) {
        int colpi = 0;
        for (int i = 0; i < ms / 5; i++, t += 5) {
            double f = forza * Math.exp(-i * 5 / smorza) * Math.cos(i * 1.3), a = Math.toRadians(gradi * i * 5 / ms);
            if (c.misura(r.nextGaussian() * .03, 9.81 * Math.cos(a) + r.nextGaussian() * .03,
                    9.81 * Math.sin(a) + f + r.nextGaussian() * .03, t)) colpi++;
        }
        return colpi;
    }
    static void deve(int atteso, int avuto, String cosa) {
        if (atteso != avuto) throw new AssertionError(cosa + ": " + avuto);
        System.out.println("ok  " + cosa);
    }
    public static void main(String[] x) {
        deve(0, per(3600000, 0, 1, 0), "un'ora fermo al muro: niente");
        deve(1, per(1000, 2, 25, 0), "tocco deciso");
        deve(1, per(1000, 1, 25, 0), "tocco leggero");
        deve(0, per(1000, 0.3, 40, 0), "passi in casa");
        deve(0, per(4000, 1, 900, 0), "vibrazione lunga");
        c.ricomincia();
        deve(0, per(400, 3, 25, 0), "appena partito non si fida");
    }
}
