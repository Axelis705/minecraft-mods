package com.coleccionista.mapa;

/**
 * La sala de la caja sorpresa (capítulo 4): un teatrito de juguetes. Al centro, un piso redondo; alrededor, gradas en herradura (dos
 * escalones) con las sillas mirando al centro; la herradura se abre al este, hacia el escenario alto donde está la caja sorpresa gigante
 * (con su manivela al frente). Al escenario se sube por unos escalones de madera con barandal. Se llega por el pasillo de servicio
 * ({@link Pasaje}), por el muro del oeste.
 * <pre>
 *   x: 0 ... 63   z: -1 ... 43   y: -1 ... 15
 *   el pasillo x 2..15 (entra al salón por x 16), el salón x 17..61 / z 0..42 (alto 13)
 *   el centro de la herradura (35, 21): piso redondo hasta r 4.5; grada 1 (y 1) de r 5 a 7.4; grada 2 (y 2) de r 7.4 a 10
 *   el escenario x 46..58 / z 11..31 (se pisa en y 3); la caja en (52, 21); los escalones al centro del frente (x 44..45)
 * </pre>
 * Marcas: {@code sor.silla.N} (las sillas, con el yaw hacia el centro), {@code sor.centro}, {@code sor.entrada}, {@code sor.caja} (donde
 * va la caja, en el piso del escenario), {@code sor.manivela} (donde se para quien le da cuerda), {@code sor.subida} (al pie de los
 * escalones), {@code sor.zapatos.K} (donde caen los zapatos: el piso redondo del centro), {@code sor.luz.K} (las luces; el yaw es el nivel),
 * {@code sor.pantalla} y el pasillo {@code pas_sor}.
 */
public final class SalaSorpresa {
    private static final String C = "coleccionista:";
    public static final int HX0 = 17, HX1 = 61, HZ0 = 0, HZ1 = 42, ALTO = 13;
    /** El centro de la herradura. */
    public static final int CX = 35, CZ = 21;
    /** La caja (bloque del piso del escenario donde va su centro). */
    public static final int BX = 52, BZ = 21, PISO_ESCENARIO = 3;
    /** El telón de enfrente del escenario: en x 47, de z 10 a 32, de y 3 a 7 (la barra en y 8 y la pantalla arriba, en y 11). */
    public static final int TELON_X = 47, TELON_Z0 = 10, TELON_Z1 = 32, TELON_ARRIBA = 7;
    public static int sillas, zapatos, luces;

    private SalaSorpresa() {
    }

    public static Plano crear(long semilla) {
        Plano p = new Plano(semilla);
        sillas = 0;
        zapatos = 0;
        luces = 0;
        p.caja(0, -1, -1, 63, ALTO + 2, 43, C + "ladrillo_oscuro");
        Pasaje.pasillo(p, "pas_sor", new Marco(2, 26, 270), Pasaje.CIRCO);
        // se llega caminando desde la sala anterior (el pasillo de en medio es la zona "paso_...")
        Salida.llegada(p, C + "madera_pulida");
        salon(p);
        herradura(p);
        escenario(p);
        // la puerta de salida hacia el capítulo siguiente (hacia adelante)
        Salida.puerta(p, "salida.sorpresa", 62, 39, 63, C + "madera_pulida");
        adornos(p);
        return p;
    }

    // ------------------------------------------------------------------ los adornos: un teatro de juguetes

    /**
     * Juguetes por todos lados: tiras de banderines cruzando el techo, marionetas de payaso colgando, ruedas de la fortuna en el muro de la
     * entrada, montones de juguetes en las esquinas (cubos, tambores, trompos, caballitos, cajitas sorpresa y globos), soldaditos en fila
     * contra los muros y regalos gigantes a los lados del escenario. Nada en el camino a las gradas, al escenario ni a la salida.
     */
    private static void adornos(Plano p) {
        // banderines (cuatro tiras a lo largo, debajo de la carpa)
        for (int z : new int[] {HZ0 + 5, HZ0 + 13, HZ1 - 13, HZ1 - 5}) {
            for (int x = HX0 + 1; x <= 44; x++) {
                if (p.vacio(x, ALTO - 1, z)) {
                    p.set(x, ALTO - 1, z, C + "banderines[facing=north]");
                }
            }
        }
        // marionetas colgando frente a los muros del norte y del sur (arriba de los estandartes)
        for (int x = HX0 + 6; x <= 42; x += 6) {
            p.colgar(x, 10, HZ0 + 2, C + "marioneta[facing=south]");
            p.colgar(x + 3, 10, HZ1 - 2, C + "marioneta[facing=north]");
        }
        // ruedas de la fortuna en el muro de la entrada y el letrero de la función arriba de la puerta
        p.set(HX0, 8, CZ - 6, C + "ruleta[facing=east]");
        p.set(HX0, 8, CZ + 6, C + "ruleta[facing=east]");
        p.letrero(HX0, 4, CZ, "", "east", "gold", "¡GRAN FUNCIÓN!", "Don Resorte");
        // los montones de juguetes en las esquinas del oeste (y su espejo al sur)
        for (int lado = 0; lado < 2; lado++) {
            boolean sur = lado == 1;
            int zb = sur ? HZ1 : HZ0, d = sur ? -1 : 1;
            String hacia = sur ? "north" : "south";
            p.set(HX0 + 2, 1, zb + d, C + "cubos_letras[facing=" + hacia + "]");
            p.set(HX0 + 4, 1, zb, C + "cubos_letras[facing=east]");
            p.set(HX0 + 6, 1, zb + d, C + "tambor[facing=" + hacia + "]");
            p.set(HX0 + 3, 1, zb + 4 * d, C + "caballito[facing=east]");
            p.set(HX0 + 7, 1, zb + 4 * d, C + "trompo[facing=" + hacia + "]");
            p.set(HX0 + 8, 1, zb, C + "caja_juguete[facing=" + hacia + "]");
            p.set(HX0 + 1, 1, zb + 7 * d, C + "globos[facing=east,half=lower]");
            p.set(HX0 + 1, 2, zb + 7 * d, C + "globos[facing=east,half=upper]");
            p.set(HX0 + 9, 1, zb + 2 * d, C + "trompo[facing=east]");
            // soldaditos en fila contra el muro (del norte y del sur), mirando al centro
            for (int x = HX0 + 13; x <= 43; x += 5) {
                p.set(x, 1, zb, C + "soldadito[facing=" + hacia + ",half=lower]");
                p.set(x, 2, zb, C + "soldadito[facing=" + hacia + ",half=upper]");
            }
            // regalos gigantes junto al escenario (lana de colores con su listón) y globos
            int z0 = sur ? HZ1 - 7 : HZ0 + 3;
            regalo(p, 49, z0, 2, "minecraft:red_wool", "minecraft:yellow_wool");
            regalo(p, 52, z0 + 1, 1, "minecraft:blue_wool", "minecraft:white_wool");
            regalo(p, 54, z0 - (sur ? -2 : 1), 2, "minecraft:lime_wool", "minecraft:red_wool");
            p.set(47, 1, z0 + 2, C + "caja_juguete[facing=" + hacia + "]");
            p.set(56, 1, z0 + (sur ? 3 : -1), C + "globos[facing=west,half=lower]");
            p.set(56, 2, z0 + (sur ? 3 : -1), C + "globos[facing=west,half=upper]");
        }
    }

    /** Un regalo gigante de {@code t} x {@code t} x {@code t}: caja de lana con un listón en cruz y moño arriba. */
    private static void regalo(Plano p, int x0, int z0, int t, String caja, String liston) {
        int mx = x0 + t / 2, mz = z0 + t / 2;
        for (int x = x0; x < x0 + t; x++) {
            for (int z = z0; z < z0 + t; z++) {
                for (int y = 1; y <= t; y++) {
                    boolean cinta = t > 1 ? (x == mx || z == mz) : false;
                    p.set(x, y, z, cinta ? liston : caja);
                }
            }
        }
        p.set(mx, t + 1, mz, liston.replace("wool", "carpet"));
    }

    private static void luz(Plano p, int x, int y, int z, int nivel) {
        p.set(x, y, z, "light[level=" + nivel + "]");
        p.marca("sor.luz." + luces++, x, y, z, nivel);
    }

    private static double r(int x, int z) {
        return Math.sqrt((x - CX) * (x - CX) + (z - CZ) * (z - CZ));
    }

    /** El ángulo (grados, -180..180) desde el centro: 0 es el este (el escenario), 90 el sur. */
    private static double ang(double x, double z) {
        return Math.toDegrees(Math.atan2(z - CZ, x - CX));
    }

    // ------------------------------------------------------------------ el salón

    private static void salon(Plano p) {
        for (int x = HX0; x <= HX1; x++) {
            for (int z = HZ0; z <= HZ1; z++) {
                p.set(x, 0, z, C + "parquet");
                for (int y = 1; y <= ALTO; y++) {
                    p.set(x, y, z, "air");
                }
                p.set(x, ALTO + 1, z, C + "madera_pulida");
            }
        }
        // las paredes: terciopelo oscuro entre molduras doradas, como un teatro viejo
        for (int y = 1; y <= ALTO; y++) {
            String b = y <= 2 ? C + "panel_madera" : y == 3 || y == ALTO ? C + "marco_dorado" : C + "acolchado";
            for (int x = HX0 - 1; x <= HX1 + 1; x++) {
                p.set(x, y, HZ0 - 1, b);
                p.set(x, y, HZ1 + 1, b);
            }
            for (int z = HZ0; z <= HZ1; z++) {
                String w = p.get(HX0 - 1, y, z);
                if (w == null || !w.contains("puerta")) {
                    p.set(HX0 - 1, y, z, b);
                }
                p.set(HX1 + 1, y, z, b);
            }
        }
        // el techo: una carpa de rayas que sale del centro (como un circo)
        for (int x = HX0; x <= HX1; x++) {
            for (int z = HZ0; z <= HZ1; z++) {
                int t = (int) Math.floor((ang(x, z) + 180) / 15.0);
                // encima del escenario la carpa va un bloque más arriba: cuando Resortes salta (con el rebote) no la atraviesa
                boolean escenario = x >= 46 && z >= 11 && z <= 31;
                p.set(x, escenario ? ALTO + 1 : ALTO, z, t % 2 == 0 ? "minecraft:red_wool" : "minecraft:white_wool");
            }
        }
        p.set(CX, ALTO - 1, CZ, C + "cadena");
        p.set(CX, ALTO - 2, CZ, C + "arana");
        // estandartes y repisas con muñecas en las paredes del norte y del sur
        for (int x = HX0 + 3; x <= HX1 - 16; x += 5) {
            p.set(x, 7, HZ0, C + "estandarte_rojo[facing=south,half=lower]");
            p.set(x, 8, HZ0, C + "estandarte_rojo[facing=south,half=upper]");
            p.set(x, 7, HZ1, C + "estandarte_rojo[facing=north,half=lower]");
            p.set(x, 8, HZ1, C + "estandarte_rojo[facing=north,half=upper]");
        }
        for (int x = HX0 + 1; x <= HX1 - 15; x++) {
            p.set(x, 5, HZ0, C + "losa_madera[type=top]");
            p.set(x, 5, HZ1, C + "losa_madera[type=top]");
            if (x % 3 == 1) {
                p.set(x, 6, HZ0, C + "muneca[facing=south]");
                p.set(x, 6, HZ1, C + "muneca[facing=north]");
            }
        }
        // candelabros junto a la entrada
        for (int z : new int[] {CZ - 6, CZ + 6}) {
            p.set(HX0, 1, z, C + "candelabro[facing=east,half=lower]");
            p.set(HX0, 2, z, C + "candelabro[facing=east,half=upper]");
        }
        // la luz: tenue en el salón (se baja cuando sale el payaso)
        for (int x = HX0 + 3; x <= HX1 - 3; x += 7) {
            for (int z = HZ0 + 4; z <= HZ1 - 3; z += 7) {
                luz(p, x, ALTO - 2, z, 11);
            }
        }
        p.marca("sor.entrada", HX0 + 2, 1, CZ, 270);
    }

    // ------------------------------------------------------------------ la herradura (el piso del centro y las gradas)

    private static void herradura(Plano p) {
        for (int x = CX - 11; x <= CX + 11; x++) {
            for (int z = CZ - 11; z <= CZ + 11; z++) {
                double d = r(x, z), a = ang(x, z);
                if (d <= 4.5) {
                    // el piso redondo del centro: una alfombra de rombos
                    p.set(x, 0, z, C + ((x + z) % 2 == 0 ? "tapete_rojo" : "marmol_negro"));
                    continue;
                }
                if (d > 10.5 || Math.abs(a) < 50) {
                    continue;
                }
                boolean pasillo = cerca(a, 90) || cerca(a, 180) || cerca(a, -90);
                if (d <= 7.4) {
                    p.set(x, 1, z, pasillo ? C + "escalera_tablon[facing=" + hacia(a) + "]" : C + "parquet");
                } else if (d <= 10.0) {
                    p.set(x, 1, z, C + "madera_pulida");
                    p.set(x, 2, z, pasillo ? C + "escalera_tablon[facing=" + hacia(a) + "]" : C + "parquet");
                } else {
                    // atrás de la última grada: un barandal (menos en los pasillos)
                    p.set(x, 1, z, C + "madera_pulida");
                    p.set(x, 2, z, C + "madera_pulida");
                    if (!pasillo) {
                        p.set(x, 3, z, C + "barandal");
                    }
                }
            }
        }
        // las sillas: grada 1 (r 6.2) y grada 2 (r 8.7), de 60° a 300° (sin los pasillos), mirando al centro
        sillas(p, 6.2, 2);
        sillas(p, 8.7, 3);
        // la luz del centro (un foco que cuelga) y en las gradas
        luz(p, CX, 6, CZ, 12);
        for (int a = 70; a <= 290; a += 55) {
            double rad = Math.toRadians(a);
            luz(p, (int) Math.round(CX + Math.cos(rad) * 8), 6, (int) Math.round(CZ + Math.sin(rad) * 8), 10);
        }
        p.marca("sor.centro", CX, 1, CZ, 270);
    }

    private static boolean cerca(double a, double b) {
        double d = Math.abs(((a - b) % 360 + 540) % 360 - 180);
        return d < 7;
    }

    private static String hacia(double a) {
        if (cerca(a, 90)) {
            return "south";
        }
        if (cerca(a, -90)) {
            return "north";
        }
        return "west";
    }

    /** Sillas a lo largo de la grada (separadas unos 2.3 bloques), de 62° a 298°, sin tapar los pasillos; todas miran al centro. */
    private static void sillas(Plano p, double radio, int y) {
        double paso = Math.toDegrees(2.3 / radio);
        for (double a = 62; a <= 298; a += paso) {
            double aa = a > 180 ? a - 360 : a;
            if (lejos(aa, 90) < 11 || lejos(aa, 180) < 11 || lejos(aa, -90) < 11) {
                continue;
            }
            double rad = Math.toRadians(a);
            double x = CX + 0.5 + Math.cos(rad) * radio, z = CZ + 0.5 + Math.sin(rad) * radio;
            // mirando al centro (yaw de Minecraft: 0 es el sur, 90 el oeste)
            float yaw = (float) Math.toDegrees(Math.atan2(-(CX + 0.5 - x), CZ + 0.5 - z));
            p.marca("sor.silla." + sillas++, (int) Math.floor(x), y, (int) Math.floor(z), yaw);
        }
    }

    private static double lejos(double a, double b) {
        return Math.abs(((a - b) % 360 + 540) % 360 - 180);
    }

    // ------------------------------------------------------------------ el escenario

    private static void escenario(Plano p) {
        int x0 = 46, x1 = 58, z0 = 11, z1 = 31;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                p.set(x, 1, z, C + "madera_pulida");
                p.set(x, 2, z, x == x0 ? C + "marco_dorado" : (x + z) % 2 == 0 ? C + "marmol_negro" : C + "marmol_crema");
            }
        }
        // el frente: un listón dorado y candilejas (focos al ras)
        for (int z = z0; z <= z1; z++) {
            p.set(x0 - 1, 1, z, C + "panel_madera");
            if (z % 3 == 0 && (z < 18 || z > 24)) {
                p.set(x0, 3, z, C + "foco[encendido=true,falla=false]");
            }
        }
        // los escalones (dos) con barandal, al centro del frente
        for (int z = CZ - 3; z <= CZ + 3; z++) {
            p.set(x0 - 2, 1, z, C + "escalera_tablon[facing=east]");
            p.set(x0 - 1, 1, z, C + "madera_pulida");
            p.set(x0 - 1, 2, z, C + "escalera_tablon[facing=east]");
            p.set(x0, 3, z, "air");
        }
        for (int x = x0 - 2; x <= x0 - 1; x++) {
            p.set(x, x == x0 - 2 ? 2 : 3, CZ - 4, C + "barandal");
            p.set(x, x == x0 - 2 ? 2 : 3, CZ + 4, C + "barandal");
            p.set(x, 1, CZ - 4, C + "madera_pulida");
            p.set(x, 1, CZ + 4, C + "madera_pulida");
            if (x == x0 - 1) {
                p.set(x, 2, CZ - 4, C + "madera_pulida");
                p.set(x, 2, CZ + 4, C + "madera_pulida");
            }
        }
        // el telón del fondo y los de los lados (rojo, con flecos)
        for (int z = z0; z <= z1; z++) {
            for (int y = 3; y <= ALTO; y++) {
                p.set(x1 + 1, y, z, y == ALTO ? C + "telon_borde" : C + "telon");
            }
        }
        for (int x = x0 + 2; x <= x1; x++) {
            for (int y = 3; y <= ALTO - 1; y++) {
                p.set(x, y, z0 - 1, C + "telon");
                p.set(x, y, z1 + 1, C + "telon");
            }
        }
        // (2-dic, Axelis) el telón de enfrente: cerrado mientras exploran y mientras se sientan (así Resortes no sale "de la nada"); se
        // sube cuando el Coleccionista lo presenta. Cuelga de una barra dorada; arriba de la barra, la pantalla (antes estaba hasta el
        // fondo y casi no se veía)
        for (int z = z0 - 1; z <= z1 + 1; z++) {
            for (int y = 3; y <= TELON_ARRIBA; y++) {
                p.set(TELON_X, y, z, y == 3 ? C + "telon_borde" : C + "telon");
            }
            p.set(TELON_X, TELON_ARRIBA + 1, z, C + "marco_dorado");
        }
        // una pared invisible alrededor de la caja: nadie se acerca tanto como para ver a Resortes adentro (se deja libre la manivela)
        for (int x = BX - 3; x <= BX + 3; x++) {
            for (int z = BZ - 3; z <= BZ + 3; z++) {
                if (x == BX - 3 || x == BX + 3 || z == BZ - 3 || z == BZ + 3) {
                    for (int y = 3; y <= 4; y++) {
                        p.set(x, y, z, "minecraft:barrier");
                    }
                }
            }
        }
        // la caja sorpresa (la pone la prueba) y donde se para quien le da cuerda (al frente de la manivela)
        p.marca("sor.caja", BX, PISO_ESCENARIO, BZ, 90);
        p.marca("sor.manivela", BX - 4, PISO_ESCENARIO, BZ, 270);
        p.marca("sor.subida", x0 - 3, 1, CZ, 270);
        // los zapatos: los avienta al piso redondo del centro, en medio de todos (primero al centro y luego alrededor)
        p.marca("sor.zapatos." + zapatos++, CX, 1, CZ, 270);
        for (int k = 0; k < 8; k++) {
            double a = Math.toRadians(k * 45 + 22.5);
            p.marca("sor.zapatos." + zapatos++, (int) Math.round(CX + Math.cos(a) * 2.4), 1, (int) Math.round(CZ + Math.sin(a) * 2.4), k * 45);
        }
        for (int k = 0; k < 8; k++) {
            double a = Math.toRadians(k * 45);
            p.marca("sor.zapatos." + zapatos++, (int) Math.round(CX + Math.cos(a) * 3.6), 1, (int) Math.round(CZ + Math.sin(a) * 3.6), k * 45 + 90);
        }
        // candelabros en las esquinas del escenario y la luz de arriba (fuerte sobre la caja)
        for (int z : new int[] {z0 + 1, z1 - 1}) {
            p.set(x1 - 1, 3, z, C + "candelabro[facing=west,half=lower]");
            p.set(x1 - 1, 4, z, C + "candelabro[facing=west,half=upper]");
        }
        luz(p, BX, 9, BZ, 13);
        // reflectores al frente del escenario (13: no se bajan con el apagón; así desde las gradas siempre se ve lo que pasa en la caja)
        luz(p, x0, 6, BZ - 5, 13);
        luz(p, x0, 6, BZ + 5, 13);
        luz(p, x0 + 2, 7, BZ, 13);
        luz(p, BX - 4, 8, BZ - 6, 10);
        luz(p, BX - 4, 8, BZ + 6, 10);
        // la pantalla grande arriba del telón de enfrente (7 x 4), con un tablero detrás que cuelga del techo
        for (int z = BZ - 4; z <= BZ + 4; z++) {
            for (int y = TELON_ARRIBA + 2; y <= ALTO; y++) {
                p.set(TELON_X + 1, y, z, C + "panel_madera");
            }
        }
        p.set(TELON_X, 11, BZ, C + "pantalla[facing=west,grande=true]");
        p.nbt(TELON_X, 11, BZ, "{tam:1,dx:0.0f}");
        p.marca("sor.pantalla", TELON_X, 11, BZ, 90);
        p.texto(x0 - 1, 2, CZ - 6, "placa", "west", 0xD9A93A, "DON", "RESORTE");
        p.texto(x0 - 1, 2, CZ + 6, "placa", "west", 0xD9A93A, "DON", "RESORTE");
    }
}
