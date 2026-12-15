package com.vivanetpay.voice;

/**
 * Sonido corto de caja registradora ("ding-ding") generado en memoria: dos campanadas con su armónico y caída
 * exponencial. No necesita archivos de audio.
 */
final class Chime {
    static final float RATE = 22_050f;

    private Chime() {
    }

    /** PCM 16 bits mono, little-endian. */
    static byte[] pcm() {
        double[] a = bell(1568.0, 0.16);  // sol
        double[] b = bell(2093.0, 0.55);  // do agudo
        int gap = (int) (RATE * 0.02);
        int n = a.length + gap + b.length;
        byte[] out = new byte[n * 2];
        for (int i = 0; i < n; i++) {
            double v = i < a.length ? a[i] : i >= a.length + gap ? b[i - a.length - gap] : 0;
            short s = (short) Math.round(Math.max(-1, Math.min(1, v)) * 0.6 * Short.MAX_VALUE);
            out[2 * i] = (byte) (s & 0xff);
            out[2 * i + 1] = (byte) ((s >> 8) & 0xff);
        }
        return out;
    }

    private static double[] bell(double freq, double seconds) {
        int n = (int) (RATE * seconds);
        double[] v = new double[n];
        for (int i = 0; i < n; i++) {
            double t = i / RATE;
            double attack = Math.min(1, t / 0.004);
            double decay = Math.exp(-t * 7);
            v[i] = attack * decay * (0.75 * Math.sin(2 * Math.PI * freq * t) + 0.25 * Math.sin(2 * Math.PI * freq * 2.76 * t));
        }
        return v;
    }
}
