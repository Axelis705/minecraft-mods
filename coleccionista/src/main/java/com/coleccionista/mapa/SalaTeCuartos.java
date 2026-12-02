package com.coleccionista.mapa;

/**
 * Los cuartitos del té (2-dic-2026, Axelis: "que cada pareja tenga su cuartito donde se enfrenten, y que no se vean entre salas"). Las
 * parejas se eligen en los sillones del salón de té y, en un apagón, cada pareja aparece en su cuarto, sentada frente a frente en su mesa,
 * con sus dos manos de porcelana y sus cálices. Todos los duelos van al mismo tiempo. Cada cuarto está cerrado (no hay puertas: se entra y
 * se sale en los apagones), con papel tapiz, una lámpara encima de la mesa y una tele chica en el muro del norte (ahí explica el
 * Coleccionista).
 * <pre>
 *   15 cuartos (3 columnas x 5 filas), cada uno de 13 x 7 por dentro y 5 de alto; muros de 1
 *   el cuarto K: columna K % 3, fila K / 3; su esquina de adentro en x = 1 + col * 14, z = 1 + fila * 8
 *   la mesa de x 2 a 10 (local del cuarto) en z 3; las sillas en x 1 (mira al este) y x 11 (mira al oeste)
 * </pre>
 * Marcas (K = 0..14): {@code tec.K.silla.0/1}, {@code tec.K.mesa} (el centro de la mesa, sobre el mantel), {@code tec.K.centro},
 * {@code tec.K.pantalla} y {@code tec.luz.N}.
 */
public final class SalaTeCuartos {
    private static final String C = "coleccionista:";
    public static final int CUARTOS = 15, COLS = 3, ANCHO = 13, FONDO = 7, ALTO = 5;
    /** El centro de la mesa, local del cuarto (como en el salón: las manos a 2.2 a cada lado y las sillas a 5). */
    public static final double CX = 6.5, CZ = 3.5;
    public static int luces;

    private SalaTeCuartos() {
    }

    /** La esquina de adentro (x, z) del cuarto k. */
    public static int[] esquina(int k) {
        return new int[] {1 + (k % COLS) * (ANCHO + 1), 1 + (k / COLS) * (FONDO + 1)};
    }

    public static Plano crear(long semilla) {
        Plano p = new Plano(semilla);
        luces = 0;
        int filas = (CUARTOS + COLS - 1) / COLS;
        int x1 = COLS * (ANCHO + 1), z1 = filas * (FONDO + 1);
        // el bloque entero (muros entre cuartos incluidos), con su piso y su techo
        for (int x = 0; x <= x1; x++) {
            for (int z = 0; z <= z1; z++) {
                p.set(x, 0, z, C + "madera_pulida");
                p.set(x, ALTO + 1, z, C + "panel_madera");
                for (int y = 1; y <= ALTO; y++) {
                    p.set(x, y, z, C + "papel_tapiz");
                }
            }
        }
        for (int k = 0; k < CUARTOS; k++) {
            cuarto(p, k);
        }
        return p;
    }

    private static void cuarto(Plano p, int k) {
        int[] e = esquina(k);
        int ox = e[0], oz = e[1];
        for (int x = 0; x < ANCHO; x++) {
            for (int z = 0; z < FONDO; z++) {
                p.set(ox + x, 0, oz + z, C + "parquet");
                for (int y = 1; y <= ALTO; y++) {
                    p.set(ox + x, y, oz + z, "air");
                }
            }
        }
        // los muros por dentro: lambrín abajo, papel tapiz arriba, moldura dorada
        for (int y = 1; y <= ALTO; y++) {
            String b = y <= 2 ? C + "panel_madera" : y == 3 ? C + "marco_dorado" : C + "papel_tapiz";
            for (int x = -1; x <= ANCHO; x++) {
                p.set(ox + x, y, oz - 1, b);
                p.set(ox + x, y, oz + FONDO, b);
            }
            for (int z = 0; z < FONDO; z++) {
                p.set(ox - 1, y, oz + z, b);
                p.set(ox + ANCHO, y, oz + z, b);
            }
        }
        // la mesa larga con su mantel y unas velas en las orillas
        int mz = oz + (int) Math.floor(CZ);
        for (int x = 2; x <= 10; x++) {
            p.set(ox + x, 1, mz, C + "mesa_tapete[facing=east]");
        }
        p.set(ox + 3, 2, mz, C + "vela");
        p.set(ox + 9, 2, mz, C + "vela");
        p.marca("tec." + k + ".silla.0", ox + 1, 1, mz, 270);
        p.marca("tec." + k + ".silla.1", ox + 11, 1, mz, 90);
        p.marca("tec." + k + ".mesa", ox + (int) Math.floor(CX), 2, mz, 0);
        p.marca("tec." + k + ".centro", ox + (int) Math.floor(CX), 1, oz + 1, 0);
        // la lámpara encima de la mesa y luz pareja (que la mesa y los que beben siempre se vean)
        p.set(ox + 6, ALTO, mz, C + "plafon");
        luz(p, ox + 6, 3, mz, 14);
        luz(p, ox + 1, 3, mz - 2, 12);
        luz(p, ox + 11, 3, mz + 2, 12);
        // la tele chica del norte (ahí explica el Coleccionista)
        p.set(ox + 6, 3, oz, C + "pantalla[facing=south]");
        p.marca("tec." + k + ".pantalla", ox + 6, 3, oz, 0);
        // un cuadro de muñeca y un reloj, para que no se vea vacío
        p.set(ox + 2, 3, oz + FONDO - 1, C + "reloj_pie[facing=north,half=lower]");
        p.set(ox + 2, 4, oz + FONDO - 1, C + "reloj_pie[facing=north,half=upper]");
    }

    private static void luz(Plano p, int x, int y, int z, int nivel) {
        p.set(x, y, z, "light[level=" + nivel + "]");
        p.marca("tec.luz." + luces++, x, y, z, nivel);
    }
}
