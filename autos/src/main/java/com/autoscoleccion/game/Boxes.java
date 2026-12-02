package com.autoscoleccion.game;

import com.autoscoleccion.T;
import java.util.Random;

/**
 * Las tres líneas de cajas. La caja N trae los autos de su línea y de las anteriores (caja 1: 10 autos, caja 2: 20, caja 3: 30).
 * Dentro de cada caja cada auto tiene su propio peso según su rareza; los autos de líneas anteriores salen menos en las cajas nuevas.
 * La máquina expendedora decide qué caja sale según el puntaje (0 a 1) de la prueba de habilidad.
 */
public final class Boxes {
    public static final int COUNT = 4;
    /** La caja exclusiva: solo trae los 10 autos exclusivos. */
    public static final int EXCLUSIVE = 3;
    public static final String[] ID = {"caja_ruta_urbana", "caja_pista_nocturna", "caja_leyendas", "caja_exclusiva"};
    public static final String[] NAME = {"Ruta Urbana", "Pista Nocturna", "Leyendas del Circuito", "Exclusivos de Cine"};
    public static final String[] TAGLINE = {"Autos de la calle", "Tuneados y neón", "Superautos y prototipos", "Autos únicos, de otro mundo"};
    /** Color principal y secundario del empaque. */
    public static final int[] COLOR = {0xF2A93B, 0x8A3FFC, 0xE8C15A, 0xFF3B6B};
    public static final int[] COLOR2 = {0x2D6CDF, 0x16F2E0, 0x1A1A1A, 0x14141C};
    /** En las cajas nuevas, los autos de líneas anteriores pesan esto por cada línea de diferencia. */
    public static final double OLD_FACTOR = 0.5;

    private Boxes() {
    }

    /** El nombre de la serie en el idioma del jugador. */
    public static net.minecraft.network.chat.MutableComponent nameC(int box) {
        return com.autoscoleccion.T.c("box." + box);
    }

    /** Ya traducidos (solo en el cliente). */
    public static String name(int box) {
        return nameC(box).getString();
    }

    public static String tagline(int box) {
        return com.autoscoleccion.T.s("box." + box + ".tagline");
    }

    public static String shortName(int box) {
        return com.autoscoleccion.T.s("box." + box + ".short");
    }

    /** Peso del auto dentro de la caja {@code box} (0 si no puede salir en ella). */
    public static double weight(CarDef c, int box) {
        if (box == EXCLUSIVE) {
            return c.line == EXCLUSIVE ? c.rarity.weight : 0.0;
        }
        if (c.line > box) {
            return 0.0;
        }
        return c.rarity.weight * Math.pow(OLD_FACTOR, box - c.line);
    }

    /** Probabilidad (0 a 1) de que salga ese auto al abrir la caja. */
    public static double chance(CarDef c, int box) {
        double total = 0.0;
        for (CarDef d : Cars.all()) {
            total += weight(d, box);
        }
        return weight(c, box) / total;
    }

    /** Abre una caja: devuelve el índice (0-29) del auto. */
    public static int roll(int box, Random rnd) {
        double total = 0.0;
        for (CarDef d : Cars.all()) {
            total += weight(d, box);
        }
        double x = rnd.nextDouble() * total;
        for (CarDef d : Cars.all()) {
            double w = weight(d, box);
            if (w <= 0.0) {
                continue;
            }
            x -= w;
            if (x < 0.0) {
                return d.index();
            }
        }
        // por redondeo: el último que puede salir
        for (int i = Cars.COUNT - 1; i >= 0; i--) {
            if (weight(Cars.get(i), box) > 0.0) {
                return i;
            }
        }
        return 0;
    }

    /** Cuántos autos distintos trae la caja. */
    public static int size(int box) {
        int n = 0;
        for (CarDef d : Cars.all()) {
            if (weight(d, box) > 0) {
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ máquina: puntaje -> caja

    /**
     * Probabilidades de caja según el puntaje de la prueba (0 a 1): {Ruta Urbana, Pista Nocturna, Leyendas}. Con 0 casi siempre sale
     * la urbana; con un puntaje perfecto la de Leyendas sale un 35 % de las veces y la urbana solo un 5 %.
     */
    public static double[] odds(double score) {
        double s = Math.max(0.0, Math.min(1.0, score));
        double legend = 0.01 + 0.34 * Math.pow(s, 2.2);
        double night = 0.10 + 0.50 * Math.pow(s, 1.1);
        // la exclusiva solo puede salir con 80 % o más, y con un puntaje perfecto ronda el 13 %
        double exclusive = s >= 0.8 ? 0.01 + 0.14 * Math.pow((s - 0.8) / 0.2, 1.5) : 0.0;
        double urban = Math.max(0.03, 1.0 - legend - night - exclusive);
        double sum = urban + night + legend + exclusive;
        return new double[] {urban / sum, night / sum, legend / sum, exclusive / sum};
    }

    public static int rollBox(double score, Random rnd) {
        double[] o = odds(score);
        double x = rnd.nextDouble();
        for (int b = COUNT - 1; b > 0; b--) {
            if (x < o[b]) {
                return b;
            }
            x -= o[b];
        }
        return 0;
    }
}
