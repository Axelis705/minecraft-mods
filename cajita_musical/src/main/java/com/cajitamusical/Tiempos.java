package com.cajitamusical;

/** Los tiempos y las medidas de la historia, iguales para el servidor y los clientes (segundos y bloques). */
public final class Tiempos {
    private Tiempos() {
    }

    /** La tapa tarda en abrirse; cuándo sale la ola y cuánto tarda en llegar a la orilla. */
    public static final float TAPA = 1.5F, OLA = 2.0F, OLA_DURA = 6.6F, RADIO = 40;
    /** Desde cuándo se puede empezar a armar el camino. */
    public static final float CAMINO = 6.5F;
    /** El largo del camino, y a qué altura queda cada recuerdo. */
    public static final float LARGO = 34;
    public static final float[] RECUERDO = {10, 18, 26};
    /** Al cerrar. */
    public static final float CIERRA = 2.6F;

    /** Hasta dónde llegó la ola a los {@code t} segundos de abrir: empieza lenta, acelera y termina suave. */
    public static float radio(float t) {
        float k = Math.max(0, Math.min(1, (t - OLA) / OLA_DURA));
        k = (float) Math.pow(k, 1.18);
        return RADIO * k * k * (3 - 2 * k);
    }

    private static final float[] LLEGA = new float[401];

    static {
        int j = 0;
        for (int i = 0; i <= 400; i++) {
            while (j < 6600 && radio(OLA + OLA_DURA * j / 6600F) < i * RADIO / 400F) {
                j++;
            }
            LLEGA[i] = OLA + OLA_DURA * j / 6600F;
        }
    }

    /** A qué segundo pasa la ola por ahí. */
    public static float llega(double d) {
        float i = (float) Math.min(400, d / RADIO * 400);
        int a = (int) i;
        return a >= 400 ? LLEGA[400] : LLEGA[a] + (LLEGA[a + 1] - LLEGA[a]) * (i - a);
    }

    /** De 0 a 1 entre dos momentos, con arranque y frenado suaves. */
    public static float suave(float a, float b, float t) {
        t = Math.max(0, Math.min(1, (t - a) / (b - a)));
        return t * t * t * (t * (t * 6 - 15) + 10);
    }
}
