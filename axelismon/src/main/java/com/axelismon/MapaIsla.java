package com.axelismon;

/** Cómo se reparte la isla entre las 9 zonas del mapa. Lo usan igual el servidor (qué dibujar) y el cliente (dónde van las nubes). */
public final class MapaIsla {
    private MapaIsla() {
    }

    public static final int X0 = -1472;
    public static final int Z0 = -1472;
    public static final int ANCHO = 3008;
    public static final int ALTO = 2944;
    /** El centro de cada zona (la 0 no se usa). */
    public static final int[][] CENTRO = {{0, 0}, {-20, 880}, {-675, 675}, {-985, -10}, {-715, -660}, {0, -945}, {680, -690}, {998, 26}, {670, 670}, {0, 0}};
    public static final String[] NOMBRE = {"", "Pueblo Raíz", "Ciudad Pétalo", "Pueblo Cobre", "Bahía Azul", "Ciudad Nevada", "Bosque Sombrío", "Puerto Volcán", "Pradera Alta", "Ciudad Corona"};

    /** De qué zona es ese punto: la ciudad más cercana, con la frontera ondulada para que no se vea cortada con regla. */
    public static int zona(int x, int z) {
        double a = x + 26 * Math.sin(z * 0.013 + 1) + 11 * Math.sin(z * 0.041);
        double b = z + 26 * Math.sin(x * 0.012 + 2) + 11 * Math.sin(x * 0.037);
        int q = 1;
        double m = Double.MAX_VALUE;
        for (int i = 1; i < CENTRO.length; i++) {
            double dx = a - CENTRO[i][0];
            double dz = b - CENTRO[i][1];
            double d = dx * dx + dz * dz;
            if (d < m) {
                m = d;
                q = i;
            }
        }
        return q;
    }

    /** ¿Ese punto es de la zona o está casi en su orilla? Los dibujos se enciman un poco para que no quede una raya entre dos zonas. */
    public static boolean toca(int x, int z, int zona) {
        int m = 12;
        return zona(x, z) == zona || zona(x + m, z) == zona || zona(x - m, z) == zona || zona(x, z + m) == zona || zona(x, z - m) == zona;
    }

    /** El rectángulo {x0, z0, x1, z1} que la contiene, alineado a pedazos de 16. */
    public static int[] caja(int zona) {
        int[] r = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (int x = X0; x < X0 + ANCHO; x += 8) {
            for (int z = Z0; z < Z0 + ALTO; z += 8) {
                if (zona(x, z) == zona) {
                    r[0] = Math.min(r[0], x);
                    r[1] = Math.min(r[1], z);
                    r[2] = Math.max(r[2], x);
                    r[3] = Math.max(r[3], z);
                }
            }
        }
        r[0] = Math.max(X0, (r[0] - 16) & ~15);
        r[1] = Math.max(Z0, (r[1] - 16) & ~15);
        r[2] = Math.min(X0 + ANCHO, (r[2] + 31) & ~15);
        r[3] = Math.min(Z0 + ALTO, (r[3] + 31) & ~15);
        return r;
    }
}
