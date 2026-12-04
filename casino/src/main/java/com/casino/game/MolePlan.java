package com.casino.game;

/**
 * "¡Golpea al topo!" (sala recreativa): cuándo y por dónde sale cada topo en un juego de 30 s. Todo sale de una semilla, así el servidor
 * y los clientes ven los mismos topos sin mandarlos uno por uno. Sin nada de Minecraft ({@code tests/MoleTest}).
 * <p>
 * Hay 9 agujeros (3 × 3). Los topos salen cada vez más seguido y duran menos; el topo dorado vale 3 y el erizo resta 2 (¡no le pegues!).
 * En los últimos 10 s ("¡FRENESÍ!") salen de dos en dos.
 */
public final class MolePlan {
    public static final int HOLES = 9;
    public static final int GAME_TICKS = 30 * 20;
    public static final int FINAL_TICKS = 10 * 20;
    /** Tipos de topo. */
    public static final int MOLE = 0, GOLD = 1, HEDGEHOG = 2;
    /** Lo que tarda en subir o bajar (ticks). */
    public static final int RISE = 3;
    /** Lo más que se guarda (un juego no llega a tanto). */
    public static final int MAX = 160;

    /** Una salida: agujero, tick en que empieza a subir, cuánto dura (ticks) y tipo. */
    public static final class Pop {
        public final int hole, start, dur, kind;

        Pop(int hole, int start, int dur, int kind) {
            this.hole = hole;
            this.start = start;
            this.dur = dur;
            this.kind = kind;
        }

        public int end() {
            return start + dur;
        }

        /** ¿Se le puede pegar en el tick t? (ya asomó y todavía no se esconde). */
        public boolean hittable(int t) {
            return t >= start + 1 && t < start + dur - 1;
        }

        /** Qué tanto asoma (0 a 1) en el tick t (con fracción). */
        public float up(double t) {
            double s = t - start;
            if (s <= 0 || s >= dur) {
                return 0;
            }
            if (s < RISE) {
                return (float) (s / RISE);
            }
            if (s > dur - RISE) {
                return (float) ((dur - s) / RISE);
            }
            return 1;
        }
    }

    private MolePlan() {
    }

    /** Columna (x: -1, 0, 1, de izquierda a derecha) y fila (z: -1 = el del fondo, 1 = el más cercano) del agujero. */
    public static int col(int hole) {
        return hole % 3 - 1;
    }

    public static int row(int hole) {
        return hole / 3 - 1;
    }

    /** Números al azar (SplitMix64): st[0] avanza y se devuelve un número bien mezclado. */
    private static long next(long[] st) {
        long z = st[0] += 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** Todos los topos de un juego. */
    public static Pop[] plan(long seed) {
        long[] st = {seed};
        long s;
        Pop[] out = new Pop[MAX];
        int n = 0;
        int[] busyUntil = new int[HOLES];
        int t = 6;
        while (t < GAME_TICKS - 6 && n < MAX - 2) {
            float f = t / (float) GAME_TICKS;
            boolean frenzy = t >= GAME_TICKS - FINAL_TICKS;
            int dur = Math.round(30 - 14 * f);           // de 1.5 s a 0.8 s
            int gap = Math.round(15 - 7 * f);            // de 0.75 s a 0.4 s entre topo y topo
            int count = frenzy ? 2 : 1;
            for (int k = 0; k < count; k++) {
                // un agujero libre (y distinto del anterior si se puede)
                int hole = -1;
                for (int tries = 0; tries < 12 && hole < 0; tries++) {
                    s = next(st);
                    int h = (int) Long.remainderUnsigned(s, HOLES);
                    if (busyUntil[h] <= t) {
                        hole = h;
                    }
                }
                if (hole < 0) {
                    continue;
                }
                s = next(st);
                int r = (int) Long.remainderUnsigned(s, 100);
                int kind = t > 60 && r < 11 ? HEDGEHOG : r >= 92 ? GOLD : MOLE;
                int d = kind == GOLD ? Math.max(12, dur - 8) : kind == HEDGEHOG ? dur + 4 : dur;
                out[n++] = new Pop(hole, t + k * 3, d, kind);
                busyUntil[hole] = t + k * 3 + d + 6;
            }
            s = next(st);
            t += gap + (int) Long.remainderUnsigned(s, 5) - 2;
        }
        Pop[] r = new Pop[n];
        System.arraycopy(out, 0, r, 0, n);
        return r;
    }

    /** Puntos de un golpe a ese tipo. */
    public static int points(int kind, boolean frenzy) {
        int p = kind == GOLD ? 3 : kind == HEDGEHOG ? -2 : 1;
        return frenzy && p > 0 ? p * 2 : p;
    }

    public static boolean frenzy(int t) {
        return t >= GAME_TICKS - FINAL_TICKS && t < GAME_TICKS;
    }

    /** Boletos por los puntos (1 moneda = 5 fichas, 1 boleto = 1 ficha). */
    public static int tickets(int points) {
        return points <= 0 ? 0 : Math.min(10, points / DIVISOR);
    }

    public static final int DIVISOR = 15;
}
