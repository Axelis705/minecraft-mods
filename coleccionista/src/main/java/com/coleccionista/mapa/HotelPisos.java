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
            new Tema("Enfermería", "azulejo", "azulejo_remate", "linoleo", "linoleo", "azulejo_remate", "lampara_tubo",
                    new String[] {"enfermeria", "enfermeria", "bano"}),
            new Tema("Suites", "papel_dorado", "madera_pulida", "marmol_crema", "tapete_rojo", "marco_dorado", "plafon",
                    new String[] {"suite", "suite", "habitacion"}),
            new Tema("Habitaciones viejas", "papel_tapiz", "panel_madera", "parquet", "tapete_rojo", "tapete_orilla", "plafon",
                    new String[] {"habitacion", "habitacion", "maletas"}),
            new Tema("Juguetería", "papel_rosa", "madera_pulida", "parquet", "tapete_rojo", "tapete_orilla", "plafon",
                    new String[] {"juguetes", "juguetes", "habitacion"}),
            new Tema("Bodegas", "concreto", "concreto", "concreto_piso", "concreto_piso", "concreto", "lampara_tubo",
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
        // los cuatro cuadros de adentro (filas de cuartos espalda con espalda)
        l.add(new Cuarto("NOa", 15, 12, 21, 15, 18, 11, N));
        l.add(new Cuarto("NOb", 23, 12, 29, 15, 26, 11, N));
        l.add(new Cuarto("NOc", 15, 17, 21, 21, 18, 22, S));
        l.add(new Cuarto("NOd", 23, 17, 29, 21, 26, 22, S));
        int[][] ne = {{35, 40, 37}, {42, 46, 44}, {48, 52, 50}};
        for (int i = 0; i < 3; i++) {
            l.add(new Cuarto("NE" + (char) ('a' + i), ne[i][0], 12, ne[i][1], 15, ne[i][2], 11, N));
            l.add(new Cuarto("NE" + (char) ('d' + i), ne[i][0], 17, ne[i][1], 21, ne[i][2], 22, S));
        }
        int[][] so = {{12, 16, 14}, {18, 23, 20}, {25, 29, 27}};
        for (int i = 0; i < 3; i++) {
            l.add(new Cuarto("SO" + (char) ('a' + i), so[i][0], 27, so[i][1], 31, so[i][2], 26, N));
            l.add(new Cuarto("SO" + (char) ('d' + i), so[i][0], 33, so[i][1], 36, so[i][2], 37, S));
        }
        l.add(new Cuarto("SEa", 35, 27, 41, 31, 38, 26, N));
        l.add(new Cuarto("SEb", 43, 27, 49, 31, 46, 26, N));
        l.add(new Cuarto("SEc", 35, 33, 41, 36, 38, 37, S));
        l.add(new Cuarto("SEd", 43, 33, 49, 36, 46, 37, S));
        return l;
    }

    /** Los cuartos que en ese piso son ascensor de llegada (dos por piso, en lugares distintos en pisos pares e impares). */
    static String[] llegadas(int piso) {
        return piso % 2 == 1 ? new String[] {"O2", "E4"} : new String[] {"N5", "S3"};
    }

    /** Los cuartos que en ese piso son puerta de servicio: A y B. */
    static String[] servicios(int piso) {
        return piso % 2 == 1 ? new String[] {"NEc", "SOd"} : new String[] {"NEf", "SOa"};
    }

    // ------------------------------------------------------------------ construir

    /** Lo que se guarda de cada piso entre una vuelta y otra. */
    private record Hecho(int f, Tema t, Set<Long> pasillo, List<Cuarto> normales, Random r) {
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
            cuboA(p, f, y0(f));
            cuboB(p, f, y0(f));
        }
        for (Hecho h : hechos) {
            decorarPasillos(p, h.f(), y0(h.f()), h.t(), h.pasillo(), h.r());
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
            alumbrar(p, y0(h.f()), h.pasillo(), h.normales());
        }
        return p;
    }

    /**
     * Luz invisible: en el pasillo, cada 4 casillas por el centro (nivel 10, como el hotel de antes); en cada cuarto, una en medio (9).
     * Solo en casillas de aire, a la altura de la cabeza o más arriba: no estorba al caminar ni tapa nada.
     */
    private static void alumbrar(Plano p, int y0, Set<Long> pasillo, List<Cuarto> cuartos) {
        for (long k : pasillo) {
            int x = Plano.kx(k), z = Plano.kz(k);
            boolean centroX = pasillo.contains(Plano.key(x - 1, 0, z)) && pasillo.contains(Plano.key(x + 1, 0, z));
            boolean centroZ = pasillo.contains(Plano.key(x, 0, z - 1)) && pasillo.contains(Plano.key(x, 0, z + 1));
            if ((centroX || centroZ) && Math.floorMod(x + z, 4) == 2 && p.vacio(x, y0 + 3, z)) {
                p.set(x, y0 + 3, z, "light[level=10]");
            }
        }
        // los cubos de escalera: luz en los dos descansos de cada cubo
        for (int[] q : new int[][] {{12, 13}, {13, 20}, {51, 28}, {52, 35}}) {
            for (int y = y0 + 3; y >= y0 + 2; y--) {
                if (p.vacio(q[0], y, q[1])) {
                    p.set(q[0], y, q[1], "light[level=11]");
                    break;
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
    private static final int RATA = 0, PUA = 1, CAND = 2, CHARCO = 3, NOTA = 4, BOT = 5;

    private static Hecho obra(Plano p, int f, Random r) {
        int y0 = y0(f);
        Tema t = tema(f);
        String pared = C + t.pared(), zocalo = C + t.zocalo();
        // 1) macizo: el piso, los muros y el techo; después se le saca todo lo hueco
        p.caja(0, y0, 0, X1, y0, Z1, C + t.piso());
        for (int y = y0 + 1; y <= y0 + 4; y++) {
            String b = y == y0 + 1 ? zocalo : pared;
            p.caja(0, y, 0, X1, y, Z1, b);
        }
        p.caja(0, y0 + 5, 0, X1, y0 + 5, Z1, C + "techo_yeso");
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
            } else {
                c.tipo = t.tipos()[tipoI++ % t.tipos().length];
                c.numero = f * 100 + ++numero;
                cuarto(p, c, y0, t, r);
                normales.add(c);
            }
        }
        return new Hecho(f, t, pasillo, normales, r);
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
    private static void cuboA(Plano p, int f, int y0) {
        cubo(p, f, y0, 12, 13, 12, 21, 11, 22, S, f % 2 == 1, f % 2 == 0);
    }

    /** El cubo B (x 51..52, z 27..36), al revés: sube en los pisos pares (se entra por el pasillo sur, z 37) y llega en los impares. */
    private static void cuboB(Plano p, int f, int y0) {
        cubo(p, f, y0, 51, 52, 36, 27, 37, 26, N, f % 2 == 0, f % 2 == 1 && f > 1);
    }

    /**
     * Un cubo de escalera. {@code za}: la orilla de la entrada de abajo; {@code zb}: la de la salida de arriba; {@code puertaA},
     * {@code puertaB}: el muro de cada una; {@code sube}: hacia dónde suben los escalones (S o N).
     */
    private static void cubo(Plano p, int f, int y0, int x0, int x1, int za, int zb, int puertaA, int puertaB, int sube, boolean parteDeAqui,
            boolean llegaAqui) {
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
        }
    }

    // ------------------------------------------------------------------ el pasillo

    /**
     * Lo de los pasillos: una lámpara de techo cada 6 pasos por el centro, apliques en las paredes, cuadros viejos entre puertas y
     * telarañas en algunas esquinas de arriba. Nada estorba al caminar (todo va en el techo o en la pared, con su pared atrás).
     */
    private static void decorarPasillos(Plano p, int f, int y0, Tema t, Set<Long> pasillo, Random r) {
        String[] retratos = {"retrato_dama", "retrato_caballero", "retrato_nina"};
        for (long k : pasillo) {
            int x = Plano.kx(k), z = Plano.kz(k);
            boolean centroX = pasillo.contains(Plano.key(x - 1, 0, z)) && pasillo.contains(Plano.key(x + 1, 0, z));
            boolean centroZ = pasillo.contains(Plano.key(x, 0, z - 1)) && pasillo.contains(Plano.key(x, 0, z + 1));
            // la lámpara del techo: en el centro del pasillo, cada 6
            if (centroX && centroZ && Math.floorMod(x + z, 6) == 0 && "air".equals(p.get(x, y0 + 4, z))) {
                boolean falla = Math.floorMod(x * 13 + z * 7 + f, 11) == 0;
                p.set(x, y0 + 4, z, C + t.lampara() + (t.lampara().equals("farol") ? "" : "[facing=north,encendida=true,falla=" + falla + "]"));
            }
            // junto a una pared: apliques, cuadros y telarañas
            for (int i = 0; i < 4; i++) {
                int wx = x + DIR[i][0], wz = z + DIR[i][1];
                if (!pared(p, wx, y0 + 2, wz) || !pared(p, wx, y0 + 3, wz)) {
                    continue;
                }
                String mira = NOMBRE[opuesto(i)];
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
