package it.segretario.pannello;

/** Raddrizza un'immagine della fotocamera e la mette in formato NV21, quello che sa comprimere Android. */
class Immagine {
    /** Un piano di colore: i suoi byte, quanto dista una riga dalla successiva e un punto dal successivo. */
    static class Piano {
        final byte[] b;
        final int riga, punto;
        Piano(byte[] b, int riga, int punto) { this.b = b; this.riga = riga; this.punto = punto; }
    }

    /** gradi: rotazione in senso orario, 0, 90, 180 o 270. Con 90 e 270 larghezza e altezza si scambiano. */
    static byte[] nv21(Piano y, Piano u, Piano v, int largo, int alto, int gradi) {
        byte[] fuori = new byte[largo * alto * 3 / 2];
        copia(y, largo, alto, gradi, fuori, 0, 1);
        copia(v, largo / 2, alto / 2, gradi, fuori, largo * alto, 2);
        copia(u, largo / 2, alto / 2, gradi, fuori, largo * alto + 1, 2);
        return fuori;
    }

    private static void copia(Piano p, int w, int h, int gradi, byte[] fuori, int inizio, int passo) {
        int base, dx, dy; // dove va il primo punto, e quanto ci si sposta per colonna e per riga
        switch (gradi) {
            case 90: base = h - 1; dx = h; dy = -1; break;
            case 180: base = w * h - 1; dx = -1; dy = -w; break;
            case 270: base = (w - 1) * h; dx = -h; dy = 1; break;
            default: base = 0; dx = 1; dy = w;
        }
        for (int r = 0; r < h; r++) {
            int da = r * p.riga, a = inizio + (base + r * dy) * passo;
            for (int c = 0; c < w; c++, da += p.punto, a += dx * passo) fuori[a] = p.b[da];
        }
    }
}
