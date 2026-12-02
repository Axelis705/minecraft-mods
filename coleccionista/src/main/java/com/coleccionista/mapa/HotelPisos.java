package com.coleccionista.mapa;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * El hotel del Coleccionista, versión 2 (28-nov-2026, pedido de Axelis tras jugarlo): 20 pisos CERRADOS (no se ve un piso desde otro),
 * cada uno con pasillos largos en anillo y en cruz, 44 cuartos con su número en la puerta y dos cubos de escalera en esquinas opuestas
 * (para subir o bajar hay que cruzar el piso).
 * <p>
 * Cómo se arma, para que nunca quede nada roto: cada piso empieza MACIZO y se le van sacando los pasillos, los cuartos y los cubos (así no
 * quedan hoyos ni paredes a medias). Los muebles se ponen con reglas: los de piso encima del piso, los de pared con pared atrás, los del
 * techo con techo arriba, las camas y los muebles altos completos, y nunca frente a una puerta. Lo revisa {@link Revisor} (sin Minecraft)
 * y, ya puesto, la revisión del mundo del Core.
 * <pre>
 *   Cada piso: x 0..64, z 0..48, de 6 de alto (piso en y0, se camina de y0+1 a y0+4, techo en y0+5).
 *   Pasillos (3 de ancho): anillo x 8..10 / 54..56 y z 8..10 / 38..40; cruz z 23..25 (de x 11 a 53) y x 31..33 (de z 11 a 37).
 *   Cuartos: afuera del anillo (norte, sur, oeste y este) y en los cuatro cuadros de adentro.
 *   Cubo A (x 12..13, z 12..21): en los pisos impares sube (se entra por el pasillo norte); en los pares llega (sale a la cruz).
 *   Cubo B (x 51..52, z 27..36): en los pisos pares sube (se entra por el pasillo sur); en los impares llega (sale a la cruz).
 * </pre>
 * Marcas: {@code hotel.cab.K} (adentro de cada ascensor de llegada, mirando al pasillo), {@code hotel.serv.N} (puerta de servicio, mirando
 * al clóset) con {@code .k0..k3} y {@code .fondo}, {@code hotel.tubo.K} (la tubería colgada enfrente de cada llegada), {@code hotel.rata.N},
 * {@code hotel.pua.N}, {@code hotel.cand.N}, {@code hotel.charco.N}, {@code hotel.nota.N} (donde se escriben las pistas),
 * {@code hotel.bot.N} (botiquines), {@code hotel.cuarto.F.NNN} (el número de cada cuarto, en su puerta).
 */
public final class HotelPisos {
    private static final String C = "coleccionista:";
    public static final int X1 = 64, Z1 = 48, PISOS = 20, ALTO = 6;
    /** Direcciones: norte, sur, este, oeste (de un cuarto hacia el pasillo, por su puerta). */
    static final int[][] DIR = {{0, -1}, {0, 1}, {1, 0}, {-1, 0}};
    static final String[] NOMBRE = {"north", "south", "east", "west"};
    static final float[] YAW = {180F, 0F, 270F, 90F};

    /** Cuántas cosas se pusieron (para la revisión). */
    public static int cuartos, muebles, ascensores, puertas, notas;

    private HotelPisos() {
    }

    /** El piso (1..20) de una altura y la altura del piso. */
    public static int piso(int y) {
        return Math.floorDiv(y, ALTO) + 1;
    }

    public static int y0(int piso) {
        return (piso - 1) * ALTO;
    }

    // ------------------------------------------------------------------ los temas de cada piso

    /** El tema de un piso: materiales y qué cuartos lleva. */
    public record Tema(String nombre, String pared, String zocalo, String piso, String pasillo, String orilla, String lampara, String[] tipos) {
    }

    static final Tema[] TEMAS = {
            new Tema("Recepción", "papel_tapiz", "madera_pulida", "marmol_crema", "tapete_rojo", "marmol_negro", "plafon",
                    new String[] {"oficina", "maletas", "habitacion", "salon"}),
            new Tema("Salón de baile", "papel_dorado", "madera_pulida", "parquet", "tapete_rojo", "tapete_orilla", "plafon",
                    new String[] {"salon", "comedor", "habitacion"}),
            new Tema("Habitaciones verdes", "papel_verde", "panel_madera", "parquet", "tapete_rojo", "tapete_orilla", "plafon",
                    new String[] {"habitacion", "habitacion", "bano"}),
            new Tema("Lavandería", "azulejo_sucio", "concreto", "linoleo", "linoleo", "concreto_piso", "lampara_tubo",
                    new String[] {"lavanderia", "bodega", "bano"}),
            new Tema("Cuartos quemados", "ladrillo_oscuro", "ladrillo_oscuro", "tablon", "tablon", "ladrillo_oscuro", "farol",
                    new String[] {"quemado", "quemado", "habitacion"}),
            new Tema("Spa", "azulejo", "azulejo_remate", "azulejo", "azulejo", "azulejo_remate", "plafon",
                    new String[] {"bano", "spa", "bano"}),
            new Tema("Habitaciones rosas", "papel_rosa", "panel_madera", "parquet", "tapete_rojo", "tapete_orilla", "plafon",
                    new String[] {"habitacion", "habitacion", "bano"}),
            new Tema("Inundado", "papel_verde", "concreto_humedo", "concreto_humedo", "lodo", "concreto_humedo", "lampara_tubo",
                    new String[] {"inundado", "habitacion", "bodega"}),
            new Tema("Oficinas", "panel_madera", "madera_pulida", "linoleo_verde", "linoleo_verde", "panel_madera", "lampara_tubo",
                    new String[] {"oficina", "oficina", "archivo"}),
            new Tema("Cocinas", "azulejo_sucio", "azulejo_remate", "azulejo", "concreto_piso", "azulejo_remate", "lampara_tubo",
                    new String[] {"cocina", "comedor", "bodega"}),
            new Tema("Habitaciones azules", "papel_azul", "panel_madera", "parquet", "tapete_rojo", "tapete_orilla", "plafon",
                    new String[] {"habitacion", "habitacion", "bano"}),
            new Tema("Biblioteca", "panel_madera", "madera_pulida", "parquet", "tapete_rojo", "madera_pulida", "plafon",
                    new String[] {"biblioteca", "biblioteca", "oficina"}),
            new Tema("Nivel 0", "papel_amarillo", "papel_amarillo", "alfombra_humeda", "alfombra_humeda", "alfombra_humeda", "lampara_tubo",
                    new String[] {"enfermeria", "enfermeria", "bano"}),
            new Tema("Suites", "papel_dorado", "madera_pulida", "marmol_crema", "tapete_rojo", "marco_dorado", "plafon",
                    new String[] {"suite", "suite", "habitacion"}),
            new Tema("Habitaciones viejas", "papel_tapiz", "panel_madera", "parquet", "tapete_rojo", "tapete_orilla", "plafon",
                    new String[] {"habitacion", "habitacion", "maletas"}),
            new Tema("Juguetería", "papel_rosa", "madera_pulida", "parquet", "tapete_rojo", "tapete_orilla", "plafon",
                    new String[] {"juguetes", "juguetes", "habitacion"}),
            new Tema("Almacén", "concreto", "concreto", "concreto_piso", "concreto_piso", "concreto", "lampara_tubo",
                    new String[] {"bodega", "maletas", "bodega"}),
            new Tema("Habitaciones quemadas", "ladrillo_oscuro", "ladrillo_oscuro", "tablon", "tablon", "ladrillo_oscuro", "farol",
                    new String[] {"quemado", "habitacion", "quemado"}),
            new Tema("Suites doradas", "papel_dorado", "marmol_negro", "marmol_negro", "tapete_rojo", "marco_dorado", "plafon",
                    new String[] {"suite", "salon", "habitacion"}),
            new Tema("Ático", "tablon", "tablon", "tablon", "tablon", "parquet", "farol",
                    new String[] {"bodega", "maletas", "juguetes"}),
    };

    public static Tema tema(int piso) {
        return TEMAS[Math.max(0, Math.min(TEMAS.length - 1, piso - 1))];
    }

    // ------------------------------------------------------------------ los cuartos

    /** Un cuarto: su interior (x0..x1, z0..z1), su puerta (px, pz, en el muro) y hacia dónde da la puerta (al pasillo). */
    static final class Cuarto {
        final String nombre;
        final int x0, z0, x1, z1, px, pz, dir;
        String tipo;
        int numero;

        Cuarto(String nombre, int x0, int z0, int x1, int z1, int px, int pz, int dir) {
            this.nombre = nombre;
            this.x0 = x0;
            this.z0 = z0;
            this.x1 = x1;
            this.z1 = z1;
            this.px = px;
            this.pz = pz;
            this.dir = dir;
        }

        boolean dentro(int x, int z) {
            return x >= x0 && x <= x1 && z >= z0 && z <= z1;
        }

        /** La casilla de adentro junto a la puerta. */
        int[] adentro() {
            return new int[] {px - DIR[dir][0], pz - DIR[dir][1]};
        }
    }

    private static final int N = 0, S = 1, E = 2, O = 3;

    /** Los 44 cuartos de un piso (los mismos en todos; algunos se vuelven ascensor de llegada o puerta de servicio). */
    static List<Cuarto> plantilla() {
        List<Cuarto> l = new ArrayList<>();
        int[][] franja = {{1, 13, 11}, {15, 20, 17}, {22, 27, 24}, {29, 35, 32}, {37, 42, 39}, {44, 49, 46}, {51, 63, 53}};
        for (int i = 0; i < franja.length; i++) {
            int[] f = franja[i];
            l.add(new Cuarto("N" + (i + 1), f[0], 1, f[1], 6, f[2], 7, S));
            l.add(new Cuarto("S" + (i + 1), f[0], 42, f[1], 47, f[2], 41, N));
        }
        int[][] lado = {{8, 13, 11}, {15, 20, 17}, {22, 26, 24}, {28, 33, 30}, {35, 40, 37}};
        for (int i = 0; i < lado.length; i++) {
            int[] f = lado[i];
            l.add(new Cuarto("O" + (i + 1), 1, f[0], 6, f[1], 7, f[2], E));
            l.add(new Cuarto("E" + (i + 1), 58, f[0], 63, f[1], 57, f[2], O));
        }
        // los cuatro cuadros de adentro (filas de cuartos espalda con espalda). Desde el 29-nov-2026 cada cuadro deja lugar para DOS cubos de
        // escalera (franjas de 2 de ancho, ver ESCALERAS): al oeste en x 12..13 y 28..29, al este en x 35..36 y 51..52; los cuartos van entre
        // ellas. Las puertas, a 4 o más de los arcos de las escaleras (para que sus letreros no se encimen)
        int[][] oeste = {{15, 19, 17}, {21, 26, 23}}, este = {{38, 43, 40}, {45, 49, 47}};
        for (int i = 0; i < 2; i++) {
            l.add(new Cuarto("NO" + (i + 1), oeste[i][0], 12, oeste[i][1], 15, oeste[i][2], 11, N));
            l.add(new Cuarto("NO" + (i + 3), oeste[i][0], 17, oeste[i][1], 21, oeste[i][2], 22, S));
            l.add(new Cuarto("NE" + (i + 1), este[i][0], 12, este[i][1], 15, este[i][2], 11, N));
            l.add(new Cuarto("NE" + (i + 3), este[i][0], 17, este[i][1], 21, este[i][2], 22, S));
            l.add(new Cuarto("SO" + (i + 1), oeste[i][0], 27, oeste[i][1], 31, oeste[i][2], 26, N));
            l.add(new Cuarto("SO" + (i + 3), oeste[i][0], 33, oeste[i][1], 36, oeste[i][2], 37, S));
            l.add(new Cuarto("SE" + (i + 1), este[i][0], 27, este[i][1], 31, este[i][2], 26, N));
            l.add(new Cuarto("SE" + (i + 3), este[i][0], 33, este[i][1], 36, este[i][2], 37, S));
        }
        return l;
    }

    /**
     * Los cuartos que en ese piso son ascensor de llegada (dos por piso, en lugares distintos en pisos pares e impares). Todos a los lados
     * (oeste y este): su tubería queda enfrente, en el muro liso de un cuadro de adentro, lejos de puertas y escaleras.
     */
    static String[] llegadas(int piso) {
        return piso % 2 == 1 ? new String[] {"O2", "E4"} : new String[] {"O4", "E2"};
    }

    /** Los cuartos que en ese piso son puerta de servicio: A y B. */
    static String[] servicios(int piso) {
        return piso % 2 == 1 ? new String[] {"NE2", "SO3"} : new String[] {"NE4", "SO1"};
    }

    // ------------------------------------------------------------------ las escaleras posibles

    /**
     * Las escaleras posibles (29-nov-2026, "que las escaleras vayan cambiando de lugar"): entre cada piso y el de arriba hay CUATRO cubos
     * de escalera construidos; en cada partida el juego deja abierto uno solo y a los otros les clava tablas en las dos puertas (con el
     * letrero CLAUSURADA). Los de los pisos nones suben por los cuadros del norte (se entra por el pasillo norte, se sale a la cruz); los de
     * los pares, por los del sur (se entra por el pasillo sur). Cada número es la x del lado oeste de la franja (2 de ancho).
     */
    public static final int[] ESCALERAS = {12, 28, 35, 51};

    /** Marca de la puerta de abajo (a) o de arriba (b) del cubo {@code c} que sube del piso {@code f}. */
    public static String marcaEscalera(int f, int c, char ab) {
        return "hotel.esc." + f + "." + c + "." + ab;
    }

    // ------------------------------------------------------------------ los pisos distintos

    /** Qué clase de piso es (29-nov-2026: "que no todos los pisos sean un rectángulo copiado"). */
    public enum Planta {
        /** Pasillos en anillo y en cruz, y cuartos. */
        NORMAL,
        /** El almacén: el centro es una bodega enorme llena de cajas y estantes, con cuartos raros adentro. */
        ALMACEN,
        /** Sin paredes: el incendio tiró los muros de adentro; quedan columnas, pedazos de muro y escombro. */
        DERRUMBADO,
        /** El piso que no debería existir: papel tapiz amarillo, alfombra húmeda y lámparas que zumban, sin fin. */
        NIVEL_CERO
    }

    public static Planta planta(int f) {
        return switch (f) {
            case 5, 18 -> Planta.DERRUMBADO;
            case 13 -> Planta.NIVEL_CERO;
            case 17 -> Planta.ALMACEN;
            default -> Planta.NORMAL;
        };
    }

    /**
     * Los pisos con elevador exprés (30-nov-2026, Axelis: "del 1 al 5, al 10, al 15 y al 20, y entre todos"): en el lugar del cuarto N4
     * (arriba de la cruz), una cabina de 4 x 4 con cuatro botones (uno por cada otro piso exprés) y su puerta corrediza al pasillo norte.
     */
    public static final int[] EXPRES = {1, 5, 10, 15, 20};
    static final String CUARTO_EXPRES = "N4";
    /** El interior de la cabina exprés (x0, z0, x1, z1), en todos los pisos que la tienen. */
    public static final int[] EXPRES_DENTRO = {30, 3, 33, 6};

    public static boolean expres(int f) {
        for (int e : EXPRES) {
            if (e == f) {
                return true;
            }
        }
        return false;
    }

    /** Los pisos con un elevador descompuesto (en el lugar de un cuarto) y cuál cuarto. */
    static String elevadorRoto(int f) {
        return switch (f) {
            case 3 -> "N3";
            case 8 -> "S5";
            case 15 -> "N6";
            default -> null;
        };
    }

    /** Los pisos con un tramo del pasillo derrumbado (no se pasa: hay que rodear) y dónde: {x0, z0, x1, z1}. */
    static int[] derrumbe(int f) {
        return switch (f) {
            case 7 -> new int[] {20, 8, 21, 10};
            case 11 -> new int[] {42, 38, 43, 40};
            case 16 -> new int[] {54, 27, 56, 28};
            case 20 -> new int[] {42, 8, 43, 10};
            default -> null;
        };
    }

    // ------------------------------------------------------------------ construir

    /** Lo que se guarda de cada piso entre una vuelta y otra. */
    private record Hecho(int f, Tema t, Set<Long> pasillo, List<Cuarto> normales, Random r, Planta pl) {
    }

    public static Plano crear(long semilla) {
        Plano p = new Plano(semilla);
        cuartos = muebles = ascensores = puertas = notas = 0;
        int[] cont = new int[8];
        // 1) la obra de todos los pisos; 2) los cubos de escalera (cortan el piso de arriba, así que ya debe existir); 3) los adornos y lo
        // del juego, cuando ya no se va a mover ningún muro (si no, un cuadro podría quedar colgado de una pared que luego se abre)
        List<Hecho> hechos = new ArrayList<>();
        for (int f = 1; f <= PISOS; f++) {
            hechos.add(obra(p, f, new Random(semilla * 131 + f * 7919L)));
        }
        p.caja(0, PISOS * ALTO, 0, X1, PISOS * ALTO, Z1, C + "concreto");
        for (int f = 1; f <= PISOS; f++) {
            for (int c = 0; c < ESCALERAS.length; c++) {
                cuboA(p, f, y0(f), c);
                cuboB(p, f, y0(f), c);
            }
        }
        for (Hecho h : hechos) {
            decorarPasillos(p, h.f(), y0(h.f()), h.t(), h.pasillo(), h.r(), h.pl());
            juego(p, h.f(), y0(h.f()), h.t(), h.normales(), h.pasillo(), h.r(), cont);
        }
        for (Hecho h : hechos) {
            for (Cuarto c : h.normales()) {
                new Amueblar(p, c, y0(h.f()), h.r()).todo();
            }
        }
        // (los tramos de pared apartados para las pistas de los cuartos vuelven a ser aire)
        for (Map.Entry<Long, String> e : p.m.entrySet()) {
            if (APARTADO.equals(e.getValue())) {
                e.setValue("air");
            }
        }
        // 4) la luz pareja (invisible), al final para no estorbar nada: con solo las lámparas el hotel quedaba casi negro en las fotos
        for (Hecho h : hechos) {
            alumbrar(p, y0(h.f()), h.pasillo(), h.normales(), h.pl());
        }
        return p;
    }

    /**
     * Luz invisible: en el pasillo, cada 4 casillas por el centro (nivel 10, como el hotel de antes); en cada cuarto, una en medio (9).
     * Solo en casillas de aire, a la altura de la cabeza o más arriba: no estorba al caminar ni tapa nada.
     */
    private static void alumbrar(Plano p, int y0, Set<Long> pasillo, List<Cuarto> cuartos, Planta pl) {
        for (long k : pasillo) {
            int x = Plano.kx(k), z = Plano.kz(k);
            boolean centroX = pasillo.contains(Plano.key(x - 1, 0, z)) && pasillo.contains(Plano.key(x + 1, 0, z));
            boolean centroZ = pasillo.contains(Plano.key(x, 0, z - 1)) && pasillo.contains(Plano.key(x, 0, z + 1));
            // (en los salones grandes, en cuadrícula: si no, sería una de cada cuatro casillas)
            boolean toca = pl == Planta.NORMAL ? (centroX || centroZ) && Math.floorMod(x + z, 4) == 2 : x % 4 == 2 && z % 4 == 2;
            if (toca && p.vacio(x, y0 + 3, z)) {
                p.set(x, y0 + 3, z, "light[level=" + (pl == Planta.NIVEL_CERO ? 12 : 10) + "]");
            }
        }
        // los cubos de escalera: luz en los dos descansos de cada cubo (los del norte y los del sur)
        for (int x0 : ESCALERAS) {
            for (int[] q : new int[][] {{x0, 13}, {x0 + 1, 20}, {x0, 28}, {x0 + 1, 35}}) {
                for (int y = y0 + 3; y >= y0 + 2; y--) {
                    if (p.vacio(q[0], y, q[1])) {
                        p.set(q[0], y, q[1], "light[level=11]");
                        break;
                    }
                }
            }
        }
        for (Cuarto c : cuartos) {
            int cx = (c.x0 + c.x1) / 2, cz = (c.z0 + c.z1) / 2;
            for (int y = y0 + 3; y <= y0 + 4; y++) {
                if (p.vacio(cx, y, cz)) {
                    p.set(cx, y, cz, "light[level=9]");
                    break;
                }
            }
        }
    }

    /** Contadores de marcas (rata, púa, candelabro, charco, nota, botiquín, tubo). */
    private static final int RATA = 0, PUA = 1, CAND = 2, CHARCO = 3, NOTA = 4, BOT = 5, TECHO = 6, VAPOR = 7;

    private static Hecho obra(Plano p, int f, Random r) {
        int y0 = y0(f);
        Tema t = tema(f);
        Planta pl = planta(f);
        String pared = C + t.pared(), zocalo = C + t.zocalo();
        // 1) macizo: el piso, los muros y el techo; después se le saca todo lo hueco
        p.caja(0, y0, 0, X1, y0, Z1, C + t.piso());
        for (int y = y0 + 1; y <= y0 + 4; y++) {
            String b = y == y0 + 1 ? zocalo : pared;
            p.caja(0, y, 0, X1, y, Z1, b);
        }
        p.caja(0, y0 + 5, 0, X1, y0 + 5, Z1, C + (pl == Planta.NIVEL_CERO ? "plafon_oficina" : "techo_yeso"));
        // el muro de afuera, de concreto (con ventanas tapiadas con tablones)
        for (int y = y0 + 1; y <= y0 + 5; y++) {
            for (int x = 0; x <= X1; x++) {
                p.set(x, y, 0, C + "concreto");
                p.set(x, y, Z1, C + "concreto");
            }
            for (int z = 0; z <= Z1; z++) {
                p.set(0, y, z, C + "concreto");
                p.set(X1, y, z, C + "concreto");
            }
        }
        // 2) los pasillos
        List<int[]> pasillos = new ArrayList<>();
        pasillos.add(new int[] {8, 8, 56, 10});    // norte
        pasillos.add(new int[] {8, 38, 56, 40});   // sur
        pasillos.add(new int[] {8, 8, 10, 40});    // oeste
        pasillos.add(new int[] {54, 8, 56, 40});   // este
        pasillos.add(new int[] {11, 23, 53, 25});  // cruz este-oeste
        pasillos.add(new int[] {31, 11, 33, 37});  // cruz norte-sur
        Set<Long> pasillo = new HashSet<>();
        for (int[] q : pasillos) {
            for (int x = q[0]; x <= q[2]; x++) {
                for (int z = q[1]; z <= q[3]; z++) {
                    pasillo.add(Plano.key(x, 0, z));
                    // el piso del pasillo: alfombra al centro y orilla
                    boolean orilla = q[2] - q[0] == 2 ? x != q[0] + 1 : z != q[1] + 1;
                    p.set(x, y0, z, C + (orilla ? t.orilla() : t.pasillo()));
                    for (int y = y0 + 1; y <= y0 + 4; y++) {
                        p.set(x, y, z, "air");
                    }
                }
            }
        }
        // 3) los cuartos
        List<Cuarto> cs = plantilla();
        String[] lleg = llegadas(f), serv = servicios(f);
        int numero = 0;
        int tipoI = r.nextInt(t.tipos().length);
        List<Cuarto> normales = new ArrayList<>();
        for (Cuarto c : cs) {
            int k = indice(lleg, c.nombre);
            int sv = indice(serv, c.nombre);
            if (k >= 0) {
                llegada(p, c, y0, f, (f - 1) * 2 + k);
            } else if (sv >= 0) {
                servicio(p, c, y0, f, (f - 1) * 2 + sv, t);
            } else if (pl == Planta.NIVEL_CERO || pl != Planta.NORMAL && adentro(c)) {
                // (ese lugar lo ocupa el salón del piso)
                continue;
            } else if (c.nombre.equals(CUARTO_EXPRES) && expres(f)) {
                expres(p, c, y0, f);
            } else if (c.nombre.equals(elevadorRoto(f))) {
                elevadorRoto(p, c, y0);
            } else {
                c.tipo = t.tipos()[tipoI++ % t.tipos().length];
                c.numero = f * 100 + ++numero;
                cuarto(p, c, y0, t, r);
                normales.add(c);
            }
        }
        // 4) los pisos distintos: el salón de en medio (lo que no es escalera, clóset ni llegada) y lo que lleva
        if (pl != Planta.NORMAL) {
            Set<Long> macizo = apartados(cs, lleg, serv, pl == Planta.NIVEL_CERO);
            if (pl == Planta.NIVEL_CERO) {
                salon(p, y0, 1, 1, X1 - 1, Z1 - 1, macizo, pasillo, C + t.piso());
                nivelCero(p, y0, cs, lleg, serv, macizo, pasillo, r);
            } else {
                salon(p, y0, 8, 8, 56, 40, macizo, pasillo, C + (pl == Planta.ALMACEN ? "concreto_piso" : t.piso()));
                if (pl == Planta.ALMACEN) {
                    almacen(p, y0, macizo, r);
                } else {
                    derrumbado(p, y0, t, macizo, r);
                }
            }
        }
        int[] d = derrumbe(f);
        if (d != null) {
            derrumbar(p, y0, t, d, pasillo, r);
        }
        return new Hecho(f, t, pasillo, normales, r, pl);
    }

    /** ¿Es uno de los cuartos de los cuatro cuadros de adentro? */
    static boolean adentro(Cuarto c) {
        return c.nombre.startsWith("NO") || c.nombre.startsWith("NE") || c.nombre.startsWith("SO") || c.nombre.startsWith("SE");
    }

    /** ¿Es parte de los pasillos de siempre (el anillo y la cruz)? Ahí no se pone nada que estorbe (por ahí anda el Botones). */
    static boolean banda(int x, int z) {
        boolean anillo = (x >= 8 && x <= 10 || x >= 54 && x <= 56) && z >= 8 && z <= 40 || (z >= 8 && z <= 10 || z >= 38 && z <= 40) && x >= 8 && x <= 56;
        boolean cruz = z >= 23 && z <= 25 && x >= 11 && x <= 53 || x >= 31 && x <= 33 && z >= 11 && z <= 37;
        return anillo || cruz;
    }

    // ------------------------------------------------------------------ los pisos distintos

    /**
     * Lo que el salón no toca: los cubos de escalera con sus muros, los cuartos de servicio y, si se pide, los ascensores de llegada; y,
     * siempre, la tubería de enfrente de cada llegada con su muro (si no, se borraba o quedaba colgada del aire).
     */
    private static Set<Long> apartados(List<Cuarto> cs, String[] lleg, String[] serv, boolean llegadas) {
        Set<Long> m = new HashSet<>();
        for (int x0 : ESCALERAS) {
            caja(m, x0 - 1, 11, x0 + 2, 22);
            caja(m, x0 - 1, 26, x0 + 2, 37);
        }
        for (Cuarto c : cs) {
            boolean ll = indice(lleg, c.nombre) >= 0;
            if (indice(serv, c.nombre) >= 0 || ll && llegadas) {
                caja(m, c.x0 - 1, c.z0 - 1, c.x1 + 1, c.z1 + 1);
            }
            if (ll) {
                int dx = DIR[c.dir][0], dz = DIR[c.dir][1], ax = -dz, az = dx;
                int tx = c.px + dx * 3, tz = c.pz + dz * 3;
                for (int a = -1; a <= 1; a++) {
                    m.add(Plano.key(tx + dx + ax * a, 0, tz + dz + az * a));
                }
                m.add(Plano.key(tx, 0, tz));
                m.add(Plano.key(tx - dx, 0, tz - dz));
            }
        }
        return m;
    }

    private static void caja(Set<Long> m, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                m.add(Plano.key(x, 0, z));
            }
        }
    }

    /** Vacía el rectángulo (menos lo apartado): piso, hueco de cuatro de alto (el techo se queda) y todo cuenta como pasillo. */
    private static void salon(Plano p, int y0, int x0, int z0, int x1, int z1, Set<Long> macizo, Set<Long> pasillo, String piso) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                long k = Plano.key(x, 0, z);
                // (los pasillos de siempre ya están huecos y tienen sus cosas: placas de los cuartos y de las puertas de servicio, la
                // tubería de las llegadas; no se tocan)
                if (macizo.contains(k) || pasillo.contains(k)) {
                    continue;
                }
                p.set(x, y0, z, piso);
                for (int y = y0 + 1; y <= y0 + 4; y++) {
                    p.set(x, y, z, "air");
                }
                pasillo.add(k);
            }
        }
    }

    /** ¿Se puede poner algo en (x, z) del salón? Ni en los pasillos de siempre, ni junto a lo apartado (para no tapar puertas ni arcos). */
    private static boolean sePuede(Plano p, int y0, int x, int z, Set<Long> macizo) {
        if (banda(x, z) || !"air".equals(p.get(x, y0 + 1, z))) {
            return false;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (macizo.contains(Plano.key(x + dx, 0, z + dz))) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * El almacén (piso 17): el centro es una bodega enorme. Hileras de estantes y de cajas apiladas (de madera y de cartón, de una a tres)
     * hacen pasillos angostos; en medio, dos cuartos raros (el de las sillas que miran a la pared y el de los maniquíes que miran a la
     * puerta) y una jaula de alambre llena de cajas.
     */
    private static void almacen(Plano p, int y0, Set<Long> macizo, Random r) {
        String[] cajas = {"caja_madera", "caja_carton", "caja_carton"};
        String[] mira = {"north", "south", "east", "west"};
        // los cuartos raros y la jaula (primero, para que las hileras les den la vuelta)
        cuartoRaro(p, y0, 16, 12, 21, 16, true, macizo, r);
        cuartoRaro(p, y0, 38, 12, 43, 16, false, macizo, r);
        jaula(p, y0, 38, 28, 44, 34, macizo, r);
        // las hileras: de norte a sur, con un paso a la mitad de cada cuadro
        int[] hx = {17, 20, 23, 26, 39, 42, 45, 48};
        int[][] tramos = {{13, 21}, {27, 36}};
        for (int i = 0; i < hx.length; i++) {
            int x = hx[i];
            boolean estantes = i % 2 == 0;
            for (int[] tr : tramos) {
                int mitad = (tr[0] + tr[1]) / 2;
                for (int z = tr[0]; z <= tr[1]; z++) {
                    if (z == mitad || z == mitad + 1 || !sePuede(p, y0, x, z, macizo)) {
                        continue;
                    }
                    if (estantes) {
                        p.set(x, y0 + 1, z, C + "estante_archivo");
                        p.set(x, y0 + 2, z, C + "estante_archivo");
                        if (r.nextInt(3) == 0) {
                            p.set(x, y0 + 3, z, C + cajas[r.nextInt(cajas.length)] + "[facing=" + mira[r.nextInt(4)] + "]");
                        }
                    } else {
                        int h = 1 + r.nextInt(3);
                        for (int y = y0 + 1; y < y0 + 1 + h; y++) {
                            p.set(x, y, z, C + cajas[r.nextInt(cajas.length)] + "[facing=" + mira[r.nextInt(4)] + "]");
                        }
                    }
                }
            }
        }
        // cajas sueltas en algunos rincones de los pasillos de adentro (nunca en los de siempre)
        for (int n = 0; n < 40; n++) {
            int x = 15 + r.nextInt(35), z = 12 + r.nextInt(25);
            if (sePuede(p, y0, x, z, macizo) && sePuede(p, y0, x, z, macizo) && "air".equals(p.get(x - 1, y0 + 1, z))
                    && "air".equals(p.get(x + 1, y0 + 1, z)) && "air".equals(p.get(x, y0 + 1, z - 1)) && "air".equals(p.get(x, y0 + 1, z + 1))) {
                p.set(x, y0 + 1, z, C + cajas[r.nextInt(cajas.length)] + "[facing=" + mira[r.nextInt(4)] + "]");
            }
        }
    }

    /**
     * Un cuarto raro del almacén (x0..x1, z0..z1 con sus muros; la puerta al norte). {@code sillas}: las sillas en filas, todas mirando a la
     * pared del fondo, y escrito en ella "ESPERA TU TURNO"; si no, los maniquíes de costura, todos mirando a la puerta.
     */
    private static void cuartoRaro(Plano p, int y0, int x0, int z0, int x1, int z1, boolean sillas, Set<Long> macizo, Random r) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean muro = x == x0 || x == x1 || z == z0 || z == z1;
                for (int y = y0 + 1; y <= y0 + 4; y++) {
                    p.set(x, y, z, muro ? C + (y == y0 + 1 ? "panel_madera" : "yeso") : "air");
                }
                if (!muro) {
                    p.set(x, y0, z, C + "parquet");
                }
                macizo.add(Plano.key(x, 0, z));
            }
        }
        int px = (x0 + x1) / 2;
        p.set(px, y0 + 1, z0, C + "puerta_cuarto[facing=north,half=lower,hinge=left,open=false]");
        p.set(px, y0 + 2, z0, C + "puerta_cuarto[facing=north,half=upper,hinge=left,open=false]");
        p.set((x0 + x1) / 2, y0 + 4, (z0 + z1) / 2, C + "lampara_tubo[facing=north,encendida=true,falla=true]");
        if (sillas) {
            for (int x = x0 + 1; x <= x1 - 1; x++) {
                for (int z = z0 + 2; z <= z1 - 1; z++) {
                    if (x != px && (x + z) % 2 == 0) {
                        p.set(x, y0 + 1, z, C + "silla[facing=south]");
                    }
                }
            }
            p.texto(px, y0 + 2, z1 - 1, "rayon", "north", 0x5A3A3C, "ESPERA", "TU TURNO");
        } else {
            for (int x = x0 + 1; x <= x1 - 1; x += 2) {
                p.set(x, y0 + 1, z1 - 1, C + "maniqui[facing=north,half=lower]");
                p.set(x, y0 + 2, z1 - 1, C + "maniqui[facing=north,half=upper]");
            }
        }
    }

    /**
     * La jaula de alambre (barrotes) con cajas adentro, pegadas a los barrotes; la puerta de la jaula quedó abierta (un hueco al norte): se
     * puede entrar a buscar en las cajas.
     */
    private static void jaula(Plano p, int y0, int x0, int z0, int x1, int z1, Set<Long> macizo, Random r) {
        int gx = (x0 + x1) / 2;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean orilla = x == x0 || x == x1 || z == z0 || z == z1;
                boolean puerta = z == z0 && x == gx;
                for (int y = y0 + 1; y <= y0 + 3; y++) {
                    p.set(x, y, z, orilla && !puerta ? C + "barrotes" : "air");
                }
                boolean pegada = !orilla && (x == x0 + 1 || x == x1 - 1 || z == z1 - 1) && !(z == z0 + 1 && Math.abs(x - gx) <= 1);
                if (pegada && r.nextInt(4) > 0) {
                    int h = 1 + r.nextInt(2);
                    for (int y = y0 + 1; y < y0 + 1 + h; y++) {
                        p.set(x, y, z, C + (r.nextBoolean() ? "caja_madera" : "caja_carton") + "[facing=" + NOMBRE[r.nextInt(4)] + "]");
                    }
                }
                macizo.add(Plano.key(x, 0, z));
            }
        }
    }

    /**
     * Los pisos sin paredes (5 y 18, los quemados): el fuego tiró los muros de adentro. Quedan columnas donde se juntaban los muros,
     * pedazos de muro de uno o dos de alto, escombro, tablas, brasas y papeles quemados.
     */
    private static void derrumbado(Plano p, int y0, Tema t, Set<Long> macizo, Random r) {
        String pared = C + t.pared(), zocalo = C + t.zocalo();
        int[] cx = {11, 14, 20, 27, 30, 34, 37, 44, 50, 53}, cz = {11, 16, 22, 26, 32, 37};
        for (int x : cx) {
            for (int z : cz) {
                if (!banda(x, z) && !macizo.contains(Plano.key(x, 0, z))) {
                    for (int y = y0 + 1; y <= y0 + 4; y++) {
                        p.set(x, y, z, y == y0 + 1 ? zocalo : pared);
                    }
                }
            }
        }
        // pedazos de muro en las líneas donde estaban los muros
        for (int x = 11; x <= 53; x++) {
            for (int z = 11; z <= 37; z++) {
                boolean linea = z == 16 || z == 32 || x == 20 || x == 44 || z == 11 || z == 22 || z == 26 || z == 37;
                if (!linea || !sePuede(p, y0, x, z, macizo) || r.nextInt(100) >= 30) {
                    continue;
                }
                // (de tres de alto: uno de alto se podía brincar y quedaba como escalón sin escalera; arriba de uno de dos cabía una
                // persona a la que nadie llega)
                p.set(x, y0 + 1, z, zocalo);
                p.set(x, y0 + 2, z, pared);
                p.set(x, y0 + 3, z, pared);
            }
        }
        // el escombro de lo demás
        for (int x = 11; x <= 53; x++) {
            for (int z = 11; z <= 37; z++) {
                if (!sePuede(p, y0, x, z, macizo)) {
                    continue;
                }
                int q = r.nextInt(100);
                if (q < 4) {
                    p.set(x, y0 + 1, z, C + "losa_tablon[type=bottom]");
                } else if (q < 7) {
                    p.set(x, y0 + 1, z, C + "brasas[facing=" + NOMBRE[r.nextInt(4)] + "]");
                } else if (q < 13) {
                    p.set(x, y0 + 1, z, C + "papeles[facing=" + NOMBRE[r.nextInt(4)] + "]");
                } else if (q < 19) {
                    p.set(x, y0 + 1, z, C + "mancha[facing=" + NOMBRE[r.nextInt(4)] + "]");
                }
            }
        }
    }

    /**
     * El piso que no debería existir (el 13, el "nivel 0"): papel tapiz amarillo, alfombra húmeda, plafones de oficina y lámparas de tubo
     * que zumban. Todo el piso es un mismo cuarto partido por muros a medias en cuadrícula (cada tramo de muro deja siempre un hueco: nunca
     * se cierra un cuarto). Quedan las dos llegadas, las dos puertas de servicio y los cubos de escalera, con espacio enfrente.
     */
    private static void nivelCero(Plano p, int y0, List<Cuarto> cs, String[] lleg, String[] serv, Set<Long> macizo, Set<Long> pasillo,
            Random r) {
        String muro = C + "papel_amarillo";
        // lo que se queda libre: enfrente de los arcos de las escaleras, de las puertas de servicio y de las llegadas, y los puntos de la
        // ronda del Botones
        Set<Long> libre = new HashSet<>();
        for (int x0 : ESCALERAS) {
            caja(libre, x0 - 1, 8, x0 + 2, 10);
            caja(libre, x0 - 1, 23, x0 + 2, 25);
            caja(libre, x0 - 1, 38, x0 + 2, 40);
        }
        for (Cuarto c : cs) {
            if (indice(serv, c.nombre) >= 0 || indice(lleg, c.nombre) >= 0) {
                int dx = DIR[c.dir][0], dz = DIR[c.dir][1], ax = -dz, az = dx;
                for (int k = 1; k <= 3; k++) {
                    for (int a = -1; a <= 1; a++) {
                        libre.add(Plano.key(c.px + dx * k + ax * a, 0, c.pz + dz * k + az * a));
                    }
                }
            }
        }
        for (int[] q : new int[][] {{9, 9}, {32, 9}, {55, 9}, {55, 24}, {55, 39}, {32, 39}, {9, 39}, {9, 24}}) {
            caja(libre, q[0] - 1, q[1] - 1, q[0] + 1, q[1] + 1);
        }
        int[] lx = {5, 11, 17, 23, 29, 35, 41, 47, 53, 59}, lz = {5, 11, 17, 23, 29, 35, 41};
        java.util.function.BiConsumer<Integer, Integer> poner = (x, z) -> {
            long k = Plano.key(x, 0, z);
            if (x <= 0 || x >= X1 || z <= 0 || z >= Z1 || macizo.contains(k) || libre.contains(k)) {
                return;
            }
            for (int y = y0 + 1; y <= y0 + 4; y++) {
                p.set(x, y, z, muro);
            }
            pasillo.remove(k);
        };
        // las esquinas de la cuadrícula: columnas
        for (int x : lx) {
            for (int z : lz) {
                poner.accept(x, z);
            }
        }
        // los tramos de muro entre esquinas: la mitad de las veces, un pedazo que deja un hueco (de 1 a 3) en algún lado
        for (int i = 0; i + 1 < lx.length; i++) {
            for (int z : lz) {
                tramo(r, lx[i] + 1, lx[i + 1] - 1, x -> poner.accept(x, z));
            }
        }
        for (int j = 0; j + 1 < lz.length; j++) {
            for (int x : lx) {
                tramo(r, lz[j] + 1, lz[j + 1] - 1, z -> poner.accept(x, z));
            }
        }
        // las lámparas de tubo: en cuadrícula, casi todas prendidas (unas parpadean); todas zumban
        for (int x = 2; x < X1; x += 4) {
            for (int z = 2; z < Z1; z += 4) {
                if (pasillo.contains(Plano.key(x, 0, z)) && "air".equals(p.get(x, y0 + 4, z))) {
                    p.set(x, y0 + 4, z, C + "lampara_tubo[facing=north,encendida=true,falla=" + (r.nextInt(7) == 0) + "]");
                }
            }
        }
        // unas manchas de humedad en la alfombra y, en una pared, alguien que ya estuvo aquí
        for (int n = 0; n < 60; n++) {
            int x = 1 + r.nextInt(X1 - 1), z = 1 + r.nextInt(Z1 - 1);
            if (pasillo.contains(Plano.key(x, 0, z)) && !libre.contains(Plano.key(x, 0, z)) && "air".equals(p.get(x, y0 + 1, z))) {
                p.set(x, y0 + 1, z, C + "mancha[facing=" + NOMBRE[r.nextInt(4)] + "]");
            }
        }
    }

    /**
     * Un tramo de muro de {@code a} a {@code b}: casi siempre muro con un hueco de 1 o 2 (en una punta o en medio, como una puerta sin
     * puerta); a veces nada. Nunca cierra el paso.
     */
    private static void tramo(Random r, int a, int b, java.util.function.IntConsumer poner) {
        int largo = b - a + 1;
        int q = r.nextInt(100);
        if (q < 15) {
            return;
        }
        int hueco = Math.min(largo - 1, 1 + r.nextInt(2));
        int desde = q < 55 ? (r.nextBoolean() ? a : b - hueco + 1) : a + 1 + r.nextInt(Math.max(1, largo - hueco - 1));
        for (int i = a; i <= b; i++) {
            if (i < desde || i >= desde + hueco) {
                poner.accept(i);
            }
        }
    }

    /**
     * Un elevador descompuesto en el lugar de un cuarto: el marco de metal sin puertas, adentro el cubo oscuro con la cabina atorada abajo
     * (se ve su techo, con su rejilla, a medio bloque del piso), los cables colgando y un foco fundido. Arriba: "FUERA DE SERVICIO".
     */
    private static void elevadorRoto(Plano p, Cuarto c, int y0) {
        int d = c.dir, dx = DIR[d][0], dz = DIR[d][1];
        // hacia adentro y de lado (el hueco es de 2 de ancho: la casilla de la puerta y la de junto, dentro del cuarto)
        int ix = -dx, iz = -dz, ax = -dz, az = dx;
        if (!c.dentro(c.px + ix + ax, c.pz + iz + az)) {
            ax = -ax;
            az = -az;
        }
        String metal = C + "metal_negro";
        // el marco (en el muro) y el cubo (de 2 x 3 hacia adentro), forrado de metal
        for (int a = -1; a <= 2; a++) {
            for (int k = 0; k <= 4; k++) {
                int x = c.px + ax * a + ix * k, z = c.pz + az * a + iz * k;
                boolean hueco = a >= 0 && a <= 1 && k >= 1 && k <= 3;
                boolean arco = a >= 0 && a <= 1 && k == 0;
                for (int y = y0 + 1; y <= y0 + 4; y++) {
                    if (hueco || arco && y <= y0 + 2) {
                        p.set(x, y, z, "air");
                    } else {
                        p.set(x, y, z, metal);
                    }
                }
                if (hueco) {
                    // el techo de la cabina atorada: medio bloque arriba del piso
                    p.set(x, y0 + 1, z, C + "rejilla_piso[type=bottom]");
                }
            }
        }
        // los cables (cadenas del techo hasta medio cubo) y el foco fundido
        int bx = c.px + ix * 3, bz = c.pz + iz * 3;
        for (int y = y0 + 2; y <= y0 + 4; y++) {
            p.set(bx, y, bz, C + "cadena[axis=y]");
        }
        p.set(c.px + ax + ix * 2, y0 + 4, c.pz + az + iz * 2, C + "lampara_tubo[facing=north,encendida=false,falla=false]");
        // del lado del pasillo: el letrero
        p.texto(c.px + dx, y0 + 3, c.pz + dz, "placa", NOMBRE[d], 0xD04040, "FUERA DE", "SERVICIO");
        p.marca("hotel.roto." + piso(y0), c.px + dx, y0 + 1, c.pz + dz, YAW[d]);
    }

    /**
     * La cabina del elevador exprés (en el cuarto N4: x 29..35, z 1..6, con la puerta en el muro z 7): por dentro 4 x 4 (x 30..33, z 3..6)
     * y 3 de alto, de metal negro con cobre, piso de placa y rejilla, dos paneles de luz; en el fondo, un botón por cada OTRO piso exprés con
     * su número arriba; al frente, dos hojas corredizas (abiertas mientras no viaja). Afuera, arriba de la puerta: ELEVADOR EXPRÉS y los
     * pisos a los que va. Marcas: {@code hotel.expres.F} (adentro, mirando a la puerta), {@code .a}/{@code .b} (las hojas) y
     * {@code .boton.D} (el botón que lleva al piso D).
     */
    private static void expres(Plano p, Cuarto c, int y0, int f) {
        int ix0 = EXPRES_DENTRO[0], iz0 = EXPRES_DENTRO[1], ix1 = EXPRES_DENTRO[2], iz1 = EXPRES_DENTRO[3];
        for (int x = c.x0; x <= c.x1; x++) {
            for (int z = c.z0; z <= c.pz; z++) {
                boolean dentro = x >= ix0 && x <= ix1 && z >= iz0 && z <= iz1;
                p.set(x, y0, z, C + (dentro && (x + z) % 2 == 0 ? "rejilla_piso[type=double]" : "metal_placa"));
                for (int y = y0 + 1; y <= y0 + 4; y++) {
                    if (dentro && y <= y0 + 3) {
                        p.set(x, y, z, "air");
                    } else {
                        p.set(x, y, z, C + ((x + y + z) % 4 == 0 ? "cobre_viejo" : "metal_negro"));
                    }
                }
            }
        }
        // el techo: dos paneles de luz y su luz invisible
        for (int x : new int[] {31, 32}) {
            p.set(x, y0 + 4, 5, C + "panel_luz");
        }
        p.set(31, y0 + 3, 5, "light[level=12]");
        // la puerta: dos hojas corredizas en el muro (z 7), abiertas (el juego las cierra al viajar)
        int z = c.pz;
        p.set(32, y0 + 1, z, C + "puerta_ascensor[facing=north,half=lower,hinge=left,open=true]");
        p.set(32, y0 + 2, z, C + "puerta_ascensor[facing=north,half=upper,hinge=left,open=true]");
        p.set(31, y0 + 1, z, C + "puerta_ascensor[facing=north,half=lower,hinge=right,open=true]");
        p.set(31, y0 + 2, z, C + "puerta_ascensor[facing=north,half=upper,hinge=right,open=true]");
        p.set(31, y0, z, C + "metal_placa");
        p.set(32, y0, z, C + "metal_placa");
        p.marca("hotel.expres." + f + ".a", 32, y0 + 1, z, 0F);
        p.marca("hotel.expres." + f + ".b", 31, y0 + 1, z, 0F);
        // afuera, arriba de la puerta
        p.texto(31, y0 + 3, z + 1, "placa", "south", 0xD9A93A, "ELEVADOR", "EXPRÉS");
        p.texto(32, y0 + 3, z + 1, "placa", "south", 0xD9A93A, "1 · 5 · 10", "15 · 20");
        // adentro, en el fondo: un botón por cada otro piso exprés, con su número arriba
        int x = ix0;
        for (int d : EXPRES) {
            if (d == f) {
                continue;
            }
            p.set(x, y0 + 2, iz0, "minecraft:polished_blackstone_button[face=wall,facing=south,powered=false]");
            p.texto(x, y0 + 3, iz0, "placa", "south", 0xF2CE6B, "PISO", String.valueOf(d));
            p.marca("hotel.expres." + f + ".boton." + d, x, y0 + 2, iz0, 0F);
            x++;
        }
        p.marca("hotel.expres." + f, (ix0 + ix1) / 2, y0 + 1, (iz0 + iz1) / 2 + 1, 0F);
        ascensores++;
    }

    /**
     * Un tramo de pasillo derrumbado (el techo se vino abajo): escombro de dos bloques de alto (no se brinca) con losas y una viga encima.
     * El pasillo en anillo y la cruz dejan siempre otro camino.
     */
    private static void derrumbar(Plano p, int y0, Tema t, int[] d, Set<Long> pasillo, Random r) {
        String[] escombro = {C + "concreto", C + "ladrillo_oscuro", C + t.pared(), C + "concreto"};
        for (int x = d[0]; x <= d[2]; x++) {
            for (int z = d[1]; z <= d[3]; z++) {
                p.set(x, y0 + 1, z, escombro[r.nextInt(escombro.length)]);
                p.set(x, y0 + 2, z, escombro[r.nextInt(escombro.length)]);
                p.set(x, y0 + 3, z, r.nextBoolean() ? C + "losa_tablon[type=bottom]" : escombro[r.nextInt(escombro.length)]);
                pasillo.remove(Plano.key(x, 0, z));
            }
        }
        // las tablas sueltas al pie del derrumbe (de los dos lados)
        for (int x = d[0] - 1; x <= d[2] + 1; x++) {
            for (int z = d[1] - 1; z <= d[3] + 1; z++) {
                boolean dentro = x >= d[0] && x <= d[2] && z >= d[1] && z <= d[3];
                if (!dentro && pasillo.contains(Plano.key(x, 0, z)) && "air".equals(p.get(x, y0 + 1, z)) && r.nextBoolean()) {
                    p.set(x, y0 + 1, z, C + "papeles[facing=" + NOMBRE[r.nextInt(4)] + "]");
                }
            }
        }
    }

    private static int indice(String[] a, String s) {
        for (int i = 0; i < a.length; i++) {
            if (a[i].equals(s)) {
                return i;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------ un cuarto de hotel

    /** Un cuarto: se vacía, piso de su tema, puerta de madera, placa con el número afuera, su lámpara y sus muebles. */
    private static void cuarto(Plano p, Cuarto c, int y0, Tema t, Random r) {
        String suelo = C + switch (c.tipo) {
            case "bano", "spa" -> "azulejo";
            case "cocina" -> "azulejo_sucio";
            case "lavanderia", "bodega" -> "concreto_piso";
            case "enfermeria" -> "linoleo";
            case "inundado" -> "lodo";
            case "quemado" -> "tablon";
            default -> t.piso();
        };
        for (int x = c.x0; x <= c.x1; x++) {
            for (int z = c.z0; z <= c.z1; z++) {
                p.set(x, y0, z, suelo);
                for (int y = y0 + 1; y <= y0 + 4; y++) {
                    p.set(x, y, z, "air");
                }
            }
        }
        // la puerta (la nuestra, de madera con tableros, que gira despacio; la bisagra a un lado u otro según el cuarto) y la placa con el
        // número del lado del pasillo
        String mira = NOMBRE[c.dir];
        String bisagra = Math.floorMod(c.px * 7 + c.pz * 3, 2) == 0 ? "left" : "right";
        p.set(c.px, y0, c.pz, C + t.piso());
        p.set(c.px, y0 + 1, c.pz, C + "puerta_cuarto[facing=" + mira + ",half=lower,hinge=" + bisagra + ",open=false]");
        p.set(c.px, y0 + 2, c.pz, C + "puerta_cuarto[facing=" + mira + ",half=upper,hinge=" + bisagra + ",open=false]");
        int ax = c.px + DIR[c.dir][0], az = c.pz + DIR[c.dir][1];
        String texto = switch (c.tipo) {
            case "salon" -> "SALÓN";
            case "cocina" -> "COCINA";
            case "lavanderia" -> "LAVANDERÍA";
            case "oficina" -> "OFICINA";
            case "spa" -> "SPA";
            case "biblioteca" -> "BIBLIOTECA";
            case "enfermeria" -> "ENFERMERÍA";
            default -> String.valueOf(c.numero);
        };
        p.texto(ax, y0 + 3, az, "placa", mira, 0xF2CE6B, texto);
        p.marca("hotel.cuarto." + piso(y0) + "." + c.numero, ax, y0 + 1, az, YAW[c.dir]);
        cuartos++;
    }

    // ------------------------------------------------------------------ las llegadas

    /**
     * Un ascensor de llegada (idéntico por dentro a los de la sala): ocupa el lugar de un cuarto (lo demás queda macizo). Enfrente, del
     * otro lado del pasillo, la tubería colgada en la pared con "TÓMALA. TE VA A SERVIR." pintado en rojo arriba.
     */
    private static void llegada(Plano p, Cuarto c, int y0, int f, int k) {
        int[] in = c.adentro();
        // (Cabinas.individual: el marco mira hacia donde se camina al entrar: del pasillo hacia adentro)
        float yawEntrar = YAW[c.dir] + 180F;
        Cabinas.individual(p, "hotel_h" + k, Marco.deBloque(in[0], in[1], yawEntrar), y0, "PISO " + f);
        p.marca("hotel.cab." + k, in[0], y0 + 1, in[1], YAW[c.dir]);
        // la tubería: tres casillas enfrente de la puerta, en el muro del otro lado del pasillo
        int tx = c.px + DIR[c.dir][0] * 3, tz = c.pz + DIR[c.dir][1] * 3;
        String hacia = NOMBRE[opuesto(c.dir)];
        p.set(tx, y0 + 2, tz, C + "tubo_pared[facing=" + hacia + "]");
        p.marca("hotel.tubo." + k, tx, y0 + 2, tz, YAW[opuesto(c.dir)]);
        // pintado en rojo, grande (que se lea desde el ascensor), y una luz tenue encima de la tubería
        p.textoGrande(tx, y0 + 3, tz, "rayon", hacia, 0xD42222, 2.6F, "TÓMALA.", "TE VA A SERVIR.");
        int fx = tx + DIR[opuesto(c.dir)][0], fz = tz + DIR[opuesto(c.dir)][1];
        if (p.vacio(fx, y0 + 4, fz) || "air".equals(p.get(fx, y0 + 4, fz))) {
            p.set(fx, y0 + 4, fz, "light[level=9]");
        }
        ascensores++;
    }

    static int opuesto(int d) {
        return d == N ? S : d == S ? N : d == E ? O : E;
    }

    // ------------------------------------------------------------------ las puertas de servicio

    /**
     * Una puerta de servicio: el hueco con barrera (la hoja la dibuja la entidad de la puerta), la placa "SERVICIO 7A" (el juego la cambia
     * a "HABITACIÓN MUERTE" en las trampas), y detrás un clóset de 2 x 2 (para el hoyo del tobogán, la escopeta o trastes viejos). Lo demás
     * del cuarto queda macizo.
     */
    private static void servicio(Plano p, Cuarto c, int y0, int f, int n, Tema t) {
        int dentro = opuesto(c.dir);
        int dx = DIR[dentro][0], dz = DIR[dentro][1];
        // hacia qué lado del clóset: el que quede dentro del cuarto
        int lx = -dz, lz = dx;
        if (!c.dentro(c.px + dx + lx, c.pz + dz + lz)) {
            lx = -lx;
            lz = -lz;
        }
        List<int[]> cs = new ArrayList<>();
        for (int a = 1; a <= 2; a++) {
            for (int b = 0; b <= 1; b++) {
                cs.add(new int[] {c.px + dx * a + lx * b, c.pz + dz * a + lz * b});
            }
        }
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        for (int[] q : cs) {
            p.set(q[0], y0, q[1], C + "concreto_piso");
            for (int y = y0 + 1; y <= y0 + 4; y++) {
                p.set(q[0], y, q[1], "air");
            }
            minX = Math.min(minX, q[0]);
            minZ = Math.min(minZ, q[1]);
        }
        // el clóset por dentro: concreto y un foquito
        String nombre = "hotel.serv." + n;
        p.set(c.px, y0, c.pz, C + "concreto_piso");
        p.set(c.px, y0 + 1, c.pz, "minecraft:barrier");
        p.set(c.px, y0 + 2, c.pz, "minecraft:barrier");
        p.marca(nombre, c.px, y0 + 1, c.pz, YAW[dentro]);
        int ax = c.px + DIR[c.dir][0], az = c.pz + DIR[c.dir][1];
        p.texto(ax, y0 + 3, az, "placa", NOMBRE[c.dir], 0xD9A93A, "SERVICIO", Hotel.codigo(n));
        p.marca(nombre + ".placa", ax, y0 + 3, az, YAW[c.dir]);
        for (int i = 0; i < cs.size(); i++) {
            int[] q = cs.get(i);
            boolean oeste = q[0] == minX, norte = q[1] == minZ;
            float giro = norte ? (oeste ? 180F : 270F) : (oeste ? 90F : 0F);
            p.marca(nombre + ".k" + i, q[0], y0, q[1], giro);
        }
        p.marca(nombre + ".fondo", c.px + dx * 2, y0 + 1, c.pz + dz * 2, YAW[c.dir]);
        puertas++;
    }

    // ------------------------------------------------------------------ los cubos de escalera

    /**
     * El cubo A (x 12..13, z 12..21). Pisos impares: se entra por el pasillo norte (z 11), descanso en z 12..13 y seis escalones (z 14..19,
     * subiendo al sur) que terminan al ras del piso de arriba. Pisos pares: llega la escalera de abajo (su último escalón en z 19, en el
     * piso), descanso en z 20..21 y salida a la cruz (z 22). Lo que sobra del cubo queda macizo.
     */
    private static void cuboA(Plano p, int f, int y0, int c) {
        int x0 = ESCALERAS[c];
        cubo(p, f, y0, x0, x0 + 1, 12, 21, 11, 22, S, f % 2 == 1, f % 2 == 0, c);
    }

    /** El cubo B (x 51..52, z 27..36), al revés: sube en los pisos pares (se entra por el pasillo sur, z 37) y llega en los impares. */
    private static void cuboB(Plano p, int f, int y0, int c) {
        int x0 = ESCALERAS[c];
        cubo(p, f, y0, x0, x0 + 1, 36, 27, 37, 26, N, f % 2 == 0, f % 2 == 1 && f > 1, c);
    }

    /**
     * Un cubo de escalera. {@code za}: la orilla de la entrada de abajo; {@code zb}: la de la salida de arriba; {@code puertaA},
     * {@code puertaB}: el muro de cada una; {@code sube}: hacia dónde suben los escalones (S o N).
     */
    private static void cubo(Plano p, int f, int y0, int x0, int x1, int za, int zb, int puertaA, int puertaB, int sube, boolean parteDeAqui,
            boolean llegaAqui, int cual) {
        int s = sube == S ? 1 : -1;
        boolean subeAqui = parteDeAqui && f < PISOS;
        String esc = C + "escalera_metal[facing=" + NOMBRE[sube] + "]";
        if (subeAqui) {
            // la entrada (un arco de 2 de ancho), el descanso y los seis escalones
            for (int x = x0; x <= x1; x++) {
                p.set(x, y0, puertaA, C + "metal_placa");
                p.set(x, y0 + 1, puertaA, "air");
                p.set(x, y0 + 2, puertaA, "air");
                for (int d = 0; d <= 1; d++) {
                    int z = za + s * d;
                    p.set(x, y0, z, C + "metal_placa");
                    for (int y = y0 + 1; y <= y0 + 4; y++) {
                        p.set(x, y, z, "air");
                    }
                }
                for (int k = 0; k < 6; k++) {
                    int z = za + s * (2 + k);
                    int ye = y0 + 1 + k;
                    p.set(x, ye, z, esc);
                    // debajo de cada escalón, macizo (concreto); encima, aire hasta tres arriba (para pararse y brincar)
                    for (int y = y0 + 1; y < ye; y++) {
                        p.set(x, y, z, C + "concreto");
                    }
                    for (int y = ye + 1; y <= Math.min(ye + 3, y0 + ALTO + 4); y++) {
                        p.set(x, y, z, "air");
                    }
                }
            }
            // una luz en el techo del descanso y la placa de la escalera
            p.set(x0, y0 + 4, za, C + "lampara_jaula[facing=" + NOMBRE[sube] + ",encendida=true,falla=false]");
            p.texto(x0, y0 + 3, puertaA - s, "placa", NOMBRE[sube == S ? N : S], 0xE8E2D0, "ESCALERA", "SUBE ▲");
            // (el juego clava tablas en las que no tocan en cada partida y cambia su letrero)
            p.marca(marcaEscalera(f, cual, 'a'), x0, y0 + 1, puertaA, YAW[sube]);
            p.marca(marcaEscalera(f, cual, 'p'), x0, y0 + 3, puertaA - s, YAW[sube == S ? N : S]);
        }
        if (llegaAqui) {
            // el hoyo de la escalera que viene de abajo (sus escalones 1 a 5 están bajo este piso) ya lo abrió el piso de abajo; aquí: el
            // último escalón es parte del piso, el descanso y la salida
            for (int x = x0; x <= x1; x++) {
                for (int d = 0; d <= 1; d++) {
                    int z = zb - s * d;
                    p.set(x, y0, z, C + "metal_placa");
                    for (int y = y0 + 1; y <= y0 + 4; y++) {
                        p.set(x, y, z, "air");
                    }
                }
                p.set(x, y0, puertaB, C + "metal_placa");
                p.set(x, y0 + 1, puertaB, "air");
                p.set(x, y0 + 2, puertaB, "air");
                // encima del hoyo (escalones 3 a 6 de la escalera de abajo), aire: es el cubo; los dos primeros quedan bajo piso firme
                for (int k = 2; k < 6; k++) {
                    int z = za + s * (2 + k);
                    for (int y = y0 + 1; y <= y0 + 4; y++) {
                        p.set(x, y, z, "air");
                    }
                }
            }
            p.set(x0, y0 + 4, zb, C + "lampara_jaula[facing=" + NOMBRE[sube == S ? N : S] + ",encendida=true,falla=false]");
            p.texto(x0, y0 + 3, puertaB + s, "placa", NOMBRE[sube], 0xE8E2D0, "ESCALERA", "BAJA ▼");
            p.marca(marcaEscalera(f - 1, cual, 'b'), x0, y0 + 1, puertaB, YAW[sube == S ? N : S]);
            p.marca(marcaEscalera(f - 1, cual, 'q'), x0, y0 + 3, puertaB + s, YAW[sube]);
        }
    }

    // ------------------------------------------------------------------ el pasillo

    /**
     * Lo de los pasillos: una lámpara de techo cada 6 pasos por el centro, apliques en las paredes, cuadros viejos entre puertas y
     * telarañas en algunas esquinas de arriba. Nada estorba al caminar (todo va en el techo o en la pared, con su pared atrás).
     */
    private static void decorarPasillos(Plano p, int f, int y0, Tema t, Set<Long> pasillo, Random r, Planta pl) {
        String[] retratos = {"retrato_dama", "retrato_caballero", "retrato_nina"};
        if (pl == Planta.NIVEL_CERO) {
            // (sus lámparas y lo demás ya lo puso nivelCero)
            return;
        }
        for (long k : pasillo) {
            int x = Plano.kx(k), z = Plano.kz(k);
            boolean centroX = pasillo.contains(Plano.key(x - 1, 0, z)) && pasillo.contains(Plano.key(x + 1, 0, z));
            boolean centroZ = pasillo.contains(Plano.key(x, 0, z - 1)) && pasillo.contains(Plano.key(x, 0, z + 1));
            // la lámpara del techo: en el centro del pasillo, cada 6 (en los salones grandes, en cuadrícula)
            boolean lampara = pl == Planta.NORMAL ? centroX && centroZ && Math.floorMod(x + z, 6) == 0 : x % 6 == 3 && z % 6 == 3;
            if (lampara && "air".equals(p.get(x, y0 + 4, z))) {
                boolean falla = Math.floorMod(x * 13 + z * 7 + f, 11) == 0;
                p.set(x, y0 + 4, z, C + t.lampara() + (t.lampara().equals("farol") ? "" : "[facing=north,encendida=true,falla=" + falla + "]"));
            }
            // junto a una pared: apliques, cuadros y telarañas (en el almacén no: es bodega)
            for (int i = 0; i < 4 && pl != Planta.ALMACEN; i++) {
                int wx = x + DIR[i][0], wz = z + DIR[i][1];
                if (!pared(p, wx, y0 + 2, wz) || !pared(p, wx, y0 + 3, wz)) {
                    continue;
                }
                String mira = NOMBRE[opuesto(i)];
                if (cercaDeLetrero(p, x, y0, z)) {
                    // (nada junto a los letreros: un cuadro o un aplique al lado los tapaba)
                    break;
                }
                int h = Math.floorMod(x * 7 + z * 11 + f * 5, 97);
                if (h % 9 == 0 && "air".equals(p.get(x, y0 + 3, z)) && "air".equals(p.get(x, y0 + 2, z))) {
                    p.set(x, y0 + 3, z, C + "aplique[facing=" + mira + ",encendida=true,falla=" + (h % 4 == 0) + "]");
                } else if (h % 9 == 4 && "air".equals(p.get(x, y0 + 2, z)) && "air".equals(p.get(x, y0 + 3, z))) {
                    p.set(x, y0 + 2, z, C + retratos[h % 3] + "[facing=" + mira + "]");
                } else if (h % 29 == 3 && "air".equals(p.get(x, y0 + 4, z))) {
                    p.set(x, y0 + 4, z, C + "telarana");
                }
                break;
            }
        }
    }

    /** ¿Hay un letrero (placa, pintado), una tubería o una puerta de servicio a dos casillas o menos, a la altura de la vista? */
    static boolean cercaDeLetrero(Plano p, int x, int y0, int z) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int y = y0 + 1; y <= y0 + 4; y++) {
                    String s = p.get(x + dx, y, z + dz);
                    if (s != null && (s.startsWith(C + "placa") || s.startsWith(C + "rayon") || s.startsWith(C + "tubo_pared")
                            || s.equals("minecraft:barrier"))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** ¿Es una pared firme (un bloque lleno, no aire ni puerta ni mueble)? */
    static boolean pared(Plano p, int x, int y, int z) {
        String s = p.get(x, y, z);
        if (s == null || s.equals("air") || s.equals(APARTADO) || s.contains("door") || s.contains("puerta") || s.contains("barrier")
                || s.startsWith("light")) {
            return false;
        }
        String id = s.contains("[") ? s.substring(0, s.indexOf('[')) : s;
        String n = id.substring(id.indexOf(':') + 1);
        String m = Revisor.MONTAJE.get(n);
        return id.startsWith(C) ? (m == null || m.equals("cubo")) && !n.equals("pantalla") : !id.contains("stairs") && !id.contains("slab");
    }

    // ------------------------------------------------------------------ lo del juego

    private static void juego(Plano p, int f, int y0, Tema t, List<Cuarto> cs, Set<Long> pasillo, Random r, int[] cont) {
        // las pistas: tres por piso en paredes de pasillo y una dentro de un cuarto. Cada una en un tramo de pared liso y libre (el letrero
        // mide casi dos bloques de ancho: un cuadro, un aplique u otro letrero al lado lo tapaban) y lejos de las otras del mismo piso
        List<int[]> puestas = new ArrayList<>();
        List<long[]> paredes = new ArrayList<>();
        for (long k : pasillo) {
            int x = Plano.kx(k), z = Plano.kz(k);
            if (cercaDePuerta(p, x, y0, z)) {
                continue;
            }
            for (int i = 0; i < 4; i++) {
                if (paredLibre(p, x, y0, z, i, 2, null)) {
                    paredes.add(new long[] {x, z, i});
                    break;
                }
            }
        }
        java.util.Collections.shuffle(paredes, r);
        for (long[] w : paredes) {
            if (puestas.size() >= 3) {
                break;
            }
            if (lejos(puestas, (int) w[0], (int) w[1], 9)) {
                p.marca("hotel.nota." + cont[NOTA]++, (int) w[0], y0 + 1, (int) w[1], YAW[opuesto((int) w[2])]);
                puestas.add(new int[] {(int) w[0], (int) w[1]});
                notas++;
            }
        }
        // la del cuarto: se aparta su tramo de pared (con bloques vacíos de estructura) para que los muebles no se pongan enfrente; al
        // terminar de amueblar se vuelven aire
        List<Cuarto> barajados = new ArrayList<>(cs);
        java.util.Collections.shuffle(barajados, r);
        cuarto:
        for (Cuarto c : barajados) {
            for (int intento = 0; intento < 40; intento++) {
                int x = c.x0 + r.nextInt(c.x1 - c.x0 + 1), z = c.z0 + r.nextInt(c.z1 - c.z0 + 1);
                if (cercaDePuerta(p, x, y0, z) || !lejos(puestas, x, z, 9)) {
                    continue;
                }
                for (int i = 0; i < 4; i++) {
                    if (paredLibre(p, x, y0, z, i, 1, c)) {
                        int ax = -DIR[i][1], az = DIR[i][0];
                        for (int t2 = -1; t2 <= 1; t2++) {
                            for (int y = y0 + 1; y <= y0 + 3; y++) {
                                p.set(x + ax * t2, y, z + az * t2, APARTADO);
                            }
                        }
                        p.marca("hotel.nota." + cont[NOTA]++, x, y0 + 1, z, YAW[opuesto(i)]);
                        notas++;
                        break cuarto;
                    }
                }
            }
        }
        // el candelabro que se cae y las tablas con clavos: en el pasillo (no frente a puertas ni escaleras)
        List<long[]> centro = new ArrayList<>();
        for (long k : pasillo) {
            int x = Plano.kx(k), z = Plano.kz(k);
            if (pasillo.contains(Plano.key(x - 1, 0, z)) && pasillo.contains(Plano.key(x + 1, 0, z)) && pasillo.contains(Plano.key(x, 0, z - 1))
                    && pasillo.contains(Plano.key(x, 0, z + 1)) && !cercaDePuerta(p, x, y0, z) && "air".equals(p.get(x, y0 + 1, z))
                    && "air".equals(p.get(x, y0 + 4, z))) {
                centro.add(new long[] {x, z});
            }
        }
        java.util.Collections.shuffle(centro, r);
        int ci = 0;
        if (ci < centro.size()) {
            long[] q = centro.get(ci++);
            p.set((int) q[0], y0 + 4, (int) q[1], C + "arana");
            p.marca("hotel.cand." + cont[CAND]++, (int) q[0], y0 + 1, (int) q[1], 0F);
        }
        for (int i = 0; i < 2 && ci < centro.size(); i++) {
            long[] q = centro.get(ci++);
            p.set((int) q[0], y0 + 1, (int) q[1], C + "puas[facing=" + NOMBRE[r.nextInt(4)] + "]");
            p.marca("hotel.pua." + cont[PUA]++, (int) q[0], y0 + 1, (int) q[1], 0F);
        }
        // charcos con electricidad: en los pisos con agua (lavandería, spa, inundado, cocinas)
        if (t.nombre().equals("Inundado") || t.nombre().equals("Lavandería") || t.nombre().equals("Spa") || t.nombre().equals("Cocinas")) {
            for (int i = 0; i < 2 && ci < centro.size(); i++) {
                long[] q = centro.get(ci++);
                p.set((int) q[0], y0 + 1, (int) q[1], C + "charco[facing=north]");
                p.marca("hotel.charco." + cont[CHARCO]++, (int) q[0], y0 + 1, (int) q[1], 0F);
            }
        }
        // las trampas nuevas (30-nov-2026, Axelis: "que quiten un poco de vida; que dé tiempo de irte para atrás, pero no hacia adelante"):
        // en los pisos nones un tramo de techo agrietado que se viene abajo; en los pares, una tubería del techo que revienta con vapor.
        // Cada una en un tramo derecho de pasillo de 4 de largo por 3 de ancho (lejos de puertas): al pisarlo se avisa (crujido o
        // silbido) y casi enseguida cae; quien acaba de entrar alcanza a salir para atrás, pero no a cruzarlo
        int[] zt = tramoTrampa(p, y0, pasillo, r);
        if (zt != null) {
            boolean techo = f % 2 == 1 && planta(f) != Planta.NIVEL_CERO;
            String k = techo ? "hotel.techo." + cont[TECHO]++ : "hotel.vapor." + cont[VAPOR]++;
            p.marca(k, zt[0], y0 + 1, zt[1], 0F);
            p.marca(k + ".b", zt[2], y0 + 1, zt[3], 0F);
            boolean largoX = zt[2] - zt[0] == 3;
            if (techo) {
                for (int x = zt[0]; x <= zt[2]; x++) {
                    for (int z = zt[1]; z <= zt[3]; z++) {
                        p.set(x, y0 + 5, z, C + "techo_grieta");
                    }
                }
            } else {
                tuberia(p, y0, zt, true, r);
            }
        }
        // (2-dic, Axelis) tuberías señuelo en otros tramos (en todos los pisos): iguales a la de la trampa, pero con la llave entera. La
        // de la trampa se distingue solo de cerca: su llave está rota y gotea (con su propio azar: no cambia el resto del piso)
        Random rs = new Random(f * 7919L + 13);
        for (int n = 0, senuelos = 0; n < 12 && senuelos < 2; n++) {
            int[] q = tramoTrampa(p, y0, pasillo, rs);
            if (q == null) {
                break;
            }
            if (zt != null && Math.abs(q[0] - zt[0]) + Math.abs(q[1] - zt[1]) < 10) {
                continue;
            }
            tuberia(p, y0, q, false, rs);
            senuelos++;
        }
        // un nido de ratas en un cuarto y un botiquín en la pared de otro
        if (!cs.isEmpty()) {
            Cuarto c = cs.get(r.nextInt(cs.size()));
            int[] q = libreJuntoAPared(p, c, y0, r);
            if (q != null) {
                p.set(q[0], y0 + 1, q[1], C + "papeles[facing=" + NOMBRE[r.nextInt(4)] + "]");
                p.marca("hotel.rata." + cont[RATA]++, q[0], y0 + 1, q[1], 0F);
            }
            Cuarto b = cs.get(r.nextInt(cs.size()));
            for (int intento = 0; intento < 30; intento++) {
                int x = b.x0 + r.nextInt(b.x1 - b.x0 + 1), z = b.z0 + r.nextInt(b.z1 - b.z0 + 1);
                for (int i = 0; i < 4; i++) {
                    if (pared(p, x + DIR[i][0], y0 + 2, z + DIR[i][1]) && "air".equals(p.get(x, y0 + 2, z)) && "air".equals(p.get(x, y0 + 1, z))
                            && !cercaDePuerta(p, x, y0, z)) {
                        p.set(x, y0 + 2, z, C + "botiquin[facing=" + NOMBRE[opuesto(i)] + "]");
                        p.marca("hotel.bot." + cont[BOT]++, x, y0 + 2, z, 0F);
                        intento = 99;
                        break;
                    }
                }
            }
        }
    }

    /**
     * Un tramo para una trampa: 4 de largo por 3 de ancho (en x o en z), todo pasillo, sin nada a la altura del cuerpo, lejos de puertas,
     * escaleras y ascensores, y con el techo de yeso de siempre arriba. Devuelve {x0, z0, x1, z1} o null.
     */
    /**
     * Una tubería pegada al techo por el centro de un tramo (y un bloque más a cada lado), con su abrazadera; {@code trampa}: la de la
     * llave rota que gotea (en el tramo que revienta); si no, un señuelo con la llave entera (o sin llave).
     */
    private static void tuberia(Plano p, int y0, int[] zt, boolean trampa, Random r) {
        boolean largoX = zt[2] - zt[0] == 3;
        int cx = (zt[0] + zt[2]) / 2, cz = (zt[1] + zt[3]) / 2;
        int llave = trampa ? r.nextInt(4) : r.nextInt(3) == 0 ? -9 : r.nextInt(6) - 1;
        for (int i = -1; i <= 4; i++) {
            int x = largoX ? zt[0] + i : cx, z = largoX ? cz : zt[1] + i;
            String b = p.get(x, y0 + 4, z);
            if (b == null || b.equals("air") || b.startsWith("light")) {
                String id = i != llave ? "tubo_techo" : trampa ? "tubo_techo_rota" : "tubo_techo_llave";
                p.set(x, y0 + 4, z, C + id + "[facing=" + (largoX ? "north" : "east") + "]");
            }
        }
    }

    private static int[] tramoTrampa(Plano p, int y0, Set<Long> pasillo, Random r) {
        List<int[]> ops = new ArrayList<>();
        for (long k : pasillo) {
            int x0 = Plano.kx(k), z0 = Plano.kz(k);
            for (boolean largoX : new boolean[] {true, false}) {
                int x1 = x0 + (largoX ? 3 : 2), z1 = z0 + (largoX ? 2 : 3);
                boolean ok = true;
                for (int x = x0; x <= x1 && ok; x++) {
                    for (int z = z0; z <= z1 && ok; z++) {
                        ok = pasillo.contains(Plano.key(x, 0, z)) && !cercaDePuerta(p, x, y0, z) && "air".equals(p.get(x, y0 + 1, z))
                                && "air".equals(p.get(x, y0 + 2, z)) && "techo_yeso".equals(idCorto(p.get(x, y0 + 5, z)));
                    }
                }
                if (ok) {
                    ops.add(new int[] {x0, z0, x1, z1});
                }
            }
        }
        return ops.isEmpty() ? null : ops.get(r.nextInt(ops.size()));
    }

    private static String idCorto(String b) {
        if (b == null) {
            return "";
        }
        int i = b.indexOf('[');
        return (i >= 0 ? b.substring(0, i) : b).replace(C, "");
    }

    /** Lo que aparta un lugar mientras se amueblan los cuartos (al final se vuelve aire). */
    static final String APARTADO = "minecraft:structure_void";

    /**
     * ¿Cabe un letrero de pista en la casilla (x, z) contra la pared de la dirección {@code i}? La pared, firme y lisa en {@code ancho}
     * casillas a cada lado, y enfrente nada (ni cuadros, ni apliques, ni otros letreros, ni tuberías) de la altura del pie a la de arriba de
     * la cabeza. {@code dentro}: si no es null, todo el tramo debe quedar dentro de ese cuarto.
     */
    static boolean paredLibre(Plano p, int x, int y0, int z, int i, int ancho, Cuarto dentro) {
        int ax = -DIR[i][1], az = DIR[i][0];
        for (int t = -ancho; t <= ancho; t++) {
            int cx = x + ax * t, cz = z + az * t;
            if (dentro != null && !dentro.dentro(cx, cz)) {
                return false;
            }
            for (int y = y0 + 1; y <= y0 + 3; y++) {
                if (!"air".equals(p.get(cx, y, cz))) {
                    return false;
                }
            }
            if (!pared(p, cx + DIR[i][0], y0 + 1, cz + DIR[i][1]) || !pared(p, cx + DIR[i][0], y0 + 2, cz + DIR[i][1])
                    || !pared(p, cx + DIR[i][0], y0 + 3, cz + DIR[i][1])) {
                return false;
            }
        }
        return true;
    }

    /** ¿Queda a {@code d} casillas o más de todas las ya puestas? */
    static boolean lejos(List<int[]> puestas, int x, int z, int d) {
        for (int[] q : puestas) {
            if ((q[0] - x) * (q[0] - x) + (q[1] - z) * (q[1] - z) < d * d) {
                return false;
            }
        }
        return true;
    }

    /** ¿Hay una puerta (o el arco de una escalera, o un ascensor) a dos pasos o menos? */
    static boolean cercaDePuerta(Plano p, int x, int y0, int z) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                String s = p.get(x + dx, y0 + 1, z + dz);
                if (s != null && (s.contains("door") || s.contains("puerta") || s.contains("barrier"))) {
                    return true;
                }
                String b = p.get(x + dx, y0, z + dz);
                if (b != null && b.contains("metal_placa")) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Una casilla libre del cuarto junto a una pared (no frente a la puerta). */
    static int[] libreJuntoAPared(Plano p, Cuarto c, int y0, Random r) {
        for (int intento = 0; intento < 40; intento++) {
            int x = c.x0 + r.nextInt(c.x1 - c.x0 + 1), z = c.z0 + r.nextInt(c.z1 - c.z0 + 1);
            if (!"air".equals(p.get(x, y0 + 1, z)) || !"air".equals(p.get(x, y0 + 2, z)) || cercaDePuerta(p, x, y0, z)) {
                continue;
            }
            for (int[] d : DIR) {
                if (pared(p, x + d[0], y0 + 2, z + d[1])) {
                    return new int[] {x, z};
                }
            }
        }
        return null;
    }
}
