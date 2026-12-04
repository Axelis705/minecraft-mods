package com.casino.game;

/**
 * Skee-Ball (sala recreativa): el recorrido de una bola. Rueda por la pista, sube la rampita, salta y cae en el tablero inclinado de los
 * aros (10, 20, 30, 40, 50 y los de 100 en las esquinas de arriba). Si no cae en un aro, rueda hacia abajo hasta el de 10. Si no le
 * alcanza la fuerza para la rampa, regresa sin puntos. Todo determinista (puntería, fuerza y semilla): el servidor y los clientes ven la
 * misma bola. Sin nada de Minecraft ({@code tests/SkeeTest}).
 * <p>
 * Coordenadas de la máquina: x a la derecha del jugador, z hacia el jugador, y desde el piso. La máquina mide dos bloques de fondo.
 */
public final class SkeePhysics {
    public static final float R = 0.045F;
    /** La pista (altura), de dónde sale la bola y dónde empieza la rampita. */
    public static final float LANE_Y = 0.80F, START_Z = 0.30F, RAMP_Z0 = -0.70F, RAMP_Z1 = -0.86F, RAMP_H = 0.11F;
    /** Ancho de la pista (las orillas). */
    public static final float HALF_W = 0.36F;
    /** El tablero de los aros: plano inclinado de (z0, y0) abajo a (z1, y1) arriba. */
    public static final float BOARD_Z0 = -0.98F, BOARD_Y0 = 0.86F, BOARD_Z1 = -1.42F, BOARD_Y1 = 1.30F;
    public static final float G = 0.020F;
    /** Ángulo con que sale de la rampa (más empinado que el tablero, para que vuele y caiga encima). */
    public static float LAUNCH_SIN = 0.82F, LAUNCH_COS = 0.57F;
    public static final int MAX_TICKS = 90;
    /** Bolas por moneda y lo que tarda en estar lista la siguiente. */
    public static final int BALLS = 9;
    public static final int RELOAD_TICKS = 14;

    /** Los aros: valor, centro (x, s: distancia sobre el tablero desde abajo) y radio. Del más chico al más grande. */
    public static final int[] VALUE = {100, 100, 50, 40, 30, 20, 10};
    public static final float[] HX = {-0.26F, 0.26F, 0F, 0F, 0F, 0F, 0F};
    public static final float[] HS = {0.56F, 0.56F, 0.52F, 0.30F, 0.30F, 0.30F, 0.08F};
    public static final float[] HR = {0.040F, 0.040F, 0.038F, 0.045F, 0.090F, 0.135F, 0.11F};

    /** Largo del tablero (s de 0 a esto). */
    public static float boardLen() {
        float dz = BOARD_Z0 - BOARD_Z1, dy = BOARD_Y1 - BOARD_Y0;
        return (float) Math.sqrt(dz * dz + dy * dy);
    }

    /** Un punto del tablero: (x, s) a coordenadas {x, y, z}, un poquito separado de la superficie (off). */
    public static float[] onBoard(float x, float s, float off) {
        float len = boardLen();
        float dz = (BOARD_Z1 - BOARD_Z0) / len, dy = (BOARD_Y1 - BOARD_Y0) / len;
        // normal del tablero (hacia el jugador y arriba)
        float nz = dy, ny = -dz;
        return new float[]{x, BOARD_Y0 + dy * s + ny * off, BOARD_Z0 + dz * s + nz * off};
    }

    /** Qué aro hay en (x, s) del tablero (índice en VALUE) o -1. Los de 30 y 20 son anillos alrededor del de 40. */
    public static int holeAt(float x, float s) {
        for (int i = 0; i < VALUE.length; i++) {
            float dx = x - HX[i], ds = s - HS[i];
            if (dx * dx + ds * ds < HR[i] * HR[i]) {
                return i;
            }
        }
        return -1;
    }

    public static final class Path {
        public final float[] x, y, z;
        public final int ticks;
        /** Puntos (0, 10, ... 100), en qué tick cae al aro, en qué tick llegó al tablero (-1 si no llegó) y en qué aro (índice o -1). */
        public final int points, inAt, landAt, hole;

        Path(float[] x, float[] y, float[] z, int ticks, int points, int inAt, int landAt, int hole) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.ticks = ticks;
            this.points = points;
            this.inAt = inAt;
            this.landAt = landAt;
            this.hole = hole;
        }

        public float[] at(double t) {
            int i = (int) Math.max(0, Math.min(ticks - 1, Math.floor(t)));
            int j = Math.min(ticks - 1, i + 1);
            float f = (float) Math.max(0, Math.min(1, t - i));
            return new float[]{x[i] + (x[j] - x[i]) * f, y[i] + (y[j] - y[i]) * f, z[i] + (z[j] - z[i]) * f};
        }
    }

    private SkeePhysics() {
    }

    private static float hash(long seed, int k) {
        long h = seed * 0x9E3779B97F4A7C15L + k * 0xC2B2AE3D27D4EB4FL + 0x165667B19E3779F9L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 27;
        return (h >>> 40) / (float) (1L << 24);
    }

    /** Altura de la rampita en z (0 antes, sube recto hasta RAMP_H en RAMP_Z1). */
    public static float rampY(float z) {
        if (z >= RAMP_Z0) {
            return 0;
        }
        if (z <= RAMP_Z1) {
            return RAMP_H;
        }
        return RAMP_H * (RAMP_Z0 - z) / (RAMP_Z0 - RAMP_Z1);
    }

    /** Rueda una bola: aim de -1 a 1 (izquierda a derecha), power de 0 a 1. */
    public static Path simulate(float aim, float power, long seed) {
        float[] ax = new float[MAX_TICKS], ay = new float[MAX_TICKS], az = new float[MAX_TICKS];
        float p = Math.max(0, Math.min(1, power + (hash(seed, 1) - 0.5F) * 0.012F));
        float speed = 0.05F + 0.13F * p;
        float vx = aim * 0.0085F * (0.6F + 0.4F * speed / 0.14F) + (hash(seed, 2) - 0.5F) * 0.0012F;
        float px = aim * 0.12F, pz = START_Z, py = LANE_Y + R;
        int n = 0, points = 0, inAt = -1, landAt = -1, hole = -1;
        int phase = 0;   // 0 rodando, 1 volando, 2 en el tablero (rodando hacia abajo), 3 cayendo en el aro, 4 regresa (no alcanzó)
        float vy = 0, vz = -speed;
        float bs = 0, bx = 0;   // posición en el tablero
        int sinkT = 0;
        float len = boardLen();
        for (int t = 0; t < MAX_TICKS; t++) {
            ax[t] = px;
            ay[t] = py;
            az[t] = pz;
            n = t + 1;
            if (phase == 0) {
                // rodando por la pista y la rampita: la rampita le quita velocidad
                float before = rampY(pz);
                pz += vz;
                px += vx;
                if (Math.abs(px) > HALF_W - R) {
                    px = Math.signum(px) * (HALF_W - R);
                    vx = -vx * 0.5F;
                }
                float after = rampY(pz);
                float v2 = vz * vz - 2.8F * G * (after - before);
                vz *= 0.996F;
                if (v2 <= 0.0001F && pz < RAMP_Z0) {
                    phase = 4;   // no le alcanzó: se regresa
                    vz = 0.02F;
                } else if (after > before) {
                    vz = -(float) Math.sqrt(Math.max(0, v2));
                }
                py = LANE_Y + R + after;
                if (pz <= RAMP_Z1) {
                    // sale volando por la punta de la rampa
                    phase = 1;
                    float v = -vz;
                    vy = v * LAUNCH_SIN;
                    vz = -v * LAUNCH_COS;
                }
            } else if (phase == 1) {
                // volando (4 pasitos por tick para no atravesar el tablero)
                float dz = (BOARD_Z1 - BOARD_Z0) / len, dy = (BOARD_Y1 - BOARD_Y0) / len;
                for (int k = 0; k < 4 && phase == 1; k++) {
                    vy -= G / 4;
                    px += vx / 4;
                    py += vy / 4;
                    pz += vz / 4;
                    if (Math.abs(px) > HALF_W - R) {
                        px = Math.signum(px) * (HALF_W - R);
                        vx = -vx * 0.5F;
                    }
                    float s = (pz - BOARD_Z0) * dz + (py - BOARD_Y0) * dy;
                    float off = (pz - BOARD_Z0) * dy - (py - BOARD_Y0) * dz;   // altura sobre el tablero
                    if (pz < BOARD_Z0 && off <= R) {
                        bs = Math.max(0, Math.min(len, s));
                        bx = px;
                        landAt = t;
                        int h = holeAt(bx, bs);
                        if (h >= 0) {
                            hole = h;
                            phase = 3;
                            inAt = t;
                        } else {
                            phase = 2;
                        }
                    } else if (pz < BOARD_Z1 - 0.02F || py > 1.95F) {
                        // contra la red del fondo: cae arriba del tablero
                        bs = len;
                        bx = px;
                        landAt = t;
                        phase = 2;
                    }
                }
            } else if (phase == 2) {
                // rueda hacia abajo por el tablero; si pasa por un aro, cae ahí
                bs -= 0.035F;
                bx *= 0.96F;
                float[] q = onBoard(bx, Math.max(0, bs), R);
                px = q[0];
                py = q[1];
                pz = q[2];
                if (bs <= HS[6]) {
                    hole = 6;
                    phase = 3;
                    inAt = t;
                }
            } else if (phase == 3) {
                // se mete en el aro
                float[] q = onBoard(HX[hole] * 0.5F + bx * 0.5F, HS[hole] * 0.5F + Math.max(0, bs) * 0.5F, R - 0.03F * (++sinkT));
                px = q[0];
                py = q[1];
                pz = q[2];
                if (sinkT >= 4) {
                    points = VALUE[hole];
                    break;
                }
            } else {
                // regresa por la pista hacia ti y se acaba
                pz += vz;
                py = LANE_Y + R + rampY(pz);
                if (pz > -0.2F) {
                    break;
                }
            }
        }
        return new Path(ax, ay, az, n, points, inAt, landAt, hole);
    }

    /** Boletos por los puntos de un juego (9 bolas). */
    public static int tickets(int score) {
        return score <= 0 ? 0 : Math.min(12, score / DIVISOR);
    }

    public static final int DIVISOR = 80;
}
