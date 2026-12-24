package com.axeliscore.shaders.client;

/**
 * Los estilos de los shaders propios: los mismos efectos con otros colores. Los colores van en rojo, verde y azul (1 = sin cambio).
 */
public enum Estilo {
    /** Sol dorado y sombras azuladas, como una tarde de verano. */
    CALIDO("calido", v(0.80, 0.64, 0.42), v(0.44, 0.50, 0.64), v(1.12, 0.92, 0.66), 0.62F, 0.62F, 0.85F, 1.02F, 1.10F, 1.07F, v(0.98, 0.98, 1.04), v(1.045, 1.0, 0.94), 0.22F),
    /** Colores muy vivos, sombras moradas y mucho resplandor. */
    FANTASIA("fantasia", v(0.80, 0.60, 0.52), v(0.47, 0.46, 0.72), v(1.15, 0.84, 0.88), 1.0F, 0.80F, 1.1F, 1.03F, 1.30F, 1.05F, v(0.97, 0.94, 1.12), v(1.04, 0.99, 1.0), 0.30F),
    /** Parecido a la vida real: colores tranquilos y contraste suave. */
    NATURAL("natural", v(0.70, 0.64, 0.56), v(0.48, 0.52, 0.60), v(1.04, 0.95, 0.82), 0.42F, 0.45F, 0.55F, 1.0F, 1.0F, 1.04F, v(0.99, 1.0, 1.02), v(1.01, 1.0, 0.98), 0.12F);

    public final String clave;
    /** El color del sol, del cielo (lo que queda en la sombra) y de las antorchas. */
    final float[] sol, cielo, bloque;
    final float resplandor, neblina, rayos, exposicion, saturacion, contraste;
    /** De qué color se tiñe lo oscuro y lo claro al final. */
    final float[] sombras, luces;
    final float vineta;

    Estilo(String clave, float[] sol, float[] cielo, float[] bloque, float resplandor, float neblina, float rayos, float exposicion, float saturacion,
            float contraste, float[] sombras, float[] luces, float vineta) {
        this.clave = clave;
        this.sol = sol;
        this.cielo = cielo;
        this.bloque = bloque;
        this.resplandor = resplandor;
        this.neblina = neblina;
        this.rayos = rayos;
        this.exposicion = exposicion;
        this.saturacion = saturacion;
        this.contraste = contraste;
        this.sombras = sombras;
        this.luces = luces;
        this.vineta = vineta;
    }

    private static float[] v(double r, double g, double b) {
        return new float[]{(float) r, (float) g, (float) b};
    }
}
