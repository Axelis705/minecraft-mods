package com.coleccionista.mapa;

import java.util.ArrayList;
import java.util.List;

/**
 * El circuito de un equipo en la prueba de los sentidos (uno por equipo, todos iguales y lejos entre sí para que no se vean ni se oigan).
 * "El taller del Coleccionista": cuartos unidos por pasillos oscuros que dan vueltas (nunca se ve lo que sigue):
 * <ol>
 *     <li>El ascensor falso (idéntico al de la sala grande) donde llegan.</li>
 *     <li>El taller: la mesa con la venda, la cinta y las esposas; cada uno toma un objeto (en parejas solo hay venda y esposas).</li>
 *     <li>El pasillo de las muñecas (cuatro vueltas) y el cuarto de los postes, donde la cadena se enreda.</li>
 *     <li>Otro pasillo con vueltas y la pasarela: una zanja de lodo (no muy honda: nadie se lastima) con una tabla angosta en zigzag; a la
 *     última tabla se llega de un salto. Si alguien cae, todo el equipo regresa al principio de la pasarela.</li>
 *     <li>Las baldosas: un campo largo; el camino seguro se ve unos segundos y nunca va en diagonal (de una baldosa a la de enfrente o a
 *     la de al lado). Si alguien pisa una mala, todo el equipo regresa a la orilla (lejos de todo peligro).</li>
 *     <li>El cuarto de las muñecas (9-dic): oscuro de punta a punta; solo el de las esposas lleva linterna (ve, guía con la voz y no
 *     toca nada). El recibidor (uno pisa la placa y otro jala la palanca para abrir la reja), el cuarto de juegos (islas de muebles y
 *     muñecas grandes por todos lados; si alguien choca con una, susto y todo el equipo regresa a la entrada de ese cuarto) y las tres
 *     muñecas (tres palancas que se jalan en el orden escrito en la pared).</li>
 *     <li>La salida ({@link Salidas}): tres sillas frente a una puerta de SALIDA.</li>
 * </ol>
 * Sin vacíos: en ningún lado se puede caer más de dos bloques. Marcas con {@code circ.K.} (K = número del circuito); el ascensor es
 * {@code cab.circ_K} y el cuarto de la salida {@code sal_circ_K}.
 */
public final class Circuito {
    public static final int CIRCUITOS = 10;
    private static final String C = "coleccionista:";
    private static final String MURO = C + "ladrillo_oscuro", PISO = C + "tablon", TECHO_B = C + "viga_madera";
    /** Hasta dónde llega (z local) cada parte: al pasar todos de ahí, empieza la siguiente. */
    public static final double Z_PASARELA = 58.5, Z_PASARELA_FIN = 71.2, Z_BALD_FIN = 104.2;
    /**
     * (9-dic) Dónde se "llega" a cada parte (z local): el aviso, la tarjeta del HUD, el camino de las baldosas y la linterna salen cuando
     * el primero del equipo entra ahí (antes salían al terminar la parte anterior, aunque faltara todo un pasillo).
     */
    public static final double Z_LLEGA_PASARELA = 58.2, Z_LLEGA_BALDOSAS = 84.3, Z_LLEGA_MUNECAS = 109.3;
    /** La zanja de la pasarela (x, z locales) y su piso. */
    public static final int ZANJA_X0 = 32, ZANJA_X1 = 49, ZANJA_Z0 = 61, ZANJA_Z1 = 70;
    /** Las baldosas: 6 de ancho (x 24..29) por 16 filas (z 88..103). */
    public static final int BALD_X0 = 24, BALD_Z0 = 88, BALD_ANCHO = 6, BALD_FILAS = 16;
    /**
     * El cuarto de las muñecas (antes "el cuarto a oscuras"), en tres partes:
     * <ol>
     *     <li><b>El recibidor</b> (x {@link #A_X0}..{@link #A_X1}, z {@link #A_Z0}..{@link #A_Z1}): la reja de enfrente solo se abre si
     *     alguien está parado en la placa y otro jala la palanca a la vez (quedan a 3 bloques: se alcanzan con la cadena).</li>
     *     <li><b>El cuarto de juegos</b> (x {@link #B_X0}..{@link #B_X1}, z {@link #B_Z0}..{@link #B_Z1}): islas de muebles con varios
     *     caminos y muñecas grandes por todos lados (cambian con cada equipo y, de vez en cuando, una se cambia de lugar donde no le da la
     *     luz). La reja de salida queda en la otra esquina.</li>
     *     <li><b>Las tres muñecas</b> (x {@link #C_X0}..{@link #C_X1}, z {@link #C_Z0}..{@link #C_Z1}): tres palancas (I, II, III) y el
     *     orden escrito en la pared con crayón; si se jalan en orden se abre la última puerta.</li>
     * </ol>
     */
    public static final int A_X0 = 30, A_X1 = 45, A_Z0 = 114, A_Z1 = 118;
    public static final int B_X0 = 16, B_X1 = 49, B_Z0 = 120, B_Z1 = 137;
    public static final int C_X0 = 16, C_X1 = 30, C_Z0 = 139, C_Z1 = 145;
    /** La reja del recibidor (x, x+1 en el muro z 119), la placa (x, z) y la palanca (x, y, z, pegada a ese muro). */
    public static final int REJA_A_X = 36, REJA_A_Z = 119, PLACA_X = 42, PLACA_Z = 117, PALANCA_A_X = 39, PALANCA_A_Z = 118;
    /** La reja del cuarto de juegos a las tres muñecas (x, x+1 en el muro z 138). */
    public static final int REJA_B_X = 18, REJA_B_Z = 138;
    /** Las tres palancas del final (x; en y 2, z 145, pegadas al muro z 146) y la última puerta (x, x+1 en ese muro). */
    public static final int[] PALANCAS_C = {19, 22, 25};
    public static final int PALANCAS_C_Z = 145, PUERTA4_X = 28, PUERTA4_Z = 146;
    /** Las muñecas grandes del cuarto de juegos (cuántas pone cada equipo). */
    public static final int MUNECAS = 11;
    /** El cuarto de la salida: su marco (la esquina de su interior). */
    public static final int SAL_CX = 25, SAL_CZ = 152;
    /** Al entrar aquí (z local) se llega a la salida. */
    public static final double Z_LLEGA_SALIDA = SAL_CZ + 0.3;

    private Circuito() {
    }

    /** Los postes donde se enreda la cadena (centros x, z locales): en el cuarto de los postes, en hileras chuecas. */
    public static List<double[]> postes() {
        List<double[]> l = new ArrayList<>();
        int fila = 0;
        for (int z = 39; z <= 49; z += 3) {
            for (int x = (fila % 2 == 0 ? 5 : 7); x <= 24; x += 4) {
                // la entrada (x 12..15 en z 36..38) y la salida (x 23..26 en z 45..50) quedan libres
                if (x >= 22 && z >= 44) {
                    continue;
                }
                int j = (x * 7 + z * 13) % 3 - 1;
                l.add(new double[] {x + 0.5 + j * 0.0, z + 0.5});
            }
            fila++;
        }
        return l;
    }

    /** (9-dic) La tabla que falta antes de la última de la pasarela (x, z): ahí se salta. */
    public static final int[] SALTO_PASARELA = {40, ZANJA_Z1 - 1};

    /** El camino de la pasarela (bloques x, z locales), de la orilla norte a la sur. */
    public static List<int[]> pasarela() {
        List<int[]> l = new ArrayList<>();
        int x = 41, z = ZANJA_Z0;
        int[][] tramos = {{41, 62}, {46, 62}, {46, 65}, {35, 65}, {35, 68}, {40, 68}, {40, ZANJA_Z1}};
        for (int[] t : tramos) {
            while (x != t[0] || z != t[1]) {
                l.add(new int[] {x, z});
                if (x != t[0]) {
                    x += Integer.signum(t[0] - x);
                } else {
                    z += Integer.signum(t[1] - z);
                }
            }
        }
        l.add(new int[] {x, z});
        return l;
    }

    /** Los puntos por donde va el indicador de "ir acá" (x, y, z locales), en orden, de la mesa a la salida. */
    public static List<double[]> camino() {
        List<double[]> l = new ArrayList<>();
        double y = 1.6;
        double[][] p = {{10, 15.5}, {10, 19.5}, {24, 20}, {24, 30}, {14, 30}, {14, 37}, {25, 47.5}, {32, 47.5}, {32, 38}, {42, 38},
                {42, 59}, {41.5, 61}, {41.5, 72}, {42, 77.5}, {28, 77.5}, {28, 86}, {27, 104.5}, {27, 107.5}, {27, 110.5}, {40, 110.5},
                {40, 114}, {PLACA_X + 0.5, PLACA_Z + 0.5}, {REJA_A_X + 1, REJA_A_Z + 0.5}, {REJA_A_X + 1, 122}, {HUECO_LIBRERO + 1, 126},
                {HUECO_LIBRERO + 1, 130}, {23, 133}, {REJA_B_X + 1, B_Z1}, {REJA_B_X + 1, C_Z0 + 0.5}, {PALANCAS_C[1] + 0.5, C_Z1 - 1},
                {PUERTA4_X + 1, C_Z1}, {PUERTA4_X + 1, PUERTA4_Z + 2.5}, {PUERTA4_X + 1, SAL_CZ + 1}};
        for (double[] q : p) {
            l.add(new double[] {q[0], y, q[1]});
        }
        return l;
    }

    public static Plano crear(long semilla, int k) {
        Plano p = new Plano(semilla + k);
        String pre = "circ." + k + ".";
        // casco: todo macizo y luego cada cuarto y pasillo se vacía
        p.caja(0, -3, -1, 51, 8, SAL_CZ + Salidas.FONDO + 2, MURO);
        // el ascensor falso: mismo marco que uno del sur de la sala grande, girado para que su puerta dé al taller
        Cabinas.ascensor(p, "circ_" + k, new Marco(12, 4, 180));
        // el taller
        cuarto(p, 3, 5, 16, 14, 15);
        mesa(p, pre);
        puerta(p, pre + "puerta1", 9, 15);
        // el pasillo de las muñecas: cuatro vueltas
        pasillo(p, 8, 16, 11, 21);
        pasillo(p, 8, 18, 25, 21);
        pasillo(p, 22, 18, 25, 31);
        pasillo(p, 12, 28, 25, 31);
        pasillo(p, 12, 28, 15, 35);
        munecas(p, 8, 16, 11, 21);
        munecas(p, 22, 18, 25, 31);
        munecas(p, 12, 28, 25, 31);
        // los postes
        cuarto(p, 3, 36, 26, 51, 13);
        postes(p, pre);
        // otro pasillo con vueltas, hasta la pasarela
        pasillo(p, 27, 46, 33, 49);
        pasillo(p, 30, 36, 33, 49);
        pasillo(p, 30, 36, 43, 39);
        pasillo(p, 40, 36, 43, 57);
        munecas(p, 30, 36, 33, 49);
        munecas(p, 40, 36, 43, 57);
        // la pasarela
        cuarto(p, ZANJA_X0, 58, ZANJA_X1, 73, 12);
        pasarela(p, pre);
        // pasillo a las baldosas
        pasillo(p, 40, 74, 43, 79);
        pasillo(p, 26, 76, 43, 79);
        pasillo(p, 26, 76, 29, 83);
        munecas(p, 26, 76, 43, 79);
        // las baldosas (16 filas)
        baldosas(p, pre);
        puerta(p, pre + "puerta3", 26, 108);
        // pasillo al cuarto de las muñecas (cada vez con menos luz: al final ya no hay)
        pasillo(p, 25, 109, 28, 112);
        pasillo(p, 25, 109, 41, 112);
        pasillo(p, 38, 109, 41, 113);
        for (int x = 30; x <= 41; x++) {
            for (int z = 109; z <= 113; z++) {
                if (p.get(x, 4, z) != null && p.get(x, 4, z).startsWith("light")) {
                    p.set(x, 4, z, "air");
                }
            }
        }
        // el cuarto de las muñecas: el recibidor, el cuarto de juegos y las tres muñecas
        munecasCuarto(p, pre);
        // pasillo a la salida
        pasillo(p, 27, PUERTA4_Z + 1, 30, SAL_CZ - 2);
        // la salida (el cuarto idéntico al del teatro)
        Salidas.sala(p, "sal_circ_" + k, new Marco(SAL_CX, SAL_CZ, 0), 0);
        p.marca(pre + "salida", SAL_CX + 4, 1, SAL_CZ + 2, 0);
        return p;
    }

    /** Un cuarto vacío con piso de tablón, muros de ladrillo oscuro y vigas en el techo (alto 5), con su luz. */
    private static void cuarto(Plano p, int x0, int z0, int x1, int z1, int luz) {
        p.caja(x0, 1, z0, x1, 5, z1, "air");
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                p.set(x, 0, z, PISO);
                if (z % 4 == 0) {
                    p.set(x, 6, z, TECHO_B + "[axis=x]");
                }
            }
        }
        // velas en el piso junto a las paredes y una luz pareja (invisible) para que no quede negro
        for (int z = z0 + 1; z <= z1; z += 4) {
            p.set(x0, 1, z, C + "vela");
            p.set(x1, 1, z, C + "vela");
            for (int x = x0 + 1; x <= x1 - 1; x += 4) {
                p.set(x, 4, z, "light[level=" + luz + "]");
            }
        }
    }

    /** Un tramo de pasillo (de 4 de ancho): más bajo y más oscuro que los cuartos, con velas cada tanto. */
    private static void pasillo(Plano p, int x0, int z0, int x1, int z1) {
        p.caja(x0, 1, z0, x1, 4, z1, "air");
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                p.set(x, 0, z, C + "parquet");
                if ((x + z) % 5 == 0) {
                    p.set(x, 4, z, "light[level=9]");
                }
            }
        }
    }

    /**
     * Repisas con muñecas de porcelana a los dos lados de un tramo de pasillo (las que ya no le gustaron al Coleccionista), relojes y algún
     * espejo. Solo donde hay pared (no tapan las vueltas).
     */
    private static void munecas(Plano p, int x0, int z0, int x1, int z1) {
        boolean largoX = x1 - x0 > z1 - z0;
        if (largoX) {
            for (int x = x0 + 1; x < x1; x += 3) {
                repisa(p, x, z0 - 1, x, z0, "south");
                repisa(p, x + 1, z1 + 1, x + 1, z1, "north");
            }
        } else {
            for (int z = z0 + 1; z < z1; z += 3) {
                repisa(p, x0 - 1, z, x0, z, "east");
                repisa(p, x1 + 1, z + 1, x1, z + 1, "west");
            }
        }
    }

    /** Una repisa en el muro (mx, mz) con una muñeca encima mirando al pasillo (en el bloque ax, az de junto). */
    private static void repisa(Plano p, int mx, int mz, int ax, int az, String mira) {
        // arriba de la cabeza (la repisa en y 3, la muñeca en y 4): nadie se pega con ella
        String muro = p.get(mx, 3, mz);
        if (muro == null || !muro.equals(MURO) || !p.vacio(ax, 3, az) || !p.vacio(ax, 4, az)) {
            return;
        }
        p.set(ax, 3, az, C + "losa_madera[type=top]");
        if (p.azar(0.75)) {
            p.set(ax, 4, az, C + "muneca[facing=" + mira + "]");
        } else if (p.azar(0.5)) {
            p.set(ax, 4, az, C + "vela");
        }
    }

    /** Una puerta de reja de dos hojas (x, x+1) en el muro z, que abre el evento. */
    private static void puerta(Plano p, String marca, int x, int z) {
        for (int xx = x - 3; xx <= x + 4; xx++) {
            for (int y = 1; y <= 5; y++) {
                if (p.vacio(xx, y, z)) {
                    p.set(xx, y, z, MURO);
                }
            }
        }
        p.set(x, 0, z, PISO);
        p.set(x + 1, 0, z, PISO);
        p.set(x, 1, z, C + "puerta_celda[facing=south,half=lower,hinge=left,open=false]");
        p.set(x, 2, z, C + "puerta_celda[facing=south,half=upper,hinge=left,open=false]");
        p.set(x + 1, 1, z, C + "puerta_celda[facing=south,half=lower,hinge=right,open=false]");
        p.set(x + 1, 2, z, C + "puerta_celda[facing=south,half=upper,hinge=right,open=false]");
        p.set(x, 3, z, C + "viga[axis=x]");
        p.set(x + 1, 3, z, C + "viga[axis=x]");
        p.marca(marca + ".a", x, 1, z, 0);
        p.marca(marca + ".b", x + 1, 1, z, 0);
    }

    private static void mesa(Plano p, String pre) {
        // tres mesitas con su objeto encima (venda, cinta, esposas)
        String[] obj = {"venda", "cinta", "esposas"};
        for (int i = 0; i < 3; i++) {
            int x = 6 + 3 * i, z = 10;
            p.set(x, 1, z, C + "mesa[facing=north]");
            p.set(x, 2, z, C + "objeto_" + obj[i] + "[facing=north]");
            p.marca(pre + "objeto." + i, x, 2, z, 0);
            p.texto(x, 1, z - 1, "placa", "north", 0xE8E2D0, obj[i].toUpperCase());
        }
        // donde aparecen si hay que acomodarlos (frente a la mesa)
        for (int i = 0; i < 3; i++) {
            p.marca(pre + "lugar." + i, 8 + i, 1, 7, 0);
        }
        // la pantalla chica del Coleccionista, el letrero y unas repisas con muñecas
        p.set(3, 3, 10, C + "pantalla[facing=east]");
        p.marca(pre + "pantalla", 3, 3, 10, 270);
        p.letrero(16, 3, 9, "", "west", "red", "TOMEN UN", "OBJETO", "CADA UNO");
        p.letrero(16, 3, 11, "", "west", "white", "VENDA: no ves", "CINTA: no hablas", "ESPOSAS: no tocas");
        p.set(16, 4, 6, C + "camara[facing=west]");
        for (int z : new int[] {6, 13}) {
            p.set(3, 3, z, C + "losa_madera[type=top]");
            p.set(3, 4, z, C + "muneca[facing=east]");
            p.set(16, 3, z, C + "losa_madera[type=top]");
            p.set(16, 4, z, C + "muneca[facing=west]");
        }
        // las cosas del taller: la máquina de coser, un maniquí a medio vestir, baúles y maletas
        p.set(4, 1, 13, C + "maquina_coser[facing=east]");
        p.set(15, 1, 13, C + "maniqui[facing=west,half=lower]");
        p.set(15, 2, 13, C + "maniqui[facing=west,half=upper]");
        p.set(4, 1, 6, C + "cajon[facing=east]");
        p.set(15, 1, 6, C + "maleta[facing=west]");
        p.set(14, 1, 14, C + "papeles");
        // el taller: dentro del cuarto (todos fuera del ascensor) es donde explica el Coleccionista
        p.marca(pre + "taller.a", 3, 1, 5, 0);
        p.marca(pre + "taller.b", 16, 1, 14, 0);
    }

    private static void postes(Plano p, String pre) {
        int n = 0;
        for (double[] q : postes()) {
            int x = (int) Math.floor(q[0]), z = (int) Math.floor(q[1]);
            for (int y = 1; y <= 5; y++) {
                p.set(x, y, z, C + "poste[axis=y]");
            }
            p.marca(pre + "poste." + n++, x, 1, z, 0);
        }
        p.marca(pre + "ck.postes", 13, 1, 37, 0);
        p.letrero(3, 3, 37, "", "east", "white", "No se", "suelten.");
        // salida del cuarto: un hueco en el muro del este
        p.caja(27, 1, 46, 27, 4, 49, "air");
        for (int z = 46; z <= 49; z++) {
            p.set(27, 0, z, C + "parquet");
        }
    }

    private static void pasarela(Plano p, String pre) {
        // la zanja: dos bloques de hondo, con lodo al fondo (nadie se lastima, pero al caer regresan todos)
        for (int x = ZANJA_X0; x <= ZANJA_X1; x++) {
            for (int z = ZANJA_Z0; z <= ZANJA_Z1; z++) {
                if (!p.vacio(x, 1, z)) {
                    p.set(x, 1, z, "air");
                }
                p.set(x, 0, z, "air");
                p.set(x, -1, z, "air");
                p.set(x, -2, z, C + "lodo");
            }
        }
        for (int[] b : pasarela()) {
            p.set(b[0], 0, b[1], C + "losa_tablon[type=top]");
        }
        // (9-dic, Axelis) la última tabla está suelta: hay que saltar para llegar (falta la de antes)
        int[] hueco = SALTO_PASARELA;
        p.set(hueco[0], 0, hueco[1], "air");
        // cadenas colgando y poca luz encima de la zanja
        for (int z = ZANJA_Z0 + 1; z <= ZANJA_Z1; z += 4) {
            p.set(34, 5, z, C + "cadena");
            p.set(47, 5, z, C + "cadena");
        }
        p.marca(pre + "ck.pasarela", 41, 1, 59, 0);
        p.marca(pre + "zanja", ZANJA_X0, -1, ZANJA_Z0, 0);
        p.letrero(ZANJA_X0, 3, 59, "", "east", "red", "Si uno cae,", "regresan todos.");
        // la salida del cuarto: un hueco al sur
        p.caja(40, 1, 74, 43, 4, 74, "air");
    }

    private static void baldosas(Plano p, String pre) {
        // la orilla de arriba (de donde se mira), el campo entre muros y la orilla de abajo
        cuarto(p, 22, 84, 33, 87, 13);
        cuarto(p, 22, BALD_Z0 + BALD_FILAS, 33, BALD_Z0 + BALD_FILAS + 3, 13);
        int x0 = BALD_X0, x1 = BALD_X0 + BALD_ANCHO - 1;
        p.caja(x0, 1, BALD_Z0, x1, 5, BALD_Z0 + BALD_FILAS - 1, "air");
        for (int z = BALD_Z0; z < BALD_Z0 + BALD_FILAS; z++) {
            for (int x = x0; x <= x1; x++) {
                p.set(x, 0, z, C + "marco_luz_apagado");
            }
            if ((z - BALD_Z0) % 3 == 1) {
                p.set(x0 + 2, 4, z, "light[level=12]");
            }
        }
        p.marca(pre + "baldosa.0.0", x0, 0, BALD_Z0, 0);
        p.marca(pre + "ck.baldosas", 27, 1, 85, 0);
        // (9-dic) los letreros a los lados de la orilla, viendo hacia donde llegan (antes quedaban a la espalda)
        p.letrero(22, 3, 86, "", "east", "white", "Mírenlo bien.", "Se ve un rato", "y vuelve a salir.");
        p.letrero(33, 3, 86, "", "west", "red", "Ni en diagonal", "ni a ciegas.");
        // la palanca para ver el camino otra vez (la jala quien tenga manos)
        p.set(31, 2, 84, C + "palanca[face=wall,facing=south,powered=false]");
        p.marca(pre + "ver", 31, 2, 84, 0);
        // la entrada desde el pasillo
        p.caja(26, 1, 83, 29, 4, 83, "air");
    }

    /**
     * Los muebles del cuarto de juegos que estorban el paso: {x, z, alto} y el bloque (con sus propiedades, sin la mitad). Hacen islas
     * con varios caminos entre la reja del recibidor (x 36..37, arriba) y la de las tres muñecas (x 18..19, abajo a la izquierda); el
     * librero largo de en medio (z 128) solo se pasa por sus puntas o por su hueco.
     */
    static final Object[][] MUEBLES_B = {
            // la merienda (al este)
            {41, 124, 1, "mesa[facing=north]"}, {42, 124, 1, "mesa[facing=north]"}, {40, 124, 1, "silla[facing=east]"},
            {43, 124, 1, "silla[facing=west]"}, {41, 123, 1, "silla[facing=south]"}, {42, 125, 1, "silla[facing=north]"},
            // los roperos (arriba, en medio)
            {29, 122, 2, "ropero[facing=south]"}, {30, 122, 1, "caja_madera[facing=south]"}, {31, 122, 1, "caja_madera[facing=south]"},
            {32, 122, 2, "ropero[facing=south]"},
            // el rincón de los juguetes (arriba a la izquierda)
            {21, 123, 1, "caballito[facing=east]"}, {22, 123, 1, "caja_juguete[facing=south]"}, {23, 124, 1, "cubos_letras[facing=south]"},
            {20, 124, 1, "tambor[facing=south]"}, {24, 122, 1, "caja_juguete[facing=west]"},
            // las cunas (a la derecha, en medio)
            {44, 129, 1, "cuna[facing=west]"}, {46, 129, 1, "cuna[facing=west]"}, {45, 130, 1, "caballito[facing=west]"},
            // los maniquíes (a la izquierda, en medio)
            {18, 131, 2, "maniqui[facing=east]"}, {19, 131, 2, "ropero[facing=east]"}, {20, 132, 1, "caja_madera[facing=east]"},
            // el comedorcito (abajo, en medio)
            {35, 133, 1, "mesa[facing=north]"}, {36, 133, 1, "mesa[facing=north]"}, {34, 133, 1, "silla[facing=east]"},
            {37, 133, 1, "silla[facing=west]"},
            // el reloj y las cajas (abajo a la derecha)
            {43, 135, 2, "reloj_pie[facing=north]"}, {42, 134, 1, "caja_madera[facing=north]"}, {44, 136, 1, "caja_juguete[facing=north]"},
            // abajo, a la izquierda de en medio
            {26, 134, 1, "caja_juguete[facing=north]"}, {27, 134, 1, "tambor[facing=north]"}, {26, 135, 2, "soldadito[facing=east]"}};
    /** El librero largo de en medio del cuarto de juegos (z), de x0 a x1, con un hueco de dos en x {@link #HUECO_LIBRERO}. */
    static final int LIBRERO_Z = 128, LIBRERO_X0 = 24, LIBRERO_X1 = 38, HUECO_LIBRERO = 30;

    /** ¿Esa casilla del cuarto de juegos (x, z locales) la ocupa un mueble? */
    public static boolean ocupadoB(int x, int z) {
        if (x < B_X0 || x > B_X1 || z < B_Z0 || z > B_Z1) {
            return true;
        }
        if (z == LIBRERO_Z && x >= LIBRERO_X0 && x <= LIBRERO_X1 && x != HUECO_LIBRERO && x != HUECO_LIBRERO + 1) {
            return true;
        }
        for (Object[] m : MUEBLES_B) {
            if ((int) m[0] == x && (int) m[1] == z) {
                return true;
            }
        }
        return false;
    }

    /** ¿Ahí no puede ir una muñeca? (las casillas junto a las dos rejas quedan libres siempre) */
    static boolean apartadaB(int x, int z) {
        return x >= REJA_A_X - 2 && x <= REJA_A_X + 3 && z <= B_Z0 + 2 || x >= REJA_B_X - 2 && x <= REJA_B_X + 3 && z >= B_Z1 - 2;
    }

    /** ¿Se puede ir de la reja del recibidor a la de las tres muñecas sin pasar por una muñeca ni por un mueble? */
    public static boolean caminoLibre(List<int[]> munecas) {
        int w = B_X1 - B_X0 + 1, h = B_Z1 - B_Z0 + 1;
        boolean[][] no = new boolean[w][h];
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < h; z++) {
                no[x][z] = ocupadoB(B_X0 + x, B_Z0 + z);
            }
        }
        for (int[] m : munecas) {
            if (m[0] >= B_X0 && m[0] <= B_X1 && m[1] >= B_Z0 && m[1] <= B_Z1) {
                no[m[0] - B_X0][m[1] - B_Z0] = true;
            }
        }
        java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
        boolean[][] visto = new boolean[w][h];
        int sx = REJA_A_X - B_X0, sz = 0;
        if (no[sx][sz]) {
            return false;
        }
        q.add(new int[] {sx, sz});
        visto[sx][sz] = true;
        while (!q.isEmpty()) {
            int[] c = q.poll();
            if (c[0] + B_X0 >= REJA_B_X && c[0] + B_X0 <= REJA_B_X + 1 && c[1] == h - 1) {
                return true;
            }
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int nx = c[0] + d[0], nz = c[1] + d[1];
                if (nx >= 0 && nz >= 0 && nx < w && nz < h && !visto[nx][nz] && !no[nx][nz]) {
                    visto[nx][nz] = true;
                    q.add(new int[] {nx, nz});
                }
            }
        }
        return false;
    }

    /**
     * Dónde van las {@link #MUNECAS} muñecas grandes del cuarto de juegos (x, z locales): por todo el cuarto (en medio, junto a los
     * muebles, en las orillas), a 2 o más casillas una de otra, nunca junto a las rejas y siempre dejando camino de una reja a la otra.
     */
    public static List<int[]> munecasAlAzar(java.util.Random r) {
        List<int[]> libres = new ArrayList<>();
        for (int x = B_X0; x <= B_X1; x++) {
            for (int z = B_Z0; z <= B_Z1; z++) {
                if (!ocupadoB(x, z) && !apartadaB(x, z)) {
                    libres.add(new int[] {x, z});
                }
            }
        }
        java.util.Collections.shuffle(libres, r);
        List<int[]> l = new ArrayList<>();
        for (int[] c : libres) {
            if (l.size() >= MUNECAS) {
                break;
            }
            if (!lejosDeTodas(l, c[0], c[1], 2)) {
                continue;
            }
            l.add(c);
            if (!caminoLibre(l)) {
                l.remove(l.size() - 1);
            }
        }
        return l;
    }

    /** ¿(x, z) queda a {@code d} casillas o más (en las dos direcciones) de todas las muñecas? */
    public static boolean lejosDeTodas(List<int[]> l, int x, int z, int d) {
        for (int[] m : l) {
            if (Math.abs(m[0] - x) < d && Math.abs(m[1] - z) < d) {
                return false;
            }
        }
        return true;
    }

    /** ¿Ahí se puede poner (o mover) una muñeca? */
    public static boolean casillaMuneca(int x, int z) {
        return !ocupadoB(x, z) && !apartadaB(x, z);
    }

    /**
     * El cuarto de las muñecas: oscuro de punta a punta (solo la linterna de quien trae las esposas alumbra). Ver {@link #A_X0},
     * {@link #B_X0} y {@link #C_X0}.
     */
    private static void munecasCuarto(Plano p, String pre) {
        // los tres cuartos, sin una sola luz
        oscuroVacio(p, A_X0, A_Z0, A_X1, A_Z1, C + "parquet");
        oscuroVacio(p, B_X0, B_Z0, B_X1, B_Z1, C + "parquet");
        oscuroVacio(p, C_X0, C_Z0, C_X1, C_Z1, C + "parquet");
        // la entrada desde el pasillo
        p.caja(38, 1, 113, 41, 4, 113, "air");
        // ---------------------------------------------------------------- el recibidor: la placa y la palanca
        puerta(p, pre + "rejaA", REJA_A_X, REJA_A_Z);
        p.set(PLACA_X, 1, PLACA_Z, C + "placa_presion");
        p.marca(pre + "placa", PLACA_X, 1, PLACA_Z, 0);
        p.set(PALANCA_A_X, 2, PALANCA_A_Z, C + "palanca[face=wall,facing=north,powered=false]");
        p.marca(pre + "palancaA", PALANCA_A_X, 2, PALANCA_A_Z, 0);
        // juguetes y percheros (lejos de la placa y de la palanca)
        p.set(A_X0, 1, A_Z0, C + "caja_juguete[facing=east]");
        p.set(A_X0, 1, A_Z1, C + "caballito[facing=east]");
        p.set(A_X1, 1, A_Z0, C + "maniqui[facing=west,half=lower]");
        p.set(A_X1, 2, A_Z0, C + "maniqui[facing=west,half=upper]");
        p.set(A_X0 + 1, 1, A_Z1, C + "cubos_letras[facing=north]");
        p.set(A_X0, 3, A_Z0 + 2, C + "retrato_nina[facing=east]");
        p.set(A_X1, 3, A_Z0 + 2, C + "retrato_nina[facing=west]");
        repisa(p, A_X0 + 3, A_Z0 - 1, A_X0 + 3, A_Z0, "south");
        repisa(p, A_X1 - 3, A_Z0 - 1, A_X1 - 3, A_Z0, "south");
        p.letrero(38, 3, 109, "", "south", "white", "Solo uno lleva luz.", "No toquen", "a las muñecas.");
        p.letrero(33, 3, A_Z1, "", "north", "red", "Uno pisa.", "Otro jala.");
        p.marca(pre + "ck.oscuro", 39, 1, A_Z0, 0);
        p.marca(pre + "oscuro", A_X0, 1, A_Z0, 0);
        // ---------------------------------------------------------------- el cuarto de juegos
        for (Object[] m : MUEBLES_B) {
            int x = (int) m[0], z = (int) m[1], alto = (int) m[2];
            String b = (String) m[3];
            if (alto == 2) {
                String base = b.substring(0, b.length() - 1);
                p.set(x, 1, z, C + base + ",half=lower]");
                p.set(x, 2, z, C + base + ",half=upper]");
            } else {
                p.set(x, 1, z, C + b);
            }
        }
        // la tetera y una muñequita sentada en la merienda (encima de las mesas)
        p.set(41, 2, 124, C + "tetera[facing=south]");
        p.set(42, 2, 124, C + "muneca[facing=north]");
        p.set(35, 2, 133, C + "muneca[facing=south]");
        for (int x = LIBRERO_X0; x <= LIBRERO_X1; x++) {
            if (x == HUECO_LIBRERO || x == HUECO_LIBRERO + 1) {
                continue;
            }
            for (int y = 1; y <= 3; y++) {
                p.set(x, y, LIBRERO_Z, "minecraft:bookshelf");
            }
        }
        // encima del librero, muñecas viejas viendo a los dos lados
        for (int x = LIBRERO_X0 + 1; x <= LIBRERO_X1; x += 3) {
            if (x != HUECO_LIBRERO && x != HUECO_LIBRERO + 1) {
                p.set(x, 4, LIBRERO_Z, C + "muneca[facing=" + (x % 2 == 0 ? "north" : "south") + "]");
            }
        }
        // repisas con muñequitas en los muros largos, retratos y relojes arriba de la cabeza
        for (int x = B_X0 + 2; x < B_X1 - 1; x += 4) {
            repisa(p, x, B_Z1 + 1, x, B_Z1, "north");
        }
        for (int z = B_Z0 + 2; z < B_Z1; z += 4) {
            repisa(p, B_X0 - 1, z, B_X0, z, "east");
            repisa(p, B_X1 + 1, z + 1, B_X1, z + 1, "west");
        }
        p.set(B_X0, 3, 124, C + "retrato_nina[facing=east]");
        p.set(B_X1, 3, 129, C + "retrato_nina[facing=west]");
        p.set(27, 3, B_Z0, C + "reloj[facing=south]");
        // marionetas colgando del techo (arriba de la cabeza) y telarañas
        for (int[] q : new int[][] {{24, 126}, {34, 126}, {45, 126}, {22, 134}, {39, 131}, {47, 135}}) {
            p.colgar(q[0], 4, q[1], C + "marioneta[facing=" + (q[0] % 2 == 0 ? "south" : "west") + "]");
        }
        for (int[] q : new int[][] {{B_X0, B_Z0}, {B_X1, B_Z0}, {B_X0, B_Z1}, {B_X1, B_Z1}, {B_X0, 128}, {B_X1, 129}}) {
            p.pegarArriba(q[0], 4, q[1], C + "telarana");
        }
        papel(p, B_X0, B_Z0, B_X1, B_Z1, C + "papel_rosa");
        puerta(p, pre + "rejaB", REJA_B_X, REJA_B_Z);
        p.marca(pre + "ck.munecas", REJA_A_X + 1, 1, B_Z0 + 1, 0);
        // ---------------------------------------------------------------- las tres muñecas
        String[] num = {"I", "II", "III"};
        for (int i = 0; i < 3; i++) {
            int x = PALANCAS_C[i];
            p.set(x, 2, PALANCAS_C_Z, C + "palanca[face=wall,facing=north,powered=false]");
            p.marca(pre + "palancaC." + i, x, 2, PALANCAS_C_Z, 0);
            p.texto(x, 3, PALANCAS_C_Z, "placa", "north", 0xE8E2D0, num[i]);
            // la muñeca de cada palanca, sentada en su repisa (arriba)
            p.set(x, 4, PALANCAS_C_Z, C + "losa_madera[type=top]");
            p.set(x, 5, PALANCAS_C_Z, C + "muneca[facing=north]");
        }
        // el orden, escrito con crayón en el muro de enfrente (lo cambia el evento en cada equipo)
        // (9-dic) más grande: con la linterna, desde las palancas, la letra normal apenas se leía
        p.textoGrande(23, 3, C_Z0, "rayon", "south", 0xC86A8A, 1.7F, "Despiértenlas", "en orden:", "? · ? · ?");
        p.marca(pre + "orden", 23, 3, C_Z0, 0);
        p.set(C_X0, 1, C_Z1, C + "cuna[facing=east]");
        p.set(C_X1, 1, C_Z0, C + "caballito[facing=west]");
        p.set(C_X0, 3, 142, C + "retrato_nina[facing=east]");
        p.pegarArriba(C_X1, 4, C_Z1, C + "telarana");
        papel(p, C_X0, C_Z0, C_X1, C_Z1, C + "papel_tapiz");
        puerta(p, pre + "puerta4", PUERTA4_X, PUERTA4_Z);
        p.marca(pre + "ck.tres", REJA_B_X + 1, 1, C_Z0 + 1, 0);
        p.marca(pre + "ck.salida", PUERTA4_X + 1, 1, PUERTA4_Z + 2, 0);
    }

    /** Un cuarto vacío de piso {@code piso}, alto 5, sin ninguna luz, con vigas en el techo. */
    private static void oscuroVacio(Plano p, int x0, int z0, int x1, int z1, String piso) {
        p.caja(x0, 1, z0, x1, 5, z1, "air");
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                p.set(x, 0, z, piso);
                if (z % 4 == 2) {
                    p.set(x, 6, z, TECHO_B + "[axis=x]");
                }
            }
        }
    }

    /** Los muros de alrededor de un cuarto, tapizados de {@code papel} (de y 2 a 4) con lambrín de madera abajo (solo donde hay muro). */
    private static void papel(Plano p, int x0, int z0, int x1, int z1, String papel) {
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                boolean orilla = x == x0 - 1 || x == x1 + 1 || z == z0 - 1 || z == z1 + 1;
                if (!orilla) {
                    continue;
                }
                for (int y = 1; y <= 5; y++) {
                    if (MURO.equals(p.get(x, y, z))) {
                        p.set(x, y, z, y == 1 ? C + "panel_madera" : papel);
                    }
                }
            }
        }
    }

    /** Un muro de muebles de un bloque de grueso hasta el techo (y 1 a 4) en la fila z, de x0 a x1: libreros, archiveros y barriles. */
    private static void muroMuebles(Plano p, int x0, int x1, int z) {
        for (int x = x0; x <= x1; x++) {
            String r = p.elegir("libros", "libros", "libros", "libros", "archivo", "archivo", "barril", "barril", "panel");
            String[] col;
            if (r.equals("libros")) {
                col = new String[] {"minecraft:bookshelf", "minecraft:bookshelf", "minecraft:bookshelf", "minecraft:bookshelf"};
            } else if (r.equals("archivo")) {
                col = new String[] {C + "estante_archivo", C + "estante_archivo", C + "estante_archivo", C + "panel_madera"};
            } else if (r.equals("barril")) {
                col = new String[] {"minecraft:barrel[facing=up]", "minecraft:barrel[facing=up]", "minecraft:bookshelf", "minecraft:bookshelf"};
            } else {
                col = new String[] {C + "panel_madera", C + "panel_madera", "minecraft:bookshelf", C + "panel_madera"};
            }
            for (int y = 1; y <= 4; y++) {
                p.set(x, y, z, col[y - 1]);
            }
        }
    }
}
