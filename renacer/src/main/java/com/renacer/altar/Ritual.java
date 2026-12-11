package com.renacer.altar;

/**
 * Los tiempos del ritual del Altar del Renacer (en ticks, 20 por segundo). El servidor toca los sonidos y hace renacer al jugador; el
 * cliente dibuja todo a partir de estos mismos tiempos.
 *
 * <p>La historia: la reliquia (el alma) sube del cuenco, el círculo de runas se abre, llegan almas en espiral y baja un rayo del cielo;
 * entonces el aire se agrieta: se abre una grieta a otra dimensión (el infinito, lleno de estrellas), el alma entra en ella y de ahí sale
 * el cuerpo nuevo, primero hecho de luz y luego con su piel. La grieta se cierra de golpe detrás de él y ¡renace!
 */
public final class Ritual {
    private Ritual() {
    }

    /** La reliquia sube del cuenco y las runas se encienden. */
    public static final int ENCIENDE = 0;
    /** El círculo de runas se abre en el suelo. */
    public static final int CIRCULO = 20, CIRCULO_FIN = 70;
    /**
     * Si el alma se compró, antes del ritual va la ofrenda ({@link #OFRENDA} ticks, con el tiempo del ritual en negativo): el tótem sale
     * volando de la mano de quien pagó, llega sobre el cuenco en {@link #OFRENDA_LLEGA}, flota brillando, se agrieta y en
     * {@link #OFRENDA_ROMPE} se rompe en luz dorada que sube al cielo a llamar al alma.
     */
    public static final int OFRENDA = 40, OFRENDA_LLEGA = 18, OFRENDA_ROMPE = 34;
    /** Ya en el ritual de un alma comprada: su reliquia aparece muy arriba, en {@link #CAE} empieza a caer y llega al cuenco en {@link #LLEGA}. */
    public static final int CAE = 4, LLEGA = 28;
    /** Las almas llegan en espiral. */
    public static final int ALMAS = 45, ALMAS_FIN = 150;
    /** Baja el rayo de luz del cielo. */
    public static final int RAYO = 85, RAYO_FIN = 236;
    /** El aire se agrieta: aparece una línea de luz que crece. */
    public static final int GRIETA = 118;
    /** La grieta se abre: se ve la otra dimensión. */
    public static final int ABRE = 136;
    /** El alma (la reliquia) entra en la grieta. */
    public static final int ABSORBE = 150, ABSORBE_FIN = 164;
    /** El cuerpo nuevo sale de la grieta. */
    public static final int CUERPO = 164;
    /** La grieta se cierra detrás de él. */
    public static final int CIERRA = 226;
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

    /** Sale rápido y frena al final (0..1). */
    public static float frena(float t, float a, float b) {
        float x = lineal(t, a, b);
        return 1 - (1 - x) * (1 - x) * (1 - x);
    }
}
