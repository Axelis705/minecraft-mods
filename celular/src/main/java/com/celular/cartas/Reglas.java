package com.celular.cartas;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Las reglas de Boom! (el juego de cartas con mobs del celular), sin nada de Minecraft para poder probarlas solas.
 * <p>
 * Cuatro colores, uno por mundo: 0 Bosque (verde), 1 Desierto (amarillo), 2 Océano (azul), 3 Nether (rojo); 4 = comodín. Una carta es
 * {@code color * 16 + valor}: valores 0-9 son números, 10 Enderman (salta al siguiente), 11 Tortuga (cambia el sentido), 12 Creeper
 * (el siguiente roba 2 y pierde su turno), 13 Tótem (eliges color), 14 Wither (eliges color; el siguiente roba 4 y pierde su turno).
 * Gana quien se queda sin cartas. Al quedarte con una hay que gritar "¡Boom!" o robas 2.
 */
public final class Reglas {
    public static final int NUM_COLORS = 4, WILD = 4;
    public static final int SKIP = 10, REVERSE = 11, DRAW2 = 12, TOTEM = 13, WITHER = 14;
    public static final int HAND = 7;

    private Reglas() {
    }

    public static int color(int card) {
        return card / 16;
    }

    public static int value(int card) {
        return card % 16;
    }

    public static int card(int color, int value) {
        return color * 16 + value;
    }

    public static boolean wild(int card) {
        return color(card) == WILD;
    }

    /** El mazo completo (108 cartas) revuelto. */
    public static List<Integer> deck(Random r) {
        List<Integer> d = new ArrayList<>();
        for (int c = 0; c < NUM_COLORS; c++) {
            d.add(card(c, 0));
            for (int v = 1; v <= 12; v++) {
                d.add(card(c, v));
                d.add(card(c, v));
            }
        }
        for (int i = 0; i < 4; i++) {
            d.add(card(WILD, TOTEM));
            d.add(card(WILD, WITHER));
        }
        Collections.shuffle(d, r);
        return d;
    }

    /** ¿Se puede tirar {@code card} sobre {@code top} cuando el color en juego es {@code color}? */
    public static boolean playable(int card, int top, int color) {
        if (wild(card)) {
            return true;
        }
        return color(card) == color || value(card) == value(top) && !wild(top);
    }

    /** El color que más tiene una mano (para los bots y para elegir al tirar un comodín sin decir color). */
    public static int bestColor(List<Integer> hand, Random r) {
        int[] n = new int[NUM_COLORS];
        for (int c : hand) {
            if (!wild(c)) {
                n[color(c)]++;
            }
        }
        int best = r.nextInt(NUM_COLORS);
        for (int c = 0; c < NUM_COLORS; c++) {
            if (n[c] > n[best]) {
                best = c;
            }
        }
        return best;
    }

    /**
     * Lo que tira un bot: la carta (índice en su mano) o -1 si roba. Prefiere castigar al siguiente si tiene pocas cartas, guarda los
     * comodines para el final y suelta primero los números altos.
     */
    public static int botChoice(List<Integer> hand, int top, int color, int nextCount) {
        int best = -1, bestScore = Integer.MIN_VALUE;
        for (int i = 0; i < hand.size(); i++) {
            int c = hand.get(i);
            if (!playable(c, top, color)) {
                continue;
            }
            int v = value(c), score;
            if (wild(c)) {
                score = v == WITHER ? (nextCount <= 2 ? 90 : -40) : -30;
            } else if (v >= SKIP) {
                score = nextCount <= 2 ? 80 : 20 + v;
            } else {
                score = v;
            }
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        return best;
    }

    /** Puntos que valen las cartas que te quedaron (para la tabla de la partida: menos es mejor). */
    public static int points(List<Integer> hand) {
        int p = 0;
        for (int c : hand) {
            int v = value(c);
            p += wild(c) ? 50 : v >= SKIP ? 20 : v;
        }
        return p;
    }
}
