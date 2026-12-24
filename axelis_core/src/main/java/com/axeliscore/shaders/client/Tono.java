package com.axeliscore.shaders.client;

/** El color de los shaders propios (uno solo para todas las calidades). Van en rojo, verde y azul: 1 = sin cambio. */
final class Tono {
    /** El sol (dorado), el cielo (lo que queda en la sombra, azulado) y las antorchas. */
    static final float[] SOL = {0.93F, 0.78F, 0.55F}, CIELO = {0.45F, 0.50F, 0.64F}, BLOQUE = {1.12F, 0.92F, 0.67F};
    static final float RESPLANDOR = 0.74F, NEBLINA = 0.62F, RAYOS = 0.85F, EXPOSICION = 1.02F, SATURACION = 1.13F, CONTRASTE = 1.07F, VINETA = 0.20F;
    /** De qué color se tiñe lo oscuro y lo claro al final. */
    static final float[] SOMBRAS = {0.98F, 0.98F, 1.045F}, LUCES = {1.035F, 1.0F, 0.95F};

    private Tono() {
    }
}
