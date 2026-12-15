package com.vivanetpay.voice;

/**
 * Importe en pesos escrito en palabras para la voz ("cuarenta mil pesos"). Las voces de Windows leen "40.000" como
 * "cuarenta punto cero cero cero" (toman el punto de miles como decimal), así que el anuncio nunca lleva cifras.
 */
public final class SpokenAmount {

    private static final String[] UNITS = {"", "un", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve",
        "diez", "once", "doce", "trece", "catorce", "quince", "dieciséis", "diecisiete", "dieciocho", "diecinueve",
        "veinte", "veintiún", "veintidós", "veintitrés", "veinticuatro", "veinticinco", "veintiséis", "veintisiete",
        "veintiocho", "veintinueve"};
    private static final String[] TENS = {"", "", "", "treinta", "cuarenta", "cincuenta", "sesenta", "setenta",
        "ochenta", "noventa"};
    private static final String[] HUNDREDS = {"", "ciento", "doscientos", "trescientos", "cuatrocientos", "quinientos",
        "seiscientos", "setecientos", "ochocientos", "novecientos"};

    private SpokenAmount() {
    }

    /** @return p. ej. "un peso", "cuarenta mil pesos", "un millón de pesos", "dos millones quinientos mil pesos". */
    public static String pesos(long amount) {
        if (amount < 0) {
            return "menos " + pesos(-amount);
        }
        if (amount == 0) {
            return "cero pesos";
        }
        if (amount == 1) {
            return "un peso";
        }
        boolean exactMillions = amount >= 1_000_000 && amount % 1_000_000 == 0;
        return words(amount) + (exactMillions ? " de pesos" : " pesos");
    }

    /** Número en palabras con apócope ("un", "veintiún"), como se dice antes de "pesos", "mil" o "millones". */
    static String words(long n) {
        if (n == 0) {
            return "cero";
        }
        StringBuilder sb = new StringBuilder();
        long millions = n / 1_000_000;
        long rest = n % 1_000_000;
        if (millions > 0) {
            sb.append(millions == 1 ? "un millón" : thousands(millions) + " millones");
        }
        if (rest > 0) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(thousands(rest));
        }
        return sb.toString();
    }

    /** 1..999.999 */
    private static String thousands(long n) {
        long th = n / 1000;
        long rest = n % 1000;
        StringBuilder sb = new StringBuilder();
        if (th > 0) {
            sb.append(th == 1 ? "mil" : below1000((int) th) + " mil");
        }
        if (rest > 0) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(below1000((int) rest));
        }
        return sb.toString();
    }

    /** 1..999 */
    private static String below1000(int n) {
        if (n == 100) {
            return "cien";
        }
        int h = n / 100;
        int rest = n % 100;
        StringBuilder sb = new StringBuilder(HUNDREDS[h]);
        if (rest > 0) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            if (rest < 30) {
                sb.append(UNITS[rest]);
            } else {
                sb.append(TENS[rest / 10]);
                if (rest % 10 > 0) {
                    sb.append(" y ").append(UNITS[rest % 10]);
                }
            }
        }
        return sb.toString();
    }
}
