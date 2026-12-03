package com.casino.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * El tablero del pachinko: clavos, la pantallita del centro, las bolsas que pagan y el recorrido de cada bolita. Coordenadas del
 * tablero: x de 0 (izquierda) a 1 (derecha) y y de 0 (abajo) a {@link #H} (arriba). Cada bolita sale de una semilla y de la fuerza con
 * que se lanzó; el servidor y los clientes calculan el mismo recorrido. Sin nada de Minecraft ({@code tests/PachinkoTest}).
 * <ul>
 *   <li>Cada bolita cuesta media ficha (1 moneda arcade = {@link #BALLS_PER_COIN} bolitas).</li>
 *   <li>La bolsa del centro ({@link #START}) paga y gira la tragamonedas de la pantalla; tres iguales = ¡FIEBRE!: premio grande y
 *   durante {@link #FEVER_BALLS} bolitas se abren las tulipas y la bolsa grande de abajo.</li>
 * </ul>
 */
public final class PachinkoBoard {
    public static final float H = 1.5F;
    public static final float BALL_R = 0.016F;
    public static final float PIN_R = 0.006F;
    public static final int BALLS_PER_COIN = 10;
    /** Pasos de la simulación por tick (20 ticks por segundo). */
    public static final int SUB = 3;
    private static final float DT = 1F / (20 * SUB);
    private static final float GRAVITY = 1.7F;
    /** Lo más que dura una bolita (ticks). */
    public static final int MAX_TICKS = 20 * 9;

    /** A dónde cayó: nada, la bolsa del centro, una tulipa, la bolsa grande (solo en fiebre). */
    public static final int OUT = 0;
    public static final int START = 1;
    public static final int TULIP = 2;
    public static final int ATTACKER = 3;
    /** Boletos de cada bolsa (OUT no paga). */
    public static final int[] TICKETS = {0, 2, 2, 3};
    /** Premio de la fiebre (tres iguales en la pantalla) y cuántas bolitas dura. */
    public static final int JACKPOT_TICKETS = 40;
    public static final int FEVER_BALLS = 15;
    /** Probabilidad de que la tragamonedas de la pantalla salga con tres iguales, y con dos (la "casi"). */
    public static final float JACKPOT_P = 1 / 40F;
    public static final float REACH_P = 0.22F;

    /** La pantalla del centro (un obstáculo: la bolita rebota en su marco). */
    public static final float LCD_X0 = 0.33F, LCD_X1 = 0.67F, LCD_Y0 = 0.72F, LCD_Y1 = 1.02F;
    /** El túnel de los costados de la pantalla (entrada a esta altura) y qué tan seguido se mete la bolita. */
    public static final float WARP_Y0 = 0.80F, WARP_Y1 = 0.95F, WARP_P = 0.24F;
    /** Bolsas. */
    public static final float START_X = 0.5F, START_Y = 0.6F, START_W = 0.042F;
    public static final float TULIP_Y = 0.42F, TULIP_W = 0.018F, TULIP_W_FEVER = 0.055F;
    public static final float[] TULIP_X = {0.2F, 0.8F};
    public static final float ATT_X = 0.5F, ATT_Y = 0.22F, ATT_W = 0.11F;

    public static final float[] PIN_X;
    public static final float[] PIN_Y;

    static {
        List<float[]> pins = new ArrayList<>();
        int row = 0;
        for (float y = 1.32F; y > 0.14F; y -= 0.062F, row++) {
            float off = (row % 2 == 0) ? 0.06F : 0.095F;
            for (float x = off; x < 0.96F; x += 0.07F) {
                // nada encima de la pantalla, ni pegado a las bolsas
                if (x > LCD_X0 - 0.03F && x < LCD_X1 + 0.03F && y > LCD_Y0 - 0.05F && y < LCD_Y1 + 0.03F) {
                    continue;
                }
                if (Math.abs(x - START_X) < 0.05F && Math.abs(y - START_Y) < 0.05F) {
                    continue;
                }
                boolean nearTulip = false;
                for (float tx : TULIP_X) {
                    nearTulip |= Math.abs(x - tx) < 0.05F && Math.abs(y - TULIP_Y) < 0.05F;
                }
                if (nearTulip || (Math.abs(x - ATT_X) < ATT_W + 0.02F && Math.abs(y - ATT_Y) < 0.04F)) {
                    continue;
                }
                pins.add(new float[]{x, y});
            }
        }
        // dos "guías" de clavos que llevan hacia la bolsa del centro
        for (int k = 0; k < 3; k++) {
            pins.add(new float[]{START_X - 0.045F - k * 0.03F, START_Y + 0.03F + k * 0.025F});
            pins.add(new float[]{START_X + 0.045F + k * 0.03F, START_Y + 0.03F + k * 0.025F});
        }
        PIN_X = new float[pins.size()];
        PIN_Y = new float[pins.size()];
        for (int i = 0; i < pins.size(); i++) {
            PIN_X[i] = pins.get(i)[0];
            PIN_Y[i] = pins.get(i)[1];
        }
    }

    /** El recorrido de una bolita: su posición en cada tick y dónde terminó. */
    public static final class Path {
        public final float[] x;
        public final float[] y;
        public final int ticks;
        public final int pocket;
        /** Si cayó en la bolsa del centro: los tres números de la pantalla (1-9). */
        public final int[] reels;

        Path(float[] x, float[] y, int ticks, int pocket, int[] reels) {
            this.x = x;
            this.y = y;
            this.ticks = ticks;
            this.pocket = pocket;
            this.reels = reels;
        }

        public boolean jackpot() {
            return reels != null && reels[0] == reels[1] && reels[1] == reels[2];
        }

        /** Boletos que paga (sin contar la fiebre que provoca). */
        public int tickets() {
            return TICKETS[pocket] + (jackpot() ? JACKPOT_TICKETS : 0);
        }

        public float xAt(float t) {
            return lerp(x, t);
        }

        public float yAt(float t) {
            return lerp(y, t);
        }

        private float lerp(float[] a, float t) {
            if (t <= 0) {
                return a[0];
            }
            int i = (int) t;
            if (i >= ticks) {
                return a[ticks];
            }
            float f = t - i;
            return a[i] + (a[i + 1] - a[i]) * f;
        }
    }

    private PachinkoBoard() {
    }

    /** ¿Atrapa la bolsa? */
    private static int pocketAt(float x, float y, float vy, boolean fever) {
        if (vy > 0) {
            return -1;
        }
        if (Math.abs(x - START_X) < START_W && Math.abs(y - START_Y) < 0.012F) {
            return START;
        }
        float tw = fever ? TULIP_W_FEVER : TULIP_W;
        for (float tx : TULIP_X) {
            if (Math.abs(x - tx) < tw && Math.abs(y - TULIP_Y) < 0.012F) {
                return TULIP;
            }
        }
        if (fever && Math.abs(x - ATT_X) < ATT_W && Math.abs(y - ATT_Y) < 0.015F) {
            return ATTACKER;
        }
        return -1;
    }

    /**
     * Simula una bolita. {@code power} de 0 a 1 (la perilla): poca fuerza y entra por la izquierda, mucha y da la vuelta por arriba y
     * entra por la derecha. {@code fever}: si está la fiebre (tulipas abiertas y la bolsa grande).
     */
    public static Path simulate(long seed, float power, boolean fever) {
        Random r = new Random(seed * 0x5DEECE66DL + 77);
        power = Math.max(0, Math.min(1, power));
        float px = 0.08F + power * 0.84F + (r.nextFloat() - 0.5F) * 0.06F;
        float py = H - 0.06F;
        float vx = (0.5F - power) * 0.25F + (r.nextFloat() - 0.5F) * 0.12F;
        float vy = -0.05F;
        float[] xs = new float[MAX_TICKS + 1];
        float[] ys = new float[MAX_TICKS + 1];
        xs[0] = px;
        ys[0] = py;
        int pocket = OUT;
        int t = 0;
        boolean warped = false;
        outer:
        for (t = 1; t <= MAX_TICKS; t++) {
            for (int s = 0; s < SUB; s++) {
                vy -= GRAVITY * DT;
                px += vx * DT;
                py += vy * DT;
                // paredes y techo
                if (py > H - BALL_R) {
                    py = H - BALL_R;
                    vy = -Math.abs(vy) * 0.5F;
                }
                if (px < BALL_R) {
                    px = BALL_R;
                    vx = Math.abs(vx) * 0.5F;
                } else if (px > 1 - BALL_R) {
                    px = 1 - BALL_R;
                    vx = -Math.abs(vx) * 0.5F;
                }
                // clavos
                for (int i = 0; i < PIN_X.length; i++) {
                    float dx = px - PIN_X[i], dy = py - PIN_Y[i];
                    float m = BALL_R + PIN_R;
                    float d2 = dx * dx + dy * dy;
                    if (d2 < m * m && d2 > 1e-10F) {
                        float d = (float) Math.sqrt(d2);
                        float nx = dx / d, ny = dy / d;
                        px = PIN_X[i] + nx * m;
                        py = PIN_Y[i] + ny * m;
                        float vn = vx * nx + vy * ny;
                        if (vn < 0) {
                            vx -= 1.45F * vn * nx;
                            vy -= 1.45F * vn * ny;
                            // un clavo nunca está perfecto
                            vx += (r.nextFloat() - 0.5F) * 0.2F;
                            vx *= 0.92F;
                            vy *= 0.92F;
                        }
                    }
                }
                // marco de la pantalla
                if (px > LCD_X0 - BALL_R && px < LCD_X1 + BALL_R && py > LCD_Y0 - BALL_R && py < LCD_Y1 + BALL_R) {
                    float dl = px - (LCD_X0 - BALL_R), dr = (LCD_X1 + BALL_R) - px, dt = (LCD_Y1 + BALL_R) - py, db = py - (LCD_Y0 - BALL_R);
                    float min = Math.min(Math.min(dl, dr), Math.min(dt, db));
                    if (min == dt) {
                        py = LCD_Y1 + BALL_R;
                        vy = Math.abs(vy) * 0.35F;
                        vx += (px < 0.5F ? -0.12F : 0.12F);   // el techo de la pantalla está inclinado hacia los lados
                    } else if ((min == dl || min == dr) && py > WARP_Y0 && py < WARP_Y1 && !warped && r.nextFloat() < WARP_P) {
                        // entra al túnel del costado de la pantalla y sale por el "escenario", justo encima de la bolsa del centro
                        warped = true;
                        px = START_X + (r.nextFloat() - 0.5F) * 0.07F;
                        py = LCD_Y0 - BALL_R - 0.004F;
                        vx = (r.nextFloat() - 0.5F) * 0.15F;
                        vy = -0.05F;
                    } else if (min == dl) {
                        px = LCD_X0 - BALL_R;
                        vx = -Math.abs(vx) * 0.4F;
                    } else if (min == dr) {
                        px = LCD_X1 + BALL_R;
                        vx = Math.abs(vx) * 0.4F;
                    } else {
                        py = LCD_Y0 - BALL_R;
                        vy = -Math.abs(vy) * 0.3F;
                    }
                }
                int pk = pocketAt(px, py, vy, fever);
                if (pk > 0) {
                    pocket = pk;
                    xs[t] = px;
                    ys[t] = py;
                    break outer;
                }
                if (py < 0.03F) {
                    xs[t] = px;
                    ys[t] = 0.03F;
                    break outer;
                }
            }
            xs[t] = px;
            ys[t] = py;
        }
        int ticks = Math.min(t, MAX_TICKS);
        int[] reels = null;
        if (pocket == START) {
            reels = new int[3];
            float roll = r.nextFloat();
            int a = 1 + r.nextInt(9);
            if (roll < JACKPOT_P) {
                reels[0] = reels[1] = reels[2] = a;
            } else if (roll < JACKPOT_P + REACH_P) {
                int c;
                do {
                    c = 1 + r.nextInt(9);
                } while (c == a);
                reels[0] = reels[1] = a;
                reels[2] = c;
            } else {
                int b;
                do {
                    b = 1 + r.nextInt(9);
                } while (b == a);
                reels[0] = a;
                reels[1] = b;
                reels[2] = 1 + r.nextInt(9);
                if (reels[2] == a && reels[2] == b) {
                    reels[2] = a % 9 + 1;
                }
            }
        }
        return new Path(java.util.Arrays.copyOf(xs, ticks + 1), java.util.Arrays.copyOf(ys, ticks + 1), ticks, pocket, reels);
    }
}
