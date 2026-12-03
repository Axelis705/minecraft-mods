package com.casino.game;

import java.util.Arrays;

/**
 * El empuja-monedas, como los de verdad: dos pisos. Abajo está la mesa; encima, un bloque que va y viene (el empujador) y cuyo techo
 * es el piso de arriba. Las monedas de arriba viajan con el bloque; cuando el bloque se regresa, la pared fija del fondo las raspa
 * hacia adelante y caen por su orilla a la mesa de abajo. Cuando el bloque avanza, empuja a las de abajo; las que pasan la orilla del
 * frente caen a la charola (son tuyas) y las que se van por los canales de los lados se pierden.
 * <p>
 * Las monedas se encimán: si una queda apretada contra otra, se sube encima (hasta {@link #MAXL} pisos de monedas) y viaja con la de
 * abajo; si la de abajo se va, la de arriba cae. La moneda que echas entra por arriba, baja por el péndulo que se mece y cae desde su
 * punta al piso de arriba; si cae justo en el centro, entra a la copa de BONUS.
 * <p>
 * Coordenadas: en bloques, como el renderizador (x a la derecha del jugador, z hacia el jugador, y desde el piso de la máquina).
 * Todo es determinista (el "azar" sale de una cuenta con el número de cada moneda y el tick), así el servidor y los clientes mueven
 * igual las monedas sin mandarlas a cada rato. Sin nada de Minecraft ({@code tests/PusherTest}).
 */
public final class PusherSim {
    public static final int MAX = 230;
    public static final int FX_MAX = 64;
    /** Radio y grueso de una moneda; radio de una cápsula de premio. */
    public static final float R = 0.040F;
    public static final float T = 0.012F;
    public static final float CAP_R = 0.062F;
    /** Mitad del ancho de la mesa (las paredes). */
    public static final float W = 0.40F;
    /** Altura de la mesa de abajo y del techo del empujador (piso de arriba). */
    public static final float LOW_Y = 0.70F;
    public static final float UP_Y = 0.81F;
    /** Orilla del frente; desde qué z hay canales a los lados; la pared que raspa el piso de arriba. */
    public static final float FRONT = 0.40F;
    public static final float GUTTER_Z = 0.14F;
    public static final float WALL = -0.40F;
    /** El frente del empujador va de P0 a P0 + STROKE y regresa cada PERIOD ticks. */
    public static final float P0 = -0.13F;
    public static final float STROKE = 0.16F;
    public static final int PERIOD = 80;
    /** Cuántas monedas encima de otra puede haber. */
    public static final int MAXL = 3;
    /** El péndulo: eje, largo, cuánto se abre (radianes) y cada cuántos ticks va y viene. */
    public static final float PIVOT_Y = 1.62F;
    public static final float PIVOT_Z = -0.27F;
    public static final float ARM = 0.34F;
    public static final float SWING_A = 0.85F;
    public static final int SWING = 60;
    /** La copa de BONUS (debajo de la punta del péndulo cuando está en el centro). */
    public static final float CUP_Y = 1.10F;
    public static final float CUP_R = 0.045F;
    /** La charola de abajo (adonde caen las monedas ganadas). */
    public static final float TRAY_Y = 0.30F;
    public static final float TRAY_Z = 0.52F;
    /** Lo que vale una cápsula (boletos) y cada cuántas monedas echadas aparece una. */
    public static final int CAPSULE_TICKETS = 40;
    public static final int CAPSULE_EVERY = 45;

    /** Animaciones: la moneda baja por el péndulo, cae del péndulo, cae a la copa, lluvia del BONUS, cae al piso de abajo, a la charola, al canal. */
    public static final int CHUTE = 0, TIP = 1, CUP = 2, RAIN = 3, DROP = 4, WIN = 5, LOST = 6;
    public static final int[] DUR = {14, 7, 5, 16, 7, 9, 9};
    /** Lo que tarda una moneda en bajar por el péndulo (de 10 a 24 ticks: rueda distinto cada vez, así no se puede cronometrar). */
    public static int chuteTicks(int ident) {
        return 10 + (int) (hash(ident, 3) * 15);
    }

    private int dur(int k) {
        return fk[k] == CHUTE ? chuteTicks(fid[k]) : DUR[fk[k]];
    }

    /** Lo que pasó en un paso. */
    public static final class Fall {
        public int win;
        public int winCaps;
        public int lost;
        public int bonus;
        public int drops;
        public int lands;

        public boolean paid() {
            return win + winCaps > 0;
        }
    }

    // monedas en la mesa
    public final float[] x = new float[MAX];
    public final float[] z = new float[MAX];
    /** Piso: 0 arriba (techo del empujador), 1 la mesa de abajo. */
    public final byte[] tier = new byte[MAX];
    /** Cuántas monedas tiene debajo (0 = en el piso). */
    public final byte[] lay = new byte[MAX];
    public final boolean[] cap = new boolean[MAX];
    public final int[] id = new int[MAX];
    public int n;
    // monedas en el aire
    public final int[] fk = new int[FX_MAX];
    public final long[] fs = new long[FX_MAX];
    public final float[] fx0 = new float[FX_MAX], fz0 = new float[FX_MAX], fx1 = new float[FX_MAX], fz1 = new float[FX_MAX];
    public final byte[] flay = new byte[FX_MAX];
    public final boolean[] fcap = new boolean[FX_MAX];
    public final int[] fid = new int[FX_MAX];
    public int fn;
    public int nextId = 1;
    public long tick;

    private final float[] ox = new float[MAX], oz = new float[MAX];

    // ------------------------------------------------------------------ movimiento fijo

    /** Dónde está el frente del empujador en el tick t. */
    public static float plate(long t) {
        double a = Math.floorMod(t, PERIOD) / (double) PERIOD * Math.PI * 2;
        return P0 + (float) (STROKE * (1 - StrictMath.cos(a)) / 2);
    }

    /** Ángulo del péndulo en el tick t (0 = colgando derecho). */
    public static float swing(double t) {
        return (float) (SWING_A * StrictMath.sin(t * Math.PI * 2 / SWING));
    }

    /** Punta del péndulo en el tick t: {x, y}. */
    public static float[] tip(double t) {
        float a = swing(t);
        return new float[]{ARM * (float) StrictMath.sin(a), PIVOT_Y - ARM * (float) StrictMath.cos(a)};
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
        return cap[i] ? CAP_R : R;
    }

    /** Altura de la base de la moneda i. */
    public float y(int i) {
        return (tier[i] == 0 ? UP_Y : LOW_Y) + lay[i] * T;
    }

    // ------------------------------------------------------------------ poner monedas

    /** La máquina al empezar: monedas en los dos pisos (algunas encimadas) para que se vea llena. */
    public void fill(long seed) {
        n = 0;
        fn = 0;
        for (int k = 0; k < 900 && n < 150; k++) {
            boolean up = hash(k, seed + 3) < 0.30F;
            float cx = (hash(k, seed) * 2 - 1) * (W - R);
            float cz = up ? WALL + R + hash(k, seed + 7) * (plate(tick) - WALL - R) : plate(tick) + R + hash(k, seed + 7) * (FRONT - 0.06F - plate(tick) - R);
            add(up ? 0 : 1, cx, cz, false);
        }
        for (int k = 0; k < 60; k++) {
            settle();
            support();
        }
    }

    /** Agrega una moneda en (cx, cz) del piso t: si cae sobre otras, queda encima. */
    private int add(int t, float cx, float cz, boolean capsule) {
        if (n >= MAX) {
            return -1;
        }
        int i = n++;
        x[i] = cx;
        z[i] = cz;
        tier[i] = (byte) t;
        cap[i] = capsule;
        id[i] = nextId++;
        lay[i] = (byte) landing(i);
        return i;
    }

    /** En qué piso de monedas queda la moneda i si cae donde está. */
    private int landing(int i) {
        int best = -1;
        for (int j = 0; j < n; j++) {
            if (j == i || tier[j] != tier[i]) {
                continue;
            }
            float dx = x[j] - x[i], dz = z[j] - z[i], m = (radius(i) + radius(j)) * 0.78F;
            if (dx * dx + dz * dz < m * m && lay[j] > best) {
                best = lay[j];
            }
        }
        return Math.min(MAXL, best + 1);
    }

    private void fx(int kind, float x0, float z0, float x1, float z1, int layer, boolean capsule, int ident) {
        if (fn >= FX_MAX) {
            return;
        }
        fk[fn] = kind;
        fs[fn] = tick;
        fx0[fn] = x0;
        fz0[fn] = z0;
        fx1[fn] = x1;
        fz1[fn] = z1;
        flay[fn] = (byte) layer;
        fcap[fn] = capsule;
        fid[fn] = ident;
        fn++;
    }

    /** Echar una moneda: entra arriba y baja por el péndulo. */
    public void insert() {
        fx(CHUTE, 0, PIVOT_Z, 0, PIVOT_Z, 0, false, nextId++);
    }

    /** BONUS: llueven monedas sobre el piso de arriba (una tras otra). */
    public void rain(int coins) {
        for (int k = 0; k < coins; k++) {
            int ident = nextId++;
            float cx = (hash(ident, 11) * 2 - 1) * (W - R - 0.02F);
            float cz = WALL + R + 0.02F + hash(ident, 12) * 0.16F;
            fx(RAIN, cx, cz, cx, cz, 0, false, ident);
            fs[fn - 1] = tick + k * 3L;   // escalonadas
        }
    }

    /** Pone una cápsula de premio: cae del techo al piso de arriba. */
    public void addCapsule() {
        int ident = nextId++;
        float cx = (hash(ident, 21) * 2 - 1) * 0.25F;
        fx(RAIN, cx, WALL + 0.12F, cx, WALL + 0.12F, 0, true, ident);
    }

    public int capsules() {
        int c = 0;
        for (int i = 0; i < n; i++) {
            if (cap[i]) {
                c++;
            }
        }
        for (int k = 0; k < fn; k++) {
            if (fcap[k]) {
                c++;
            }
        }
        return c;
    }

    // ------------------------------------------------------------------ un tick

    public Fall step() {
        Fall f = new Fall();
        tick++;
        float pz = plate(tick), dp = pz - plate(tick - 1);
        for (int i = 0; i < n; i++) {
            ox[i] = x[i];
            oz[i] = z[i];
            if (tier[i] == 0) {
                z[i] += dp;   // viajan con el bloque
            }
        }
        // el empujador empuja a las de abajo; la pared del fondo raspa a las de arriba
        for (int i = 0; i < n; i++) {
            float r = radius(i);
            if (tier[i] == 1 && z[i] - r < pz) {
                z[i] = pz + r;
                x[i] += (hash(id[i], tick / PERIOD) - 0.5F) * 0.004F;
            } else if (tier[i] == 0 && z[i] - r < WALL) {
                z[i] = WALL + r;
                x[i] += (hash(id[i], tick / PERIOD + 99) - 0.5F) * 0.004F;
            }
        }
        settle();
        carry();
        support();
        edges(pz, f);
        air(pz, f);
        return f;
    }

    /** Separa las que se encimaron en el mismo piso; si una queda muy apretada, se sube encima de la otra. */
    private void settle() {
        for (int pass = 0; pass < 4; pass++) {
            boolean moved = false;
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    if (tier[i] != tier[j] || lay[i] != lay[j]) {
                        continue;
                    }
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
                    // empuja la de enfrente (más lejos del empujador); las cápsulas pesan más
                    int front = z[j] >= z[i] ? j : i;
                    int back = front == j ? i : j;
                    float sgn = front == j ? 1 : -1;
                    if (pass == 3 && over > m * 0.45F && lay[back] < MAXL && !cap[back]) {
                        lay[back]++;   // apretada: se trepa
                        moved = true;
                        continue;
                    }
                    float k = cap[front] ? 0.55F : 1F;
                    x[front] += sgn * ux * over * k;
                    z[front] += Math.abs(uz) * over * k;
                    if (k < 1) {
                        z[back] -= Math.abs(uz) * over * (1 - k) * 0.5F;
                    }
                    moved = true;
                }
            }
            if (!moved) {
                break;
            }
        }
    }

    /** Las de encima viajan con las de abajo. */
    private void carry() {
        for (int level = 1; level <= MAXL; level++) {
            for (int i = 0; i < n; i++) {
                if (lay[i] != level) {
                    continue;
                }
                float sx = 0, sz = 0;
                int c = 0;
                for (int j = 0; j < n; j++) {
                    if (tier[j] != tier[i] || lay[j] != level - 1) {
                        continue;
                    }
                    float dx = x[j] - x[i], dz = z[j] - z[i], m = (radius(i) + radius(j)) * 0.85F;
                    if (dx * dx + dz * dz < m * m) {
                        sx += x[j] - ox[j];
                        sz += z[j] - oz[j];
                        c++;
                    }
                }
                if (c > 0) {
                    float cx = sx / c, cz = sz / c;
                    float mx = x[i] - ox[i], mz = z[i] - oz[i];
                    if (cx * cx + cz * cz > mx * mx + mz * mz) {
                        x[i] = ox[i] + cx;
                        z[i] = oz[i] + cz;
                    }
                }
            }
        }
    }

    /** Las que se quedaron sin nada debajo caen a donde se puedan apoyar. */
    private void support() {
        for (int level = 1; level <= MAXL; level++) {
            for (int i = 0; i < n; i++) {
                if (lay[i] != level) {
                    continue;
                }
                boolean ok = false;
                for (int j = 0; j < n && !ok; j++) {
                    if (tier[j] != tier[i] || lay[j] != level - 1) {
                        continue;
                    }
                    float dx = x[j] - x[i], dz = z[j] - z[i], m = (radius(i) + radius(j)) * 0.78F;
                    ok = dx * dx + dz * dz < m * m;
                }
                if (!ok) {
                    lay[i] = 0;
                    lay[i] = (byte) Math.min(level - 1, landing(i));
                }
            }
        }
    }

    /** Paredes y orillas: arriba caen por el frente del bloque; abajo, por el frente (ganas) o por los canales (se pierden). */
    private void edges(float pz, Fall f) {
        int w = 0;
        for (int i = 0; i < n; i++) {
            float r = radius(i);
            boolean gone = false;
            if (tier[i] == 0) {
                x[i] = Math.max(-W + r, Math.min(W - r, x[i]));
                if (z[i] > pz) {
                    float lx = x[i] + (hash(id[i], tick) - 0.5F) * 0.03F;
                    fx(DROP, x[i], z[i], lx, z[i] + 0.035F, lay[i], cap[i], id[i]);
                    f.drops++;
                    gone = true;
                }
            } else {
                boolean gutter = z[i] > GUTTER_Z && Math.abs(x[i]) > W - r * 0.25F;
                if (!gutter) {
                    x[i] = Math.max(-W + r * (z[i] > GUTTER_Z ? 0.2F : 1F), Math.min(W - r * (z[i] > GUTTER_Z ? 0.2F : 1F), x[i]));
                }
                if (gutter) {
                    fx(LOST, x[i], z[i], Math.signum(x[i]) * (W + 0.05F), z[i] + 0.02F, lay[i], cap[i], id[i]);
                    f.lost++;
                    gone = true;
                } else if (z[i] > FRONT) {
                    fx(WIN, x[i], z[i], x[i] * 0.6F, TRAY_Z, lay[i], cap[i], id[i]);
                    if (cap[i]) {
                        f.winCaps++;
                    } else {
                        f.win++;
                    }
                    gone = true;
                }
            }
            if (gone) {
                continue;
            }
            x[w] = x[i];
            z[w] = z[i];
            tier[w] = tier[i];
            lay[w] = lay[i];
            cap[w] = cap[i];
            id[w] = id[i];
            ox[w] = ox[i];
            oz[w] = oz[i];
            w++;
        }
        n = w;
    }

    /** Lo que va en el aire: al terminar su caída, se pone donde aterrizó. */
    private void air(float pz, Fall f) {
        int w = 0;
        for (int k = 0; k < fn; k++) {
            long age = tick - fs[k];
            int kind = fk[k];
            if (age < dur(k)) {
                copyFx(k, w++);
                continue;
            }
            switch (kind) {
                case CHUTE -> {
                    // sale por la punta del péndulo
                    float[] tp = tip(tick);
                    float vx = tip(tick)[0] - tip(tick - 1)[0];
                    if (Math.abs(tp[0]) < CUP_R) {
                        fx(CUP, tp[0], PIVOT_Z, 0, PIVOT_Z, 0, false, fid[k]);
                    } else {
                        float lx = Math.max(-W + R, Math.min(W - R, tp[0] + vx * DUR[TIP] * 0.6F));
                        float lz = PIVOT_Z + (hash(fid[k], 5) - 0.5F) * 0.08F;
                        fx(TIP, tp[0], PIVOT_Z, lx, lz, 0, false, fid[k]);
                    }
                }
                case CUP -> f.bonus++;
                case TIP, RAIN -> {
                    float cz = Math.max(WALL + R, Math.min(pz - R * 1.2F, fz1[k]));
                    int i = add(0, fx1[k], cz, fcap[k]);
                    if (i >= 0) {
                        id[i] = fid[k];
                    }
                    f.lands++;
                }
                case DROP -> {
                    float cz = Math.max(pz + R, fz1[k]);
                    int i = add(1, fx1[k], cz, fcap[k]);
                    if (i >= 0) {
                        id[i] = fid[k];
                    }
                    f.lands++;
                }
                default -> {
                    // WIN y LOST: ya se contaron al caer
                }
            }
        }
        fn = w;
    }

    private void copyFx(int from, int to) {
        if (from == to) {
            return;
        }
        fk[to] = fk[from];
        fs[to] = fs[from];
        fx0[to] = fx0[from];
        fz0[to] = fz0[from];
        fx1[to] = fx1[from];
        fz1[to] = fz1[from];
        flay[to] = flay[from];
        fcap[to] = fcap[from];
        fid[to] = fid[from];
    }

    // ------------------------------------------------------------------ para dibujar lo que va en el aire

    /** Dónde va la moneda en el aire k en el tick t (con fracción): {x, y, z, giro en vueltas, avance 0..1}. */
    public float[] fxPos(int k, double t) {
        int kind = fk[k];
        float f = (float) Math.max(0, Math.min(1, (t - fs[k]) / dur(k)));
        float spin = (hash(fid[k], 77) < 0.5F ? 1 : -1);
        switch (kind) {
            case CHUTE -> {
                float a = swing(t);
                float r = ARM * (0.15F + 0.85F * f * f);
                return new float[]{r * (float) StrictMath.sin(a), PIVOT_Y - r * (float) StrictMath.cos(a), PIVOT_Z, f * 1.5F, f};
            }
            case TIP, CUP -> {
                float y0 = tip(fs[k])[1];
                float y1 = kind == CUP ? CUP_Y : UP_Y;
                float x1 = kind == CUP ? 0 : fx1[k];
                return new float[]{fx0[k] + (x1 - fx0[k]) * f, y0 + (y1 - y0) * f * f, fz0[k] + (fz1[k] - fz0[k]) * f, f * 0.75F * spin, f};
            }
            case RAIN -> {
                return new float[]{fx0[k], 1.72F + (UP_Y - 1.72F) * f * f, fz0[k], f * 2 * spin, f};
            }
            case DROP -> {
                float y0 = UP_Y + flay[k] * T;
                return new float[]{fx0[k] + (fx1[k] - fx0[k]) * f, y0 + (LOW_Y - y0) * f * f, fz0[k] + (fz1[k] - fz0[k]) * f, f * 0.5F * spin, f};
            }
            default -> {
                float y0 = LOW_Y + flay[k] * T;
                return new float[]{fx0[k] + (fx1[k] - fx0[k]) * f, y0 + (TRAY_Y - y0) * f * f, fz0[k] + (fz1[k] - fz0[k]) * f, f * spin, f};
            }
        }
    }

    // ------------------------------------------------------------------ guardar y mandar

    private static int q(float v, float lo, float hi, int bits) {
        int m = (1 << bits) - 1;
        return Math.max(0, Math.min(m, Math.round((v - lo) / (hi - lo) * m)));
    }

    private static float uq(int v, float lo, float hi, int bits) {
        return lo + v / (float) ((1 << bits) - 1) * (hi - lo);
    }

    private static int pos(float px, float pz) {
        return q(px, -0.55F, 0.55F, 15) | (q(pz, -0.55F, 0.60F, 15) << 15);
    }

    public int[] pack() {
        int[] a = new int[6 + n * 2 + fn * 4];
        a[0] = 2;   // versión
        a[1] = n;
        a[2] = fn;
        a[3] = nextId;
        a[4] = (int) (tick >>> 31);
        a[5] = (int) (tick & 0x7FFFFFFF);
        int o = 6;
        for (int i = 0; i < n; i++) {
            a[o++] = pos(x[i], z[i]) | (lay[i] << 30);
            a[o++] = id[i] | (cap[i] ? 1 << 29 : 0) | (tier[i] << 30);
        }
        for (int k = 0; k < fn; k++) {
            a[o++] = fk[k] | (fcap[k] ? 8 : 0) | (flay[k] << 4) | ((int) Math.min(1 << 20, tick - fs[k] + 64) << 8);
            a[o++] = pos(fx0[k], fz0[k]);
            a[o++] = pos(fx1[k], fz1[k]);
            a[o++] = fid[k];
        }
        return a;
    }

    public void unpack(int[] a) {
        if (a == null || a.length < 6 || a[0] != 2) {
            n = 0;
            fn = 0;
            return;
        }
        n = Math.min(MAX, a[1]);
        fn = Math.min(FX_MAX, a[2]);
        if (a.length < 6 + n * 2 + fn * 4) {
            n = 0;
            fn = 0;
            return;
        }
        nextId = a[3];
        tick = ((long) a[4] << 31) | (a[5] & 0x7FFFFFFFL);
        int o = 6;
        for (int i = 0; i < n; i++) {
            int p = a[o++], b = a[o++];
            x[i] = uq(p & 0x7FFF, -0.55F, 0.55F, 15);
            z[i] = uq((p >>> 15) & 0x7FFF, -0.55F, 0.60F, 15);
            lay[i] = (byte) ((p >>> 30) & 3);
            id[i] = b & ((1 << 29) - 1);
            cap[i] = (b & (1 << 29)) != 0;
            tier[i] = (byte) ((b >>> 30) & 1);
        }
        for (int k = 0; k < fn; k++) {
            int h = a[o++], p0 = a[o++], p1 = a[o++];
            fk[k] = h & 7;
            fcap[k] = (h & 8) != 0;
            flay[k] = (byte) ((h >>> 4) & 15);
            fs[k] = tick - ((h >>> 8) - 64);
            fx0[k] = uq(p0 & 0x7FFF, -0.55F, 0.55F, 15);
            fz0[k] = uq((p0 >>> 15) & 0x7FFF, -0.55F, 0.60F, 15);
            fx1[k] = uq(p1 & 0x7FFF, -0.55F, 0.55F, 15);
            fz1[k] = uq((p1 >>> 15) & 0x7FFF, -0.55F, 0.60F, 15);
            fid[k] = a[o++];
        }
        Arrays.fill(cap, n, MAX, false);
    }

    // ------------------------------------------------------------------ BONUS

    /** Lo que sale en la pantalla del BONUS: 0 nada, o cuántas monedas llueven; -1 = cápsula. Con r de 0 a 1. */
    public static int bonusRoll(float r) {
        if (r < 0.030F) {
            return 15;    // ¡JACKPOT!
        }
        if (r < 0.110F) {
            return 6;
        }
        if (r < 0.330F) {
            return 3;
        }
        if (r < 0.360F) {
            return -1;
        }
        return 0;
    }
}
