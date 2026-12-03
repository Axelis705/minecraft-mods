package com.casino.game;

import java.util.Random;

/**
 * Reglas de la máquina de garra (sala recreativa del casino Divertido). Todo en coordenadas del foso, en bloques, con el centro de la
 * máquina en (0, 0): x hacia la derecha del jugador y z hacia el jugador (el frente). Sin nada de Minecraft: se prueba sola
 * ({@code tests/ClawTest}).
 * <ul>
 *   <li>Cuesta 1 moneda arcade. Tienes {@link #MOVE_TICKS} para mover la garra; al acabarse, baja sola.</li>
 *   <li>Al bajar, agarra el premio más cercano con una probabilidad que depende de qué tan centrada quedó y del tipo de premio.</li>
 *   <li>Al subir se le puede resbalar. Si llega a la boca (esquina del frente a la izquierda), el premio es tuyo.</li>
 * </ul>
 */
public final class ClawRules {
    /** Hasta dónde llega la garra desde el centro (bloques). */
    public static final float RANGE = 0.30F;
    /** Velocidad de la garra (bloques por tick) mientras la mueves, y cuando lleva el premio a la boca. */
    public static final float SPEED = 0.018F;
    public static final float CARRY_SPEED = 0.03F;
    /** Tiempo para mover (ticks). */
    public static final int MOVE_TICKS = 15 * 20;
    /** Bajar, cerrar, subir y soltar (ticks). */
    public static final int DOWN_TICKS = 22;
    public static final int GRAB_TICKS = 12;
    public static final int UP_TICKS = 22;
    public static final int DROP_TICKS = 14;
    /** La boca donde se sueltan los premios. */
    public static final float CHUTE_X = -0.22F;
    public static final float CHUTE_Z = 0.22F;
    public static final float CHUTE_R = 0.09F;
    /** A partir de qué distancia del centro de un premio ya no lo agarra. */
    public static final float REACH = 0.15F;

    /** Tipos de premio: cápsula chica, mediana, grande, dorada y el premio especial del dueño. */
    public static final int SMALL = 0;
    public static final int MEDIUM = 1;
    public static final int BIG = 2;
    public static final int GOLD = 3;
    public static final int SPECIAL = 4;
    public static final int KINDS = 5;
    /** Boletos de cada uno (el especial da su objeto y estos boletos). */
    public static final int[] TICKETS = {5, 9, 18, 60, 8};
    /** Radio (para dibujar y para no encimarlos). */
    public static final float[] RADIUS = {0.055F, 0.065F, 0.075F, 0.065F, 0.08F};
    /** Mejor probabilidad de agarrarlo (bien centrado) y de que se resbale al subir. */
    public static final float[] GRIP = {0.80F, 0.70F, 0.55F, 0.42F, 0.34F};
    public static final float[] SLIP = {0.12F, 0.18F, 0.26F, 0.40F, 0.38F};
    /** Qué tan seguido sale cada uno al rellenar (el especial no sale al azar). */
    public static final int[] WEIGHT = {50, 30, 15, 5, 0};
    /** Cuántos premios hay en el foso. */
    public static final int FULL = 18;
    public static final int MIN = 12;

    private ClawRules() {
    }

    public static float clamp(float v) {
        return Math.max(-RANGE, Math.min(RANGE, v));
    }

    /** ¿Está en la boca (ahí no se ponen premios)? */
    public static boolean inChute(float x, float z, float pad) {
        return Math.abs(x - CHUTE_X) < CHUTE_R + pad && Math.abs(z - CHUTE_Z) < CHUTE_R + pad;
    }

    /** Un tipo de premio al azar según {@link #WEIGHT}. */
    public static int randomKind(Random r) {
        int total = 0;
        for (int w : WEIGHT) {
            total += w;
        }
        int k = r.nextInt(total);
        for (int i = 0; i < KINDS; i++) {
            k -= WEIGHT[i];
            if (k < 0) {
                return i;
            }
        }
        return SMALL;
    }

    /**
     * Un lugar libre en el foso para un premio de radio {@code rad}, lejos de la boca y de los demás ({@code xs}, {@code zs}, {@code rs}
     * con {@code n} premios). Si no hay, uno al azar.
     */
    public static float[] freeSpot(Random r, float rad, float[] xs, float[] zs, float[] rs, int n) {
        float lim = RANGE + 0.04F - rad;
        float bx = 0, bz = 0;
        for (int tries = 0; tries < 60; tries++) {
            float x = (r.nextFloat() * 2 - 1) * lim;
            float z = (r.nextFloat() * 2 - 1) * lim;
            bx = x;
            bz = z;
            if (inChute(x, z, rad + 0.02F)) {
                continue;
            }
            boolean ok = true;
            for (int i = 0; i < n && ok; i++) {
                float dx = xs[i] - x, dz = zs[i] - z;
                float min = rs[i] + rad - 0.015F;
                ok = dx * dx + dz * dz >= min * min;
            }
            if (ok) {
                return new float[]{x, z};
            }
        }
        return new float[]{bx, bz};
    }

    /** Probabilidad de agarrar un premio de este tipo si la garra quedó a {@code d} bloques de su centro. */
    public static float gripChance(int kind, float d) {
        float t = 1 - d / REACH;
        if (t <= 0) {
            return 0;
        }
        return GRIP[kind] * (float) Math.pow(t, 1.4);
    }

    /** El premio que alcanza la garra en (x, z): el que tenga más probabilidad de agarrarse (-1 si ninguno). */
    public static int target(float x, float z, int[] kinds, float[] xs, float[] zs, int n) {
        int best = -1;
        float bp = 0;
        for (int i = 0; i < n; i++) {
            float dx = xs[i] - x, dz = zs[i] - z;
            float p = gripChance(kinds[i], (float) Math.sqrt(dx * dx + dz * dz));
            if (p > bp) {
                bp = p;
                best = i;
            }
        }
        return best;
    }

    /** Resultado de una bajada: -1 no agarró nada; si no, en qué tick de la subida se resbala (o {@link #UP_TICKS} + 1 si no se resbala). */
    public static int[] attempt(Random r, float x, float z, int[] kinds, float[] xs, float[] zs, int n) {
        int t = target(x, z, kinds, xs, zs, n);
        if (t < 0) {
            return new int[]{-1, 0};
        }
        float dx = xs[t] - x, dz = zs[t] - z;
        if (r.nextFloat() >= gripChance(kinds[t], (float) Math.sqrt(dx * dx + dz * dz))) {
            return new int[]{-1, 0};
        }
        int slipAt = r.nextFloat() < SLIP[kinds[t]] ? 4 + r.nextInt(UP_TICKS - 6) : UP_TICKS + 1;
        return new int[]{t, slipAt};
    }

    /** Altura de la garra (0 arriba, 1 abajo) según la fase y los ticks que lleva en ella. */
    public static float drop(int phase, int t) {
        return switch (phase) {
            case 2 -> ease(Math.min(1F, t / (float) DOWN_TICKS));
            case 3 -> 1F;
            case 4 -> 1F - ease(Math.min(1F, t / (float) UP_TICKS));
            default -> 0F;
        };
    }

    /** Qué tan cerrada está la garra (0 abierta, 1 cerrada). */
    public static float close(int phase, int t) {
        return switch (phase) {
            case 3 -> Math.min(1F, t / (GRAB_TICKS * 0.6F));
            case 4, 5 -> 1F;
            case 6 -> 1F - Math.min(1F, t / 5F);
            default -> 0F;
        };
    }

    private static float ease(float t) {
        return t * t * (3 - 2 * t);
    }
}
