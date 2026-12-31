package it.segretario.pannello;

import java.util.Arrays;

/** javac -d /tmp/p src/it/segretario/pannello/Immagine.java prove/ProvaImmagine.java && java -cp /tmp/p it.segretario.pannello.ProvaImmagine */
public class ProvaImmagine {
    public static void main(String[] a) {
        // 4x2, righe lunghe 5 (l'ultimo byte e' scarto), colori alternati come fa la fotocamera
        Immagine.Piano y = new Immagine.Piano(new byte[]{1, 2, 3, 4, 99, 5, 6, 7, 8, 99}, 5, 1);
        Immagine.Piano u = new Immagine.Piano(new byte[]{20, 99, 21}, 4, 2);
        Immagine.Piano v = new Immagine.Piano(new byte[]{30, 99, 31}, 4, 2);
        prova(Immagine.nv21(y, u, v, 4, 2, 0), 1, 2, 3, 4, 5, 6, 7, 8, 30, 20, 31, 21);
        prova(Immagine.nv21(y, u, v, 4, 2, 180), 8, 7, 6, 5, 4, 3, 2, 1, 31, 21, 30, 20);
        prova(Immagine.nv21(y, u, v, 4, 2, 90), 5, 1, 6, 2, 7, 3, 8, 4, 30, 20, 31, 21);
        prova(Immagine.nv21(y, u, v, 4, 2, 270), 4, 8, 3, 7, 2, 6, 1, 5, 31, 21, 30, 20);
        System.out.println("Immagine: tutto giusto");
    }

    private static void prova(byte[] avuto, int... atteso) {
        byte[] b = new byte[atteso.length];
        for (int i = 0; i < b.length; i++) b[i] = (byte) atteso[i];
        if (!Arrays.equals(avuto, b)) throw new AssertionError(Arrays.toString(avuto) + " invece di " + Arrays.toString(b));
    }
}
