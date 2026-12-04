package com.casino.game;

/**
 * La máquina de canasta (sala recreativa): el vuelo de un balón, con rebotes en el aro y en el tablero. Todo determinista (sale de la
 * puntería, la fuerza y una semilla), así el servidor sabe si encestó y los clientes dibujan el mismo vuelo sin mandarlo tick por tick.
 * Sin nada de Minecraft ({@code tests/HoopTest}).
 * <p>
 * Coordenadas de la máquina (como el renderizador): x a la derecha del jugador, z hacia el jugador, y desde el piso. La máquina mide dos
 * bloques de fondo: el aro está en el bloque de atrás.
 */
public final class HoopPhysics {
    /** Dónde sale el balón (de tus manos) y dónde está el aro. */
    public static final float START_X = 0F, START_Y = 1.33F, START_Z = 0.40F;
    public static final float HOOP_Y = 1.70F, HOOP_Z = -1.22F;
    /** Radio del aro, del balón y grueso del aro. */
    public static final float RIM_R = 0.105F, BALL_R = 0.055F, RIM_T = 0.009F;
    /** El tablero (plano en z) y su tamaño. */
    public static final float BOARD_Z = -1.36F, BOARD_X = 0.34F, BOARD_Y0 = 1.52F, BOARD_Y1 = 1.98F;
    /** Paredes de la jaula y piso (rampa que regresa el balón). */
    public static final float WALL = 0.44F, CEIL = 2.35F;
    public static final float G = 0.024F;
    /** Vuelo ideal (ticks) y velocidades del tiro perfecto (fuerza 0.5, puntería 0). */
    public static final int T_IDEAL = 14;
    public static final int MAX_TICKS = 70;
    /** El juego: duración, último tramo (aro que se mueve y canastas de 3), cada cuánto hay balón. */
    public static final int GAME_TICKS = 30 * 20;
    public static final int FINAL_TICKS = 10 * 20;
    public static final int RELOAD_TICKS = 11;
    /** Eventos de un vuelo. */
    public static final int EV_RIM = 1, EV_BOARD = 2, EV_SCORE = 4;

    /** Un vuelo: posiciones por tick y si encestó (en qué tick). */
    public static final class Path {
        public final float[] x, y, z;
        public final int ticks;
        public final int scoredAt;
        public final int rimHits;
        public final int boardHit;
        /** Lo que pasó en cada tick (para sonidos y chispas): {@link #EV_RIM}, {@link #EV_BOARD}, {@link #EV_SCORE}. */
        public final byte[] ev;

        Path(float[] x, float[] y, float[] z, int ticks, int scoredAt, int rimHits, int boardHit, byte[] ev) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.ticks = ticks;
            this.scoredAt = scoredAt;
            this.rimHits = rimHits;
            this.boardHit = boardHit;
            this.ev = ev;
        }

        /** ¿Pasó este evento en el tick t? */
        public boolean at(int t, int what) {
            return t >= 0 && t < ticks && (ev[t] & what) != 0;
        }

        public boolean scored() {
            return scoredAt >= 0;
        }

        /** Posición con fracción de tick: {x, y, z}. */
        public float[] at(double t) {
            int i = (int) Math.max(0, Math.min(ticks - 1, Math.floor(t)));
            int j = Math.min(ticks - 1, i + 1);
            float f = (float) Math.max(0, Math.min(1, t - i));
            return new float[]{x[i] + (x[j] - x[i]) * f, y[i] + (y[j] - y[i]) * f, z[i] + (z[j] - z[i]) * f};
        }
    }

    private HoopPhysics() {
    }

    /** Dónde está el aro (x) en el tick t del juego: quieto, y en el último tramo va y viene. */
    public static float hoopX(long gameTick) {
        long fin = GAME_TICKS - FINAL_TICKS;
        if (gameTick < fin) {
            return 0;
        }
        return (float) (0.16 * StrictMath.sin((gameTick - fin) * Math.PI * 2 / 70.0));
    }

    private static float hash(long seed, int k) {
        long h = seed * 0x9E3779B97F4A7C15L + k * 0xC2B2AE3D27D4EB4FL + 0x165667B19E3779F9L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 27;
        return (h >>> 40) / (float) (1L << 24);
    }

    /**
     * Simula un tiro: aim de -1 a 1 (izquierda a derecha), power de 0 a 1 (0.5 = la justa), lanzado en el tick {@code gameTick} del
     * juego (para saber dónde está el aro).
     */
    public static Path simulate(float aim, float power, long seed, long gameTick) {
        float dy = HOOP_Y - START_Y, dz = HOOP_Z - START_Z;
        float vz0 = dz / T_IDEAL;
        // (con 4 pasos por tick la gravedad baja un poquito más que la cuenta exacta: se compensa)
        float vy0 = (dy + 0.5F * G * T_IDEAL * (T_IDEAL + 0.25F)) / T_IDEAL;
        // un poquito de azar en cada tiro (la mano no es perfecta)
        float k = 0.82F + 0.36F * power + (hash(seed, 1) - 0.5F) * 0.012F;
        float vx = aim * 0.028F + (hash(seed, 2) - 0.5F) * 0.004F;
        float vy = vy0 * (0.91F + 0.18F * power), vz = vz0 * k;
        float px = START_X, py = START_Y, pz = START_Z;
        float[] ax = new float[MAX_TICKS], ay = new float[MAX_TICKS], az = new float[MAX_TICKS];
        byte[] ev = new byte[MAX_TICKS];
        int scored = -1, rim = 0, board = -1;
        int n = 0;
        boolean done = false;
        int sub = 4;
        for (int t = 0; t < MAX_TICKS; t++) {
            ax[t] = px;
            ay[t] = py;
            az[t] = pz;
            if (done) {
                break;
            }
            n = t + 1;
            float hx = hoopX(gameTick + t);
            for (int s = 0; s < sub; s++) {
                float oy = py;
                vy -= G / sub;
                px += vx / sub;
                py += vy / sub;
                pz += vz / sub;
                // ¿pasó por el aro hacia abajo?
                if (scored < 0 && oy >= HOOP_Y && py < HOOP_Y && vy < 0) {
                    float ddx = px - hx, ddz = pz - HOOP_Z;
                    if (ddx * ddx + ddz * ddz < (RIM_R - BALL_R * 0.35F) * (RIM_R - BALL_R * 0.35F)) {
                        scored = t;
                        ev[t] |= EV_SCORE;
                        vx *= 0.3F;
                        vz *= 0.3F;
                    }
                }
                // aro: el punto más cercano del círculo del aro
                float rx = px - hx, rz = pz - HOOP_Z;
                float rl = (float) Math.sqrt(rx * rx + rz * rz);
                if (rl > 1e-4F) {
                    float cx = hx + rx / rl * RIM_R, cz = HOOP_Z + rz / rl * RIM_R;
                    float nx = px - cx, ny = py - HOOP_Y, nz = pz - cz;
                    float d = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                    float min = BALL_R + RIM_T;
                    if (d < min && d > 1e-4F) {
                        nx /= d;
                        ny /= d;
                        nz /= d;
                        float vn = vx * nx + vy * ny + vz * nz;
                        if (vn < 0) {
                            float e = 0.55F;
                            vx -= (1 + e) * vn * nx;
                            vy -= (1 + e) * vn * ny;
                            vz -= (1 + e) * vn * nz;
                            rim++;
                            if (-vn > 0.004F) {
                                ev[t] |= EV_RIM;
                            }
                        }
                        px += nx * (min - d);
                        py += ny * (min - d);
                        pz += nz * (min - d);
                    }
                }
                // tablero
                if (pz - BALL_R < BOARD_Z && Math.abs(px) < BOARD_X && py > BOARD_Y0 && py < BOARD_Y1 && vz < 0) {
                    pz = BOARD_Z + BALL_R;
                    vz = -vz * 0.78F;
                    ev[t] |= EV_BOARD;
                    if (board < 0) {
                        board = t;
                    }
                }
                // paredes y techo de la jaula
                if (Math.abs(px) > WALL - BALL_R) {
                    px = Math.signum(px) * (WALL - BALL_R);
                    vx = -vx * 0.5F;
                }
                if (py > CEIL - BALL_R && vy > 0) {
                    py = CEIL - BALL_R;
                    vy = -vy * 0.4F;
                }
                if (pz < BOARD_Z - 0.06F) {
                    pz = BOARD_Z - 0.06F;
                    vz = Math.abs(vz) * 0.4F;
                }
            }
            // ya cayó a la rampa: termina el vuelo (el balón rueda de regreso aparte)
            if (py < 0.85F) {
                done = true;
            }
        }
        return new Path(ax, ay, az, n, scored, rim, board, ev);
    }

    /** Puntos de una canasta: 2, y 3 en el último tramo. */
    public static int points(long gameTick) {
        return gameTick >= GAME_TICKS - FINAL_TICKS ? 3 : 2;
    }

    /** Boletos por los puntos de un juego (1 moneda = 5 fichas, 1 boleto = 1 ficha). */
    public static int tickets(int points) {
        if (points <= 0) {
            return 0;
        }
        return Math.min(10, points / 11);
    }
}
