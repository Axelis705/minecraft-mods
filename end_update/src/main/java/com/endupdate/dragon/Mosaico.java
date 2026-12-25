package com.endupdate.dragon;

/**
 * El piso de la arena: un patio redondo muy viejo, hecho con las mismas piedras de las torres. En el centro, pétalos alrededor del altar;
 * luego un aro de bronce, diez ojos con una luz adentro y un borde con picos, como una corona. De ahí sale un camino hacia cada torre y
 * alrededor de cada una hay una pista: por ahí se corre con la cadena. Está gastado: faltan pedazos, más mientras más lejos del centro.
 *
 * <p>Aquí solo se decide qué piedra va en cada lugar (una letra); quien la pone es {@link Torres}. Así se puede ver en un dibujo sin abrir
 * el juego.
 */
final class Mosaico {
    static final char NADA = ' ', LADRILLO = 'e', NEGRA = 'n', ROTA = 'r', PURPURA = 'p', PILAR = 'P', BRONCE = 'b', OXIDO = 'o', LLORA = 'l', LUZ = 'L', AMATISTA = 'a', HUESO = 'h';
    /** Hasta dónde llega el patio (ahí el piso está parejo). */
    static final double PATIO = 22.5;

    private Mosaico() {
    }

    /** {@code torres}: {x, z, radio} de cada una. */
    static char losa(int bx, int bz, double[][] torres) {
        double r = Math.hypot(bx, bz), lat = 99, medio = 0, hasta = 0, pista = 99;
        for (double[] t : torres) {
            double g = Math.hypot(t[0], t[1]), ux = t[0] / g, uz = t[1] / g, k = bx * ux + bz * uz, l = -bx * uz + bz * ux;
            if (k > 0 && Math.abs(l) < Math.abs(lat)) {
                lat = l;
                hasta = g - t[2] - 3;
            }
            pista = Math.min(pista, Math.hypot(bx - t[0], bz - t[1]) - t[2]);
        }
        // junto a la mitad entre dos caminos: cuánto se aleja de ella
        double paso = Math.PI * 2 / Math.max(1, torres.length), s = Math.asin(Math.max(-1, Math.min(1, lat / Math.max(0.01, r)))), m = (paso / 2 - Math.abs(s)) * r;
        medio = Math.abs(m);
        char c = dibujo(r, Math.abs(lat), medio, hasta, pista, bx, bz);
        if (c == NADA || c == LUZ || c == AMATISTA) {
            return c;
        }
        // lo gastado: manchas grandes y algún bloque suelto
        double falta = r < 14 ? 0.17 : r < PATIO + 5 ? 0.17 + (r - 14) * 0.012 : r < 33 ? 0.24 : 0.31;
        if (pista < 9.5) {
            falta = 0.31;
        }
        if (mancha(bx, bz) < falta || azar(bx, 3, bz) < 5) {
            return NADA;
        }
        int n = azar(bx, 5, bz);
        return c == NEGRA && n < 60 ? ROTA : c == BRONCE && n < 90 ? OXIDO : c;
    }

    private static char dibujo(double r, double lat, double medio, double hasta, double pista, int bx, int bz) {
        // la pista alrededor de la torre
        if (pista < 9.4) {
            return pista < 3.4 ? NADA : pista >= 8.4 ? NEGRA : pista >= 7.5 ? BRONCE : pista < 4.4 ? NEGRA : (azar(bx, 9, bz) & 7) == 0 ? PURPURA : LADRILLO;
        }
        if (r < 6.2) {
            return NADA;
        }
        // los caminos
        if (r > 14.9 && r < hasta && lat < 2.45) {
            if (lat >= 1.55) {
                return NEGRA;
            }
            int k = (int) Math.floor(r) % 5;
            return lat < 0.6 ? k == 0 ? LLORA : PILAR : PURPURA;
        }
        if (r < 7.4) {
            return NEGRA;
        }
        if (r < 13) {
            // pétalos entre camino y camino
            double w = 2.75 * Math.sin(Math.PI * Math.pow((r - 7.2) / 5.9, 0.75));
            return medio < 0.5 && r > 9.4 && r < 11.2 ? AMATISTA : medio < w - 0.95 ? PURPURA : medio < w ? HUESO : LADRILLO;
        }
        if (r < 14.1) {
            return BRONCE;
        }
        if (r < 15) {
            return NEGRA;
        }
        if (r < 21.2) {
            // los ojos
            double u = medio, v = Math.abs(r - 18.1), d = u * 0.72 + v;
            return d < 0.62 ? LUZ : d < 1.35 ? AMATISTA : d < 2.25 ? LADRILLO : d < 3.1 ? NEGRA : LADRILLO;
        }
        if (r < PATIO) {
            return NEGRA;
        }
        // los picos de la corona, entre camino y camino
        double pico = PATIO + 5.2 * (1 - medio / 5.0);
        return r < pico - 2.6 ? HUESO : r < pico - 1.3 ? LADRILLO : r < pico ? NEGRA : NADA;
    }

    /** Ruido suave de 0 a 1 (manchas de unos cinco bloques). */
    private static double mancha(int x, int z) {
        return 0.84 * suave(x / 5.5, z / 5.5, 21) + 0.16 * suave(x / 2.2, z / 2.2, 33);
    }

    private static double suave(double x, double z, int k) {
        int a = (int) Math.floor(x), b = (int) Math.floor(z);
        double u = x - a, v = z - b;
        u = u * u * (3 - 2 * u);
        v = v * v * (3 - 2 * v);
        double p = azar(a, k, b) * (1 - u) + azar(a + 1, k, b) * u, q = azar(a, k, b + 1) * (1 - u) + azar(a + 1, k, b + 1) * u;
        return (p * (1 - v) + q * v) / 255.0;
    }

    static int azar(int x, int y, int z) {
        int n = x * 73856093 ^ y * 19349663 ^ z * 83492791;
        n = (n ^ n >>> 13) * 1274126177;
        return (n ^ n >>> 16) & 0xFF;
    }
}
