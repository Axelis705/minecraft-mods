package com.axeliscore.shaders.client;

/**
 * El color de los shaders propios. Es el mismo en todas las calidades; lo que va en grupos de tres sube con cada una (patata, media, ultra).
 * Los colores van en rojo, verde y azul: 1 = sin cambio.
 */
final class Tono {
    /** El sol (dorado), el cielo (lo que queda en la sombra, azulado), las antorchas y la luna. */
    static final float[] SOL = {0.93F, 0.79F, 0.57F}, CIELO = {0.40F, 0.46F, 0.60F}, BLOQUE = {1.16F, 0.94F, 0.67F}, LUNA = {0.56F, 0.70F, 1.02F};
    static final float NEBLINA = 0.62F, RAYOS = 0.85F, EXPOSICION = 1.02F;
    /** Donde no hay cielo (Nether, End) todo es más oscuro: se abre el ojo. */
    static final float SIN_CIELO = 1.45F;
    static final float[] RESPLANDOR = {0.60F, 0.80F, 1.0F}, SATURACION = {1.05F, 1.06F, 1.07F}, CONTRASTE = {1.05F, 1.07F, 1.11F}, VINETA = {0.06F, 0.08F, 0.08F};
    /** Cuánto resplandece de más por la noche. */
    static final float[] DE_NOCHE = {1.6F, 2.2F, 2.9F};
    /** De qué color se tiñe lo oscuro y lo claro al final. */
    static final float[] SOMBRAS = {0.99F, 0.99F, 1.02F}, LUCES = {1.012F, 1.0F, 0.982F};

    // ---------------------------------------------------------------- (ultra) el cielo y el aire propios

    /** Hacia dónde está la estrella tapada del End, su luz y la de la nebulosa. */
    static final float[] ESTRELLA = {0.42F, 0.46F, -0.78F}, LUZ_END = {0.70F, 0.62F, 0.90F}, CIELO_END = {0.185F, 0.150F, 0.300F};

    /** Resplandor, exposición, color, contraste y viñeta de la calidad ultra. (lugar: 0 mundo normal, 1 Nether, 2 End, 3 otro) */
    static float[] ultra(int lugar, float deDia, float ojo) {
        return switch (lugar) {
            case 1 -> new float[]{0.95F, 1.45F, 1.02F, 1.10F, 0.12F};
            case 2 -> new float[]{0.85F, 1.22F, 1.12F, 1.10F, 0.18F};
            // en una cueva el ojo se abre; de noche también, un poco
            case 0 -> new float[]{0.60F + 1.4F * (1 - deDia), 1.00F + 0.26F * (1 - ojo) + 0.18F * (1 - deDia) * ojo, 1.06F, 1.11F, 0.07F};
            default -> new float[]{0.95F, 1.25F, 1.14F, 1.05F, 0.16F};
        };
    }

    /** El color del horizonte del cielo propio, sin mirar a ningún lado en especial (lo mismo que aireNormal en ax_cielo.glsl). */
    static float[] horizonte(float solY, float lluvia) {
        float t = Math.max(0, Math.min(1, (solY + 0.12F) / 0.36F)), dia = t * t * (3 - 2 * t);
        float n = (solY - 0.03F) / 0.17F, nar = (float) Math.exp(-n * n) * (1 - lluvia) * 0.92F;
        float[] noche = {0.045F, 0.075F, 0.155F}, claro = {0.60F, 0.785F, 0.94F}, tarde = {0.78F, 0.40F, 0.30F}, gris = {0.42F, 0.47F, 0.53F}, c = new float[3];
        for (int i = 0; i < 3; i++) {
            float v = noche[i] + (claro[i] - noche[i]) * dia;
            v += (tarde[i] - v) * nar;
            c[i] = v + (0.035F + (gris[i] - 0.035F) * dia - v) * lluvia * 0.92F;
        }
        return c;
    }

    /** Cuánto cambia el azul del cielo en esta zona frente al de siempre (hay biomas con cielo verde, rosa o gris). */
    static float[] tinte(float r, float g, float b) {
        float alto = Math.max(r, Math.max(g, b));
        if (alto < 0.25F) {
            return new float[]{1, 1, 1};
        }
        float k = Math.min(1, (alto - 0.25F) * 4);
        float[] base = {0.47F, 0.655F, 1F}, c = {r / alto, g / alto, b / alto};
        for (int i = 0; i < 3; i++) {
            c[i] = 1 + (Math.max(0.6F, Math.min(1.7F, c[i] / base[i])) - 1) * k;
        }
        return c;
    }

    /**
     * Dónde está la cámara dentro del dibujo de las nubes, la lava y las olas (se repite cada 65536 bloques, para que los números no
     * pierdan precisión lejos). El corte queda en los múltiplos impares de 32768: si estuviera en el 0, al cruzarlo (y casi todos los
     * mundos empiezan ahí) las nubes y la lava saltarían a otro dibujo.
     */
    static float enElDibujo(double x) {
        return (float) (x - Math.floor(x / 65536 + 0.5) * 65536);
    }

    /** El reloj de lo que se mueve, en segundos (vuelve a empezar cada 6 horas de juego seguido, sin perder precisión). */
    static float tiempo(long nanos) {
        return (float) (nanos % 21_600_000_000_000L / 1e9);
    }

    /** 256 x 256 puntos al azar: en el verde una rebanada de ruido y en el rojo la siguiente (ver ruido3 en ax_cielo.glsl). */
    static int[] ruido() {
        java.util.Random z = new java.util.Random(7);
        int[] a = new int[65536], c = new int[65536];
        for (int i = 0; i < a.length; i++) {
            a[i] = z.nextInt(256);
        }
        for (int y = 0; y < 256; y++) {
            for (int x = 0; x < 256; x++) {
                int esta = a[y * 256 + x], sigue = a[(y + 239 & 255) * 256 + (x + 37 & 255)];
                c[y * 256 + x] = 255 << 24 | esta << 16 | esta << 8 | sigue;
            }
        }
        return c;
    }

    /**
     * Desde dónde se dibuja el mapa de sombras: un punto fijo del mundo cerca del jugador, no el jugador mismo. Así, al caminar, las orillas de
     * las sombras se quedan quietas en vez de temblar con cada paso; solo se acomodan al cruzar de una casilla a otra.
     */
    static net.minecraft.world.phys.Vec3 ancla(net.minecraft.world.phys.Vec3 c) {
        return new net.minecraft.world.phys.Vec3(Math.floor(c.x / 8) * 8 + 4, Math.floor(c.y / 8) * 8 + 4, Math.floor(c.z / 8) * 8 + 4);
    }

    private Tono() {
    }
}
