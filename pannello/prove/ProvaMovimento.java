package it.segretario.pannello;

/** javac -d /tmp/x src/it/segretario/pannello/Movimento.java prove/ProvaMovimento.java && java -cp /tmp/x it.segretario.pannello.ProvaMovimento */
public class ProvaMovimento {
    static Movimento m = new Movimento();
    static long t = 0;
    static java.util.Random r = new java.util.Random(1);

    static void per(int ms, double gradi, double tremolio) {
        for (int i = 0; i < ms / 60; i++, t += 60) {
            double a = Math.toRadians(gradi);
            m.misura(r.nextGaussian() * tremolio, 9.81 * Math.cos(a) + r.nextGaussian() * tremolio,
                    9.81 * Math.sin(a) + r.nextGaussian() * tremolio, t);
        }
    }
    static void deve(boolean atteso, String cosa) {
        if (m.inMano != atteso) throw new AssertionError(cosa);
        System.out.println("ok  " + cosa);
    }
    public static void main(String[] x) {
        per(10000, 0, 0.03); deve(false, "al muro resta a riposo");
        per(300, 0, 1.0); per(3000, 0, 0.03); deve(false, "una porta che sbatte non lo apre");
        per(1500, 40, 0.4); deve(true, "preso in mano");
        per(20000, 45, 0.3); deve(true, "resta in mano mentre lo usi");
        per(5000, 0, 0.03); deve(false, "rimesso al muro");
        per(1500, 30, 0.4); deve(true, "ripreso in mano");
        per(6000, 90, 0.03); deve(false, "appoggiato sul tavolo");
    }
}
