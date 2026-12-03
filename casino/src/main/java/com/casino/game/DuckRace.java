package com.casino.game;

import java.util.Random;

/**
 * Carrera de patos de hule (sala recreativa): 6 patos, cada uno con su color, su nombre chistoso y su multiplicador. Todo sale de una
 * semilla (servidor y clientes la calculan igual). Se apuesta con monedas arcade y se cobra en boletos: si gana tu pato, cada moneda
 * paga {@code 5 × multiplicador} boletos (la casa se queda con ~10 %). Sin nada de Minecraft ({@code tests/DuckRaceTest}).
 */
public final class DuckRace {
    public static final int N = 6;
    public static final int NAMES = 24;
    public static final int COLORS = 8;
    /** Fases (ticks): apuestas, carrera (lo que dure) y resultados. */
    public static final int BET_TICKS = 25 * 20;
    public static final int RESULT_TICKS = 7 * 20;
    /** Boletos por moneda antes del multiplicador (1 moneda = 5 fichas = 5 boletos). */
    public static final int TICKETS_PER_COIN = 5;
    /** Lo más que se apuesta en una carrera (monedas, sumando todos los patos). */
    public static final int MAX_COINS = 20;
    public static final double HOUSE = 0.9;

    public final long seed;
    public final int[] name = new int[N];
    public final int[] color = new int[N];
    public final double[] p = new double[N];
    public final int[] mult = new int[N];
    public final int[] order = new int[N];
    public final int[] place = new int[N];
    /** Segundos hasta la meta. */
    public final double[] finish = new double[N];
    /** Remolino: a qué parte del recorrido le toca dar vueltas (o -1) y cuánto tarda. */
    public final double[] spinAt = new double[N];
    private final double[] curveC = new double[N];
    private final double[] wobA = new double[N];
    private final double[] wobF = new double[N];
    private final double[] wobPh = new double[N];

    private DuckRace(long seed) {
        this.seed = seed;
        Random r = new Random(seed * 0x2545F4914F6CDD1DL + 99);
        boolean[] usedName = new boolean[NAMES];
        boolean[] usedColor = new boolean[COLORS];
        for (int i = 0; i < N; i++) {
            int k;
            do {
                k = r.nextInt(NAMES);
            } while (usedName[k]);
            usedName[k] = true;
            name[i] = k;
            do {
                k = r.nextInt(COLORS);
            } while (usedColor[k]);
            usedColor[k] = true;
            color[i] = k;
        }
        double spread = 0.35 + r.nextDouble() * 0.55;
        double sum = 0;
        double[] rating = new double[N];
        for (int i = 0; i < N; i++) {
            rating[i] = Math.exp(r.nextGaussian() * spread);
            sum += rating[i];
        }
        for (int i = 0; i < N; i++) {
            p[i] = rating[i] / sum;
            mult[i] = (int) Math.max(2, Math.min(25, Math.round(HOUSE / p[i])));
        }
        // probabilidades reales que van con los multiplicadores (así la casa se queda con lo mismo con cualquier pato)
        double norm = 0;
        for (int i = 0; i < N; i++) {
            norm += HOUSE / mult[i];
        }
        for (int i = 0; i < N; i++) {
            p[i] = (HOUSE / mult[i]) / norm;
        }
        boolean[] out = new boolean[N];
        for (int pos = 0; pos < N; pos++) {
            double left = 0;
            for (int i = 0; i < N; i++) {
                if (!out[i]) {
                    left += p[i];
                }
            }
            double x = r.nextDouble() * left;
            int pick = -1;
            for (int i = 0; i < N; i++) {
                if (out[i]) {
                    continue;
                }
                pick = i;
                x -= p[i];
                if (x <= 0) {
                    break;
                }
            }
            out[pick] = true;
            order[pos] = pick;
            place[pick] = pos;
        }
        double t = 11 + r.nextDouble() * 3;
        for (int pos = 0; pos < N; pos++) {
            finish[order[pos]] = t;
            t += r.nextDouble() < 0.35 ? 0.06 + r.nextDouble() * 0.15 : 0.3 + r.nextDouble() * 0.8;
        }
        for (int i = 0; i < N; i++) {
            curveC[i] = (r.nextDouble() * 2 - 1) * 0.4;
            wobA[i] = 0.015 + r.nextDouble() * 0.03;
            wobF[i] = 1 + r.nextDouble() * 1.5;
            wobPh[i] = r.nextDouble() * Math.PI * 2;
            // a uno o dos patos (que no ganan) los agarra un remolino a medio camino
            spinAt[i] = place[i] >= 2 && r.nextDouble() < 0.3 ? 0.3 + r.nextDouble() * 0.4 : -1;
        }
    }

    public static DuckRace of(long seed) {
        return new DuckRace(seed);
    }

    /** Qué tanto del canal lleva el pato i a los t segundos (0 salida, 1 meta); después de la meta sigue despacio. */
    public double progress(int i, double t) {
        if (t <= 0) {
            return 0;
        }
        double u = t / finish[i];
        if (u >= 1) {
            return 1 + (u - 1) * 0.4;
        }
        double base = u + curveC[i] * (u * u - u) + wobA[i] * Math.sin(Math.PI * u) * Math.sin(2 * Math.PI * wobF[i] * u + wobPh[i]);
        if (spinAt[i] >= 0) {
            // el remolino lo detiene un ratito y luego recupera
            double s = spinAt[i];
            double k = Math.exp(-Math.pow((u - s - 0.06) / 0.05, 2));
            base -= 0.035 * k;
        }
        return Math.max(0, base);
    }

    /** ¿Está dando vueltas en el remolino? (para dibujarlo girando) */
    public boolean spinning(int i, double t) {
        if (spinAt[i] < 0) {
            return false;
        }
        double u = t / finish[i];
        return u > spinAt[i] && u < spinAt[i] + 0.12;
    }

    public int raceTicks() {
        double last = 0;
        for (double f : finish) {
            last = Math.max(last, f);
        }
        return (int) Math.ceil((last + 1.2) * 20);
    }

    /** Boletos que gana una apuesta de {@code coins} monedas al pato {@code duck}. */
    public int payout(int duck, int coins) {
        return place[duck] == 0 ? coins * TICKETS_PER_COIN * mult[duck] : 0;
    }

    public int winner() {
        return order[0];
    }
}
