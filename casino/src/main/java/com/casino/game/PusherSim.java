package com.casino.game;

import java.util.Arrays;

/**
 * El empuja-monedas: una mesa con monedas y una repisa que va y viene desde el fondo. Las monedas que empuja la repisa empujan a las de
 * enfrente; las que caen por el frente pagan boletos y las que caen por los lados se pierden. Cada cierto número de monedas aparece
 * una cápsula de premio que también se puede empujar.
 * <p>
 * Coordenadas de la mesa: x de 0 a 1 (de izquierda a derecha visto desde el frente) y z de 0 (fondo, donde está la repisa) a 1
 * (orilla del frente). Todo es determinista (el "azar" sale de una cuenta con el número de cada moneda), así el servidor y los
 * clientes mueven igual las monedas sin mandarlas a cada rato. Sin nada de Minecraft ({@code tests/PusherTest}).
 */
public final class PusherSim {
    public static final int MAX = 90;
    /** Radio de una moneda y de una cápsula (en unidades de la mesa). */
    public static final float COIN_R = 0.055F;
    public static final float CAPSULE_R = 0.085F;
    /** Cuánto entra la repisa y cada cuánto va y viene (ticks). */
    public static final float REACH = 0.24F;
    public static final int PERIOD = 70;
    /** Hasta dónde caen las monedas nuevas (delante de la repisa). */
    public static final float LAND_Z0 = 0.27F;
    public static final float LAND_Z1 = 0.42F;
    /** Canales de los lados: las monedas que se van por aquí se pierden. */
    public static final float SIDE = 0.025F;
    /** Desde qué tan adelante hay canal a los lados (antes hay pared). */
    public static final float GUTTER_Z = 0.72F;
    /** Boletos por moneda que cae por el frente y por cápsula. */
    public static final int TICKETS_PER_COIN = 4;
    public static final int CAPSULE_TICKETS = 40;
    /** Cada cuántas monedas echadas aparece una cápsula. */
    public static final int CAPSULE_EVERY = 40;

    /** Lo que cayó en un paso: monedas y cápsulas por el frente y por los lados. */
    public static final class Fall {
        public int frontCoins;
        public int frontCapsules;
        public int sideCoins;
        public int sideCapsules;

        public boolean any() {
            return frontCoins + frontCapsules + sideCoins + sideCapsules > 0;
        }

        public int tickets() {
            return frontCoins * TICKETS_PER_COIN + frontCapsules * CAPSULE_TICKETS;
        }
    }

    public final float[] x = new float[MAX];
    public final float[] z = new float[MAX];
    public final boolean[] capsule = new boolean[MAX];
    /** Número de cada ficha (para el "azar" determinista y para animar). */
    public final int[] id = new int[MAX];
    public int n;
    public int nextId = 1;
    public long tick;

    /** Dónde está el frente de la repisa en el tick t. */
    public static float plate(long t) {
        double a = (t % PERIOD) / (double) PERIOD * Math.PI * 2;
        return (float) (REACH * (1 - Math.cos(a)) / 2);
    }

    /** Un número de 0 a 1 que siempre sale igual para (a, b). */
    public static float hash(int a, long b) {
        long h = a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + 0x165667B19E3779F9L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 27;
        return (h >>> 40) / (float) (1L << 24);
    }

    public float radius(int i) {
        return capsule[i] ? CAPSULE_R : COIN_R;
    }

    /** La mesa al empezar: una capa de monedas para que se vea viva (no cuentan como de nadie). */
    public void fill(int coins, long seed) {
        n = 0;
        for (int k = 0; k < coins * 6 && n < coins; k++) {
            float cx = SIDE + COIN_R + hash(k, seed) * (1 - 2 * SIDE - 2 * COIN_R);
            float cz = 0.3F + hash(k, seed + 7) * 0.62F;
            if (free(cx, cz, COIN_R)) {
                add(cx, cz, false);
            }
        }
        settle();
    }

    private boolean free(float cx, float cz, float r) {
        for (int i = 0; i < n; i++) {
            float dx = x[i] - cx, dz = z[i] - cz, m = radius(i) + r;
            if (dx * dx + dz * dz < m * m) {
                return false;
            }
        }
        return true;
    }

    private void add(float cx, float cz, boolean cap) {
        if (n >= MAX) {
            return;
        }
        x[n] = cx;
        z[n] = cz;
        capsule[n] = cap;
        id[n] = nextId++;
        n++;
    }

    /** Echar una moneda: cae a la altura {@code aim} (0 a 1, lo que marca el carrito de arriba). */
    public void drop(float aim) {
        float cx = SIDE + COIN_R + Math.max(0, Math.min(1, aim)) * (1 - 2 * SIDE - 2 * COIN_R);
        float cz = LAND_Z0 + hash(nextId, tick) * (LAND_Z1 - LAND_Z0);
        add(cx, cz, false);
    }

    /** Pone una cápsula de premio detrás de la orilla de la repisa. */
    public void addCapsule() {
        float cx = 0.2F + hash(nextId, tick + 3) * 0.6F;
        add(cx, 0.36F, true);
    }

    /** Un tick: la repisa empuja, las fichas se acomodan y caen las de la orilla. */
    public Fall step() {
        tick++;
        float p = plate(tick);
        for (int i = 0; i < n; i++) {
            float r = radius(i);
            if (z[i] - r < p) {
                // la repisa la empuja; un poquito de lado según su número (las monedas no van derechito)
                float push = p - (z[i] - r);
                z[i] += push;
                x[i] += (hash(id[i], tick / PERIOD) - 0.5F) * push * 0.25F;
            }
        }
        settle();
        return fallOff();
    }

    /** Separa las fichas encimadas: la de enfrente (más z) es la que se mueve, y un poco de lado. */
    private void settle() {
        for (int pass = 0; pass < 4; pass++) {
            boolean moved = false;
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    float dx = x[j] - x[i], dz = z[j] - z[i];
                    float m = radius(i) + radius(j);
                    float d2 = dx * dx + dz * dz;
                    if (d2 >= m * m) {
                        continue;
                    }
                    float d = (float) Math.sqrt(d2);
                    float over = m - d;
                    float ux, uz;
                    if (d < 1e-4F) {
                        ux = hash(id[i] * 31 + id[j], 1) - 0.5F;
                        uz = 1;
                        float l = (float) Math.sqrt(ux * ux + uz * uz);
                        ux /= l;
                        uz /= l;
                    } else {
                        ux = dx / d;
                        uz = dz / d;
                    }
                    // la de atrás no se mueve hacia la repisa: se empuja a la de enfrente
                    int front = z[j] >= z[i] ? j : i;
                    float sgn = front == j ? 1 : -1;
                    // las cápsulas pesan más: se mueven menos
                    float k = capsule[front] ? 0.55F : 1F;
                    x[front] += sgn * ux * over * k;
                    z[front] += Math.abs(uz) * over * k + over * (1 - k) * 0.2F;
                    moved = true;
                }
            }
            if (!moved) {
                break;
            }
        }
    }

    private Fall fallOff() {
        Fall f = new Fall();
        int w = 0;
        for (int i = 0; i < n; i++) {
            boolean front = z[i] > 1F;
            // las paredes de los lados llegan hasta GUTTER_Z: más atrás la ficha rebota; más adelante cae al canal y se pierde
            boolean side = (x[i] < SIDE || x[i] > 1 - SIDE) && z[i] > GUTTER_Z;
            if (!side) {
                float r = radius(i);
                x[i] = Math.max(SIDE + r * 0.3F, Math.min(1 - SIDE - r * 0.3F, x[i]));
            }
            if (front || side) {
                if (front && !side) {
                    if (capsule[i]) {
                        f.frontCapsules++;
                    } else {
                        f.frontCoins++;
                    }
                } else if (capsule[i]) {
                    f.sideCapsules++;
                } else {
                    f.sideCoins++;
                }
                continue;
            }
            x[w] = x[i];
            z[w] = z[i];
            capsule[w] = capsule[i];
            id[w] = id[i];
            w++;
        }
        n = w;
        return f;
    }

    // ------------------------------------------------------------------ guardar y mandar (enteros de 0 a 65535 por coordenada)

    public int[] pack() {
        int[] a = new int[n * 2 + 4];
        a[0] = n;
        a[1] = nextId;
        a[2] = (int) (tick >>> 31);
        a[3] = (int) (tick & 0x7FFFFFFF);
        for (int i = 0; i < n; i++) {
            int qx = Math.round(Math.max(0, Math.min(1, x[i])) * 32767);
            int qz = Math.round(Math.max(0, Math.min(1.1F, z[i])) / 1.1F * 32767);
            a[4 + i * 2] = qx | (qz << 15) | (capsule[i] ? 1 << 30 : 0);
            a[5 + i * 2] = id[i];
        }
        return a;
    }

    public void unpack(int[] a) {
        if (a == null || a.length < 4) {
            n = 0;
            return;
        }
        n = Math.min(MAX, Math.min(a[0], (a.length - 4) / 2));
        nextId = a[1];
        tick = ((long) a[2] << 31) | (a[3] & 0x7FFFFFFFL);
        for (int i = 0; i < n; i++) {
            int v = a[4 + i * 2];
            x[i] = (v & 32767) / 32767F;
            z[i] = ((v >>> 15) & 32767) / 32767F * 1.1F;
            capsule[i] = (v & (1 << 30)) != 0;
            id[i] = a[5 + i * 2];
        }
        Arrays.fill(capsule, n, MAX, false);
    }

    /** Cuántas cápsulas hay en la mesa. */
    public int capsules() {
        int c = 0;
        for (int i = 0; i < n; i++) {
            if (capsule[i]) {
                c++;
            }
        }
        return c;
    }
}
