package com.axeliscore.shaders.client;

/**
 * El color de los shaders propios. Es el mismo en todas las calidades; lo que va en grupos de tres sube con cada una (patata, media, ultra).
 * Los colores van en rojo, verde y azul: 1 = sin cambio.
 */
final class Tono {
    /** El sol (dorado), el cielo (lo que queda en la sombra, azulado), las antorchas y la luna. */
    static final float[] SOL = {0.95F, 0.79F, 0.55F}, CIELO = {0.45F, 0.51F, 0.66F}, BLOQUE = {1.16F, 0.94F, 0.67F}, LUNA = {0.56F, 0.70F, 1.02F};
    static final float NEBLINA = 0.62F, RAYOS = 0.85F, EXPOSICION = 1.02F;
    /** Donde no hay cielo (Nether, End) todo es más oscuro: se abre el ojo. */
    static final float SIN_CIELO = 1.45F;
    static final float[] RESPLANDOR = {0.60F, 0.80F, 1.0F}, SATURACION = {1.10F, 1.14F, 1.20F}, CONTRASTE = {1.05F, 1.07F, 1.11F}, VINETA = {0.12F, 0.18F, 0.20F};
    /** Cuánto resplandece de más por la noche. */
    static final float[] DE_NOCHE = {1.6F, 2.2F, 2.9F};
    /** De qué color se tiñe lo oscuro y lo claro al final. */
    static final float[] SOMBRAS = {0.98F, 0.98F, 1.045F}, LUCES = {1.035F, 1.0F, 0.95F};

    private Tono() {
    }
}
