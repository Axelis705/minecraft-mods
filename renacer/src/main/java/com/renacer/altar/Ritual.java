package com.renacer.altar;

/**
 * Los tiempos del ritual del Altar del Renacer (en ticks, 20 por segundo). El servidor toca los sonidos y hace renacer al jugador;
 * el cliente dibuja todo a partir de estos mismos tiempos.
 */
public final class Ritual {
    private Ritual() {
    }

    /** La reliquia sube del cuenco y las runas se encienden. */
    public static final int ENCIENDE = 0;
    /** El círculo de runas se abre en el suelo. */
    public static final int CIRCULO = 20, CIRCULO_FIN = 70;
    /** Las almas llegan en espiral. */
    public static final int ALMAS = 45, ALMAS_FIN = 175;
    /** Baja el rayo de luz del cielo. */
    public static final int RAYO = 90, RAYO_FIN = 236;
    /** Se abre el portal. */
    public static final int PORTAL = 135;
    /** El cuerpo sale del suelo hecho de luz. */
    public static final int CUERPO = 165;
    /** ¡Renace! (destello y onda). */
    public static final int RENACE = 236;
    /** Se apaga todo. */
    public static final int FIN = 290;
    /** La cámara del alma da vueltas al altar desde aquí hasta {@link #RENACE}. */
    public static final int CAMARA = 8;

    /** 0..1 entre a y b (con suavizado). */
    public static float entre(float t, float a, float b) {
        if (t <= a) {
            return 0F;
        }
        if (t >= b) {
            return 1F;
        }
        float x = (t - a) / (b - a);
        return x * x * (3 - 2 * x);
    }

    /** 0..1 sin suavizar. */
    public static float lineal(float t, float a, float b) {
        return t <= a ? 0F : t >= b ? 1F : (t - a) / (b - a);
    }
}
