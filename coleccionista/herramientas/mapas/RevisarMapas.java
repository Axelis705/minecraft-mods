package com.coleccionista.mapa;

import java.io.File;
import java.nio.file.Path;
import java.util.Map;

/**
 * Revisa los mapas del evento sin Minecraft ({@link Revisor}) y saca sus vistas ({@link Vista}) en una carpeta. Uso:
 * <pre>
 *   java -cp ... com.coleccionista.mapa.RevisarMapas &lt;carpeta de salida&gt; [mansion|...] [--estricto]
 * </pre>
 * Con {@code --estricto} termina con error si hay cuartos inaccesibles o escondites a los que no se llega (para la prueba de tests/run.sh).
 */
public final class RevisarMapas {
    private RevisarMapas() {
    }

    /** Dónde está cada sala en el mundo (x de su zona, como en Complejo) y cómo se construye. */
    private static Plano sala(String id) {
        return switch (id) {
            case "mansion" -> Mansion.crear(1234L);
            case "caja" -> CajaMusica.crear(1234L);
            case "sorpresa" -> SalaSorpresa.crear(1234L);
            case "te" -> SalaTe.crear(1234L);
            case "piano" -> SalaPiano.crear(1234L);
            case "veintiuno" -> SalaVeintiuno.crear(1234L);
            default -> throw new IllegalArgumentException(id);
        };
    }

    private static int dx(String id) {
        return switch (id) {
            case "mansion" -> 720;
            case "caja" -> 790;
            case "sorpresa" -> 870;
            // (30-nov-2026: el piano antes que el té, como en Complejo)
            case "piano" -> 950;
            case "te" -> 1030;
            case "veintiuno" -> 1110;
            default -> throw new IllegalArgumentException(id);
        };
    }

    /** El pasillo de servicio de cada sala (al que se llega por la puerta de atrás). */
    private static String pasillo(String id) {
        return switch (id) {
            case "caja" -> "pas_caj";
            case "sorpresa" -> "pas_sor";
            case "te" -> "pas_te";
            case "piano" -> "pas_piano";
            case "veintiuno" -> "pas_veintiuno";
            default -> "pas_man";
        };
    }

    /** Dónde están todos al terminar cada sala (de ahí tienen que poder caminar a la salida). */
    private static String[] alTerminar(String id) {
        return switch (id) {
            case "mansion" -> new String[] {"man.entrada"};
            case "caja" -> new String[] {"caja.centro"};
            case "sorpresa" -> new String[] {"sor.centro"};
            case "te" -> new String[] {"te.centro"};
            case "piano" -> new String[] {"piano.entrada", "piano.anillo."};
            default -> new String[] {};
        };
    }

    /**
     * Las marcas que no son un lugar para pararse (el centro de una mesa, la pista de un piano): basta con que se llegue a alguna casilla a
     * {@code radio} o menos (y de una altura parecida). Devuelve cuántas quedan lejos.
     */
    private static int cerca(Revisor r, Plano p, String prefijo, int radio) {
        return cerca(r, p, prefijo, radio, 1);
    }

    /** Lo mismo, pero también vale pararse hasta {@code abajo} bloques más abajo (una tele en una repisa alta). */
    private static int cerca(Revisor r, Plano p, String prefijo, int radio, int abajo) {
        int lejos = 0;
        for (Map.Entry<String, Plano.Marca> e : p.marcas.entrySet()) {
            if (!e.getKey().startsWith(prefijo)) {
                continue;
            }
            Plano.Marca m = e.getValue();
            boolean hay = false;
            for (int x = m.x() - radio; x <= m.x() + radio && !hay; x++) {
                for (int z = m.z() - radio; z <= m.z() + radio && !hay; z++) {
                    for (int y = m.y() - abajo; y <= m.y() + 2 && !hay; y++) {
                        hay = r.alcanzado.contains(Plano.key(x, y, z));
                    }
                }
            }
            if (!hay) {
                lejos++;
                System.out.println("  lejos: no se llega cerca de " + e.getKey() + " (" + m.x() + ", " + m.y() + ", " + m.z() + ")");
            }
        }
        return lejos;
    }

    /** Copia un plano (bloques y marcas) corrido {@code ox} en x. */
    private static void copiar(Plano de, Plano a, int ox) {
        for (Map.Entry<Long, String> e : de.m.entrySet()) {
            long k = e.getKey();
            a.set(Plano.kx(k) + ox, Plano.ky(k), Plano.kz(k), e.getValue());
        }
        for (Map.Entry<String, Plano.Marca> e : de.marcas.entrySet()) {
            Plano.Marca m = e.getValue();
            a.marca(e.getKey(), m.x() + ox, m.y(), m.z(), m.yaw());
        }
    }

    /**
     * Los caminos hacia adelante: para cada capítulo, la sala que se deja, su pasillo y la que sigue, juntas como en el mundo; desde donde
     * terminan todos se tiene que llegar a la salida, recorrer el pasillo y entrar al de servicio de la siguiente.
     */
    private static int caminos(File out, Map<String, Revisor.Forma> deco, Path tex) throws Exception {
        int fallas = 0;
        for (String[] ps : Pasos.PASOS) {
            String hacia = ps[0], de = ps[1];
            int dxp = Integer.parseInt(ps[2]);
            Plano p = new Plano(1L);
            Plano pa = sala(de), pb = sala(hacia), pp = Pasos.crear(1L, hacia);
            // en el mundo: primero las salas y luego el pasillo (que se vuelve a construir después de ellas)
            copiar(pa, p, 0);
            copiar(pb, p, dx(hacia) - dx(de));
            copiar(pp, p, dxp - dx(de));
            // un vehículo (tren, elevador): se sube en una cabina y se baja de la otra; para caminar el mapa, el muro de en medio se abre
            for (Map.Entry<String, Plano.Marca> e : new java.util.ArrayList<>(p.marcas.entrySet())) {
                if (e.getKey().startsWith("trans.") && e.getKey().endsWith(".hueco")) {
                    Plano.Marca h = e.getValue();
                    for (int y = h.y(); y <= h.y() + 1; y++) {
                        p.set(h.x(), y, h.z(), "air");
                    }
                }
            }
            Plano.Marca ini = p.marcas.get("paso_" + hacia + ".inicio");
            Revisor r = new Revisor(p, deco).caminar(ini.x(), ini.y(), ini.z());
            r.marcas("paso_" + hacia + ".").marcas("salida." + de + ".").marcas(pasillo(hacia) + ".centro").marcas(pasillo(hacia) + ".entrada.");
            int lejos = 0;
            for (String m : alTerminar(de)) {
                lejos += cerca(r, p, m, 3);
            }
            int x0 = dxp - dx(de) - 12, x1 = dxp - dx(de) + pp.x1 + 12;
            // los escalones raros solo en el pasillo (en las salas hay mesitas y losas de adorno)
            r.pisos(dxp - dx(de) - 1, pp.z0 - 1, dxp - dx(de) + pp.x1 + 1, pp.z1 + 1, 0, 6);
            System.out.print(r.informe("Hacia " + hacia + " (desde " + de + ")", 8));
            int f = (int) (r.cuantos("no se llega") + r.cuantos("no cabe nadie")) + lejos;
            fallas += f;
            System.out.println("CAMINO " + de + " -> " + hacia + (f == 0 ? " OK" : " FALLA " + f));
            Vista v = new Vista(p, r, tex);
            v.iso(new File(out, "camino_" + hacia + ".png"), 4, 0, new int[] {x0, pp.z0 - 6, x1, pp.z1 + 6}, 14,
                    "Camino: " + de + " → " + hacia);
        }
        fallas += desenlace(out, deco, tex);
        return fallas;
    }

    /** El desenlace: de la mesa de juego, por la puerta del este, todo el pasillo de la salida hasta la luz. */
    private static int desenlace(File out, Map<String, Revisor.Forma> deco, Path tex) throws Exception {
        Plano p = new Plano(1L);
        copiar(sala("veintiuno"), p, 0);
        copiar(SalidaFinal.crear(1234L), p, 50);
        Plano.Marca ini = p.marcas.get("v21.entrada");
        Revisor r = new Revisor(p, deco).caminar(ini.x(), ini.y(), ini.z());
        r.marcas("salida.veintiuno.").marcas("sf.");
        r.pisos(50, 13, 50 + SalidaFinal.LARGO, 30, 0, 12);
        System.out.print(r.informe("El desenlace (de la mesa a la luz)", 8));
        int f = (int) (r.cuantos("no se llega") + r.cuantos("no cabe nadie"));
        System.out.println("CAMINO veintiuno -> luz" + (f == 0 ? " OK" : " FALLA " + f));
        Vista v = new Vista(p, r, tex);
        v.iso(new File(out, "camino_desenlace.png"), 6, 0, new int[] {36, 4, 50 + SalidaFinal.LARGO + 2, 38}, 9, "Desenlace: la mesa → la luz");
        v.iso(new File(out, "desenlace_vitrina.png"), 6, 0, new int[] {26, 2, 50, 14}, 18, "La vitrina vacía junto al trono");
        return f;
    }

    /** La cochera del teatro: de la puerta del teatro se llega al andén y adentro del autobús. */
    private static int cochera(File out, Map<String, Revisor.Forma> deco, Path tex) throws java.io.IOException {
        Plano p = SalaVitrina.crear(1234L);
        Revisor r = new Revisor(p, deco).caminar(SalaVitrina.SALIDA_X - 1, 1, 34);
        r.marcas("bus_tea.subir").marcas("bus_tea.centro").marcas("vit.antesala").mitades();
        System.out.print(r.informe("La cochera del teatro (del teatro al autobús)", 8));
        int f = (int) (r.cuantos("no se llega") + r.cuantos("no cabe nadie") + r.cuantos("mueble partido"));
        System.out.println("CAMINO teatro -> autobus" + (f == 0 ? " OK" : " FALLA " + f));
        Vista v = new Vista(p, r, tex);
        v.iso(new File(out, "cochera.png"), 9, 0, new int[] {50, 18, 80, 50}, 16, "La cochera y el autobús");
        v.iso(new File(out, "cochera_dentro.png"), 3, 0, new int[] {56, 36, 76, 47}, 22, "El autobús por dentro");
        return f;
    }

    /**
     * El patio de las celdas: desde el centro del patio se llega a las 40 celdas (las de arriba por las escaleras y la galería; las puertas
     * de reja cuentan como abiertas) y las puertas corredizas abren a un lugar libre. Saca la planta de los dos pisos y una vista en 3D.
     */
    private static int celdas(File out, Map<String, Revisor.Forma> deco, Path tex) throws Exception {
        Plano p = AlaCeldas.crear(1234L);
        Plano.Marca c = p.marcas.get("centro");
        Revisor r = new Revisor(p, deco).caminar(c.x(), c.y(), c.z());
        r.marcas("ala.escalera.").corredizas().mitades();
        int f = 0;
        for (int n = 1; n <= AlaCeldas.CELDAS; n++) {
            Plano.Marca m = p.marcas.get("celda." + n);
            if (m == null || !r.alcanzado.contains(Plano.key(m.x(), m.y(), m.z()))) {
                f++;
                System.out.println("  no se llega a la celda " + n + (m == null ? "" : " (" + m.x() + ", " + m.y() + ", " + m.z() + ")"));
            }
        }
        System.out.print(r.informe("El patio de las celdas", 12));
        f += (int) (r.cuantos("no se llega") + r.cuantos("no cabe nadie") + r.cuantos("puerta corrediza") + r.cuantos("mueble partido"));
        System.out.println("CELDAS " + AlaCeldas.CELDAS + " celdas" + (f == 0 ? " OK" : " FALLA " + f));
        Vista v = new Vista(p, r, tex);
        v.planta(new File(out, "celdas_abajo.png"), 1, 4, "celda.", "Patio de las celdas · abajo");
        v.planta(new File(out, "celdas_arriba.png"), 6, 9, "celda.", "Patio de las celdas · arriba (galería)");
        v.iso(new File(out, "celdas_iso.png"), 12, 0, null, 9, "Patio de las celdas");
        v.iso(new File(out, "celdas_iso_2.png"), 12, 2, null, 9, "Patio de las celdas (del otro lado)");
        v.iso(new File(out, "celdas_escalera.png"), 12, 0, new int[] {36, 0, 54, 16}, 22, "La escalera del norte y la galería");
        return f;
    }

    /**
     * Lo que nunca puede salir mal, en TODOS los mapas: muebles flotando, muebles partidos (camas, puertas y muebles altos sin su otra
     * mitad), escaleras que no se pueden usar, bloques que no existen y puertas corredizas que abren al paso. Cada cosa es una falla.
     */
    private static int estructura(Map<String, Revisor.Forma> deco) throws Exception {
        java.util.Set<String> existen = new java.util.HashSet<>(Revisor.MONTAJE.keySet());
        existen.addAll(java.util.List.of("pantalla", "candado", "foco", "teclado", "copa"));
        int total = 0;
        for (Map.Entry<String, Plano> e : todos().entrySet()) {
            Revisor r = new Revisor(e.getValue(), deco).apoyo().mitades().escaleras().desconocidos(existen).corredizas();
            int f = r.problemas.size();
            total += f;
            if (f > 0) {
                System.out.print(r.informe("Estructura de " + e.getKey(), Integer.getInteger("limite", 6)));
            }
        }
        System.out.println("ESTRUCTURA " + (total == 0 ? "OK" : "FALLA " + total));
        return total + fugas(deco);
    }

    /**
     * Fugas al mundo en TODOS los mapas (30-nov-2026): desde cada marca donde cabe alguien se camina todo, y ninguna casilla de al lado
     * puede ser un hoyo sin nada abajo (en el juego es aire hasta el mundo) ni salirse de la caja, salvo junto a las puertas que siguen en
     * otra zona (la salida de una sala y las dos puntas de su pasillo).
     */
    private static int fugas(Map<String, Revisor.Forma> deco) {
        int total = 0;
        for (Map.Entry<String, Plano> e : todos().entrySet()) {
            Plano p = e.getValue();
            java.util.List<int[]> puertas = new java.util.ArrayList<>();
            for (Map.Entry<String, Plano.Marca> m : p.marcas.entrySet()) {
                if (m.getKey().matches("salida\\..*|paso_.*\\.(inicio|fin)|.*\\.entrada.*|.*\\.llegada.*")) {
                    puertas.add(new int[] {m.getValue().x(), m.getValue().y(), m.getValue().z()});
                }
            }
            // (la sala grande se pega al portón del patio de las celdas en x -1, y el pasillo de la luz a la mesa de juego en x -1)
            boolean pegadaAlOeste = e.getKey().equals("sala") || e.getKey().equals("salida_final");
            Revisor r = new Revisor(p, deco).caminarDesdeMarcas().fugas(c -> {
                if (pegadaAlOeste && c[0] == p.x0 - 1) {
                    return true;
                }
                for (int[] q : puertas) {
                    if (Math.abs(q[0] - c[0]) <= 2 && Math.abs(q[2] - c[2]) <= 2 && Math.abs(q[1] - c[1]) <= 2) {
                        return true;
                    }
                }
                return false;
            });
            int f = r.problemas.size();
            total += f;
            if (f > 0) {
                System.out.print(r.informe("Fugas de " + e.getKey(), Integer.getInteger("limite", 6)));
            }
        }
        System.out.println("FUGAS AL MUNDO " + (total == 0 ? "OK" : "FALLA " + total));
        return total;
    }

    /** Todos los mapas del evento (como en Complejo.zonas()), con su nombre. */
    private static Map<String, Plano> todos() {
        Map<String, Plano> t = new java.util.LinkedHashMap<>();
        t.put("celdas", AlaCeldas.crear(1234L));
        t.put("sala", SalaGrande.crear(1234L));
        t.put("equipos", SalaEquipos.crear(1234L));
        t.put("hotel", Hotel.crear(1234L));
        t.put("hotel_espera", Hotel.espera(1234L));
        for (int k = 1; k <= Circuito.CIRCUITOS; k++) {
            t.put("circ_" + k, Circuito.crear(1234L, k));
        }
        t.put("vitrina", SalaVitrina.crear(1234L));
        for (String id : new String[] {"mansion", "caja", "sorpresa", "te", "piano", "veintiuno"}) {
            t.put(id, sala(id));
        }
        t.put("salida_final", SalidaFinal.crear(1234L));
        t.put("cloacas", Cloacas.crear(1234L));
        t.put("salon", Salon.crear(1234L));
        t.put("puertas", Puertas.crear(1234L));
        t.put("final", Final.crear(1234L));
        t.put("capilla", Capilla.crear(1234L));
        t.put("archivo", Archivo.crear(1234L));
        t.put("laberintos", Laberintos.crear(1234L));
        t.put("galeria", Galeria.crear(1234L));
        for (String z : Antesala.ZONAS) {
            t.put("ante_" + z, Antesala.crear(1234L, z));
        }
        for (String[] ps : Pasos.PASOS) {
            t.put("paso_" + ps[0], Pasos.crear(1234L, ps[0]));
        }
        return t;
    }

    /** ¿Se llega a la casilla de enfrente de cada puerta de servicio (del lado del pasillo)? */
    private static int frentes(Revisor r, Plano p) {
        int lejos = 0;
        for (Map.Entry<String, Plano.Marca> e : p.marcas.entrySet()) {
            if (!e.getKey().matches("hotel\\.serv\\.\\d+")) {
                continue;
            }
            Plano.Marca m = e.getValue();
            double r0 = Math.toRadians(m.yaw());
            int dx = (int) Math.round(-Math.sin(r0)), dz = (int) Math.round(Math.cos(r0));
            if (!r.alcanzado.contains(Plano.key(m.x() - dx, m.y(), m.z() - dz))) {
                lejos++;
                System.out.println("  lejos: no se llega frente a " + e.getKey() + " (" + m.x() + ", " + m.y() + ", " + m.z() + ")");
            }
        }
        return lejos;
    }

    /**
     * Cada piso del hotel por su cuenta (29-nov-2026: las escaleras cambian de lugar y el juego clausura tres de cada cuatro): con TODAS las
     * escaleras tapadas, desde una llegada de cada piso se debe llegar a la otra llegada, al frente de las dos puertas de servicio, al
     * frente de cada arco de escalera de ese piso, a las puertas de los cuartos y a las pistas. Así cualquier escalera que quede abierta
     * sirve, y no hay rincones a los que solo se llegue bajando o subiendo por otra escalera.
     */
    private static int pisosSueltos(Plano p, Map<String, Revisor.Forma> deco) {
        Plano q = new Plano(0);
        q.m.putAll(p.m);
        q.nbt.putAll(p.nbt);
        q.marcas.putAll(p.marcas);
        q.x0 = p.x0;
        q.y0 = p.y0;
        q.z0 = p.z0;
        q.x1 = p.x1;
        q.y1 = p.y1;
        q.z1 = p.z1;
        for (Map.Entry<String, Plano.Marca> e : p.marcas.entrySet()) {
            String k = e.getKey();
            if (k.matches("hotel\\.esc\\.\\d+\\.\\d+\\.[ab]")) {
                Plano.Marca m = e.getValue();
                for (int dx = 0; dx <= 1; dx++) {
                    for (int dy = 0; dy <= 1; dy++) {
                        q.set(m.x() + dx, m.y() + dy, m.z(), "coleccionista:tablon");
                    }
                }
            }
        }
        int fallas = 0;
        for (int piso = 1; piso <= Hotel.PISOS; piso++) {
            Plano.Marca ini = p.marcas.get("hotel.cab." + (piso - 1) * 2);
            Revisor r = new Revisor(q, deco).caminar(ini.x(), ini.y(), ini.z());
            int lejos = 0;
            for (Map.Entry<String, Plano.Marca> e : p.marcas.entrySet()) {
                String k = e.getKey();
                Plano.Marca m = e.getValue();
                if (Hotel.piso(m.y()) != piso) {
                    continue;
                }
                int x = m.x(), y = m.y(), z = m.z();
                if (k.matches("hotel\\.esc\\.\\d+\\.\\d+\\.[ab]")) {
                    z += Math.round(m.yaw()) % 360 == 0 ? -1 : 1;
                } else if (k.matches("hotel\\.serv\\.\\d+")) {
                    double r0 = Math.toRadians(m.yaw());
                    x -= (int) Math.round(-Math.sin(r0));
                    z -= (int) Math.round(Math.cos(r0));
                } else if (!k.startsWith("hotel.cab.") && !k.startsWith("hotel.cuarto.") && !k.startsWith("hotel.nota.")
                        && !k.matches("hotel\\.expres\\.\\d+")) {
                    continue;
                }
                if (!r.alcanzado.contains(Plano.key(x, y, z))) {
                    lejos++;
                    System.out.println("  piso " + piso + " suelto: con las escaleras tapadas no se llega a " + k + " (" + x + ", " + y + ", " + z + ")");
                }
            }
            // la ronda del Botones (Botones.RONDA): las esquinas del anillo y donde lo cruza la cruz
            for (int[] q2 : new int[][] {{9, 9}, {32, 9}, {55, 9}, {55, 24}, {55, 39}, {32, 39}, {9, 39}, {9, 24}}) {
                if (!r.alcanzado.contains(Plano.key(q2[0], Hotel.ALTO_PISO * (piso - 1) + 1, q2[1]))) {
                    lejos++;
                    System.out.println("  piso " + piso + ": el Botones no llega a su punto de ronda (" + q2[0] + ", " + q2[1] + ")");
                }
            }
            fallas += lejos;
        }
        System.out.println("HOTEL pisos por su cuenta (escaleras tapadas)" + (fallas == 0 ? " OK" : " FALLA " + fallas));
        return fallas;
    }

    /**
     * El hotel: desde cualquier ascensor de llegada se llega a todos los demás y al frente de las 20 puertas de servicio; la torre de la
     * pasillo de los 40 ascensores, la sala de los equipos y la sala de espera (los monitores) también se recorren. Saca la planta de cada piso y vistas en 3D.
     */
    private static int hotel(File out, Map<String, Revisor.Forma> deco, Path tex) throws Exception {
        int fallas = 0;
        Plano p = Hotel.crear(1234L);
        Plano.Marca ini = p.marcas.get("hotel.cab.0");
        Revisor r = new Revisor(p, deco).caminar(ini.x(), ini.y(), ini.z());
        // TODO cuenta como falla (lo aprendido el 28-nov: el revisor encontraba muebles partidos y no se contaban)
        r.marcas("hotel.cab.").marcas("hotel.cuarto.").mitades().apoyo().escaleras().puertas().pisos(p.x0, p.z0, p.x1, p.z1, p.y0, p.y1)
                .islas(5, p.y0, p.y1);
        System.out.print(r.informe("El hotel", 12));
        int f = r.problemas.size() + frentes(r, p) + cerca(r, p, "hotel.tubo.", 1) + cerca(r, p, "hotel.bot.", 1) + cerca(r, p, "hotel.nota.", 1);
        f += pisosSueltos(p, deco);
        // lo que el juego cambia en cada partida tiene que estar en su lugar (29-nov-2026: en el almacén el salón borró las placas)
        for (Map.Entry<String, Plano.Marca> e : p.marcas.entrySet()) {
            String k = e.getKey(), b = p.get(e.getValue().x(), e.getValue().y(), e.getValue().z());
            boolean placa = k.matches("hotel\\.serv\\.\\d+\\.placa") || k.matches("hotel\\.esc\\.\\d+\\.\\d+\\.[pq]");
            boolean tubo = k.matches("hotel\\.tubo\\.\\d+");
            if (placa && (b == null || !b.startsWith("coleccionista:placa")) || tubo && (b == null || !b.startsWith("coleccionista:tubo_pared"))) {
                System.out.println("  falta: en " + k + " hay " + b);
                f++;
            }
        }
        System.out.println("HOTEL " + Hotel.ascensores + " ascensores, " + Hotel.puertas + " puertas" + (f == 0 ? " OK" : " FALLA " + f));
        System.out.println("HOTEL detalles: " + com.coleccionista.mapa.HotelPisos.cuartos + " cuartos, " + com.coleccionista.mapa.HotelPisos.muebles
                + " muebles, " + com.coleccionista.mapa.HotelPisos.notas + " notas, " + Hotel.placasCuarto + " placas de cuarto");
        fallas += f;
        Vista v = new Vista(p, r, tex);
        for (int k = 1; k <= Hotel.PISOS; k++) {
            int y = (k - 1) * Hotel.ALTO_PISO;
            v.planta(new File(out, "hotel_piso_" + k + ".png"), y, y + 4, "hotel.", "Hotel · piso " + k);
        }
        v.iso(new File(out, "hotel_iso_1.png"), 4, 2, null, 7, "Hotel · piso 1 (recepción)");
        v.iso(new File(out, "hotel_iso_2.png"), 10, 1, null, 7, "Hotel · piso 2 (salón de baile)");
        v.iso(new File(out, "hotel_iso_5.png"), 28, 0, null, 7, "Hotel · piso 5 (quemado)");
        v.iso(new File(out, "hotel_iso_cubo.png"), 16, 0, new int[] {8, 6, 20, 26}, 18, "Hotel · el cubo A (pisos 2 y 3)");
        v.iso(new File(out, "hotel_iso_todo.png"), 121, 2, null, 4, "Hotel · por fuera");
        // el pasillo de los 40 ascensores (antes, la sala grande) y la sala de los equipos (a donde llegan después del hotel)
        Plano sg = SalaGrande.crear(1234L);
        Plano.Marca e = sg.marcas.get("sala.entrada");
        Revisor rs = new Revisor(sg, deco).caminar(e.x(), e.y(), e.z());
        rs.marcas("sala.centro").marcas("sala.entrada").mitades().apoyo().escaleras().puertas().islas(5, sg.y0, sg.y1);
        System.out.print(rs.informe("El pasillo de los ascensores", 8));
        int fs = rs.problemas.size() + cerca(rs, sg, "cab.hotel_s", 2);
        long cabs = sg.marcas.keySet().stream().filter(k -> k.matches("cab\\.hotel_s\\d+\\.origen")).count();
        if (cabs != SalaGrande.INDIVIDUALES) {
            System.out.println("  faltan ascensores: hay " + cabs + " de " + SalaGrande.INDIVIDUALES);
            fs++;
        }
        System.out.println("SALA PASILLO " + cabs + " ascensores" + (fs == 0 ? " OK" : " FALLA " + fs));
        fallas += fs;
        Vista vs = new Vista(sg, rs, tex);
        vs.iso(new File(out, "sala_pasillo.png"), 3, 2, null, 9, "El pasillo de los 40 ascensores");
        vs.planta(new File(out, "sala_pasillo_planta.png"), 0, 8, "sala.", "El pasillo de los 40 ascensores (planta)");
        Plano pq = SalaEquipos.crear(1234L);
        Plano.Marca qe = pq.marcas.get("equipos.centro");
        Revisor rq = new Revisor(pq, deco).caminar(qe.x(), qe.y(), qe.z());
        rq.marcas("equipos.centro").marcas("equipos.entrada").mitades().apoyo().escaleras().puertas().islas(5, pq.y0, pq.y1);
        System.out.print(rq.informe("La sala de los equipos", 8));
        int fq = rq.problemas.size() + cerca(rq, pq, "cab.sala_", 2);
        System.out.println("SALA EQUIPOS " + SalaEquipos.ASCENSORES + " ascensores" + (fq == 0 ? " OK" : " FALLA " + fq));
        fallas += fq;
        new Vista(pq, rq, tex).iso(new File(out, "sala_equipos.png"), 4, 2, null, 9, "La sala de los equipos");
        // la sala de espera
        Plano pe = Hotel.espera(1234L);
        Plano.Marca c = pe.marcas.get("hotel.espera.centro");
        Revisor re = new Revisor(pe, deco).caminar(c.x(), c.y(), c.z());
        re.marcas("hotel.espera.colchon").mitades();
        int fe = (int) (re.cuantos("no se llega") + re.cuantos("no cabe nadie")) + cerca(re, pe, "hotel.monitor.", 2, 3);
        System.out.print(re.informe("La sala de espera", 8));
        System.out.println("ESPERA" + (fe == 0 ? " OK" : " FALLA " + fe));
        fallas += fe;
        Vista ve = new Vista(pe, re, tex);
        ve.iso(new File(out, "espera.png"), 6, 2, null, 14, "La sala de espera");
        ve.iso(new File(out, "espera_tubo.png"), 60, 2, null, 6, "La sala de espera y el tubo");
        return fallas;
    }

    /** Las pantallas de todos los mapas: que su imagen no tape una puerta o un paso, ni se meta en un muro. */
    private static int pantallas(Map<String, Revisor.Forma> deco) {
        int fallas = 0, total = 0;
        for (Map.Entry<String, Plano> e : todos().entrySet()) {
            Revisor r = new Revisor(e.getValue(), deco).pantallas().corredizas().mitades();
            total += e.getValue().m.values().stream().filter(b -> b.startsWith("coleccionista:pantalla")).count();
            int f = r.problemas.size();
            if (f > 0) {
                System.out.print(r.informe("Pantallas y puertas de " + e.getKey(), 8));
            }
            fallas += f;
        }
        System.out.println("PANTALLAS, PUERTAS Y MUEBLES (" + total + " pantallas)" + (fallas == 0 ? " OK" : " FALLA " + fallas));
        return fallas;
    }

    public static void main(String[] a) throws Exception {
        File out = new File(a.length > 0 ? a[0] : "mapas_revision");
        out.mkdirs();
        String cual = a.length > 1 && !a[1].startsWith("--") ? a[1] : "mansion";
        boolean estricto = String.join(" ", a).contains("--estricto");
        Path base = Path.of(System.getProperty("coleccionista.raiz", "."));
        Map<String, Revisor.Forma> deco = Revisor.leerDeco(base.resolve("src/main/resources/data/coleccionista/deco.json"));
        Path tex = base.resolve("src/main/resources/assets/coleccionista/textures/block");
        int fallas = 0;
        if (cual.equals("mansion") || cual.equals("todo")) {
            Plano p = Mansion.crear(1234L);
            Plano.Marca e = p.marcas.get("man.entrada");
            Revisor r = new Revisor(p, deco).caminar(e.x(), e.y(), e.z());
            // la jaula de Cascabel está cerrada a propósito (la reja se abre en el juego); los techos, bardas y setos no son cuartos
            // (y la calle de la parada, del otro lado de las paredes invisibles del autobús: ahí no se debe poder ir)
            r.cerrado(Mansion.REJA_X0 - 1, Mansion.REJA_Z, Mansion.REJA_X0 + Mansion.REJA_Z1 + 1, Mansion.HZ1).cerrado(-12, -34, -1, -3)
                    .ignorarIslas(c -> Mansion.enTecho(p, c[0], c[1], c[2])).islas(8, 0, 60).marcas("man.esc.").marcas("man.entrada")
                    .marcas("salida.mansion").marcas("bus_man.subir").marcas("bus_man.centro").pisos(p.x0, p.z0, p.x1, p.z1, 0, 40).puertas().mitades();
            System.out.print(r.informe("La mansión", 12));
            System.out.println("escondites: " + p.marcas.keySet().stream().filter(k -> k.startsWith("man.esc.")).count());
            Vista v = new Vista(p, r, tex);
            v.planta(new File(out, "mansion_sotano.png"), 0, 5, "man.esc.", "Mansión · sótano");
            v.planta(new File(out, "mansion_planta_baja.png"), 7, 13, "man.esc.", "Mansión · planta baja");
            v.planta(new File(out, "mansion_planta_alta.png"), 15, 20, "man.esc.", "Mansión · planta alta");
            v.planta(new File(out, "mansion_atico.png"), 22, 29, "man.esc.", "Mansión · ático");
            v.planta(new File(out, "mansion_jardin.png"), 6, 12, "man.esc.", "Mansión · jardín");
            for (int esq = 0; esq < 4; esq++) {
                v.iso(new File(out, "mansion_iso_" + esq + ".png"), 60, esq, null, 5, "Mansión y jardín · esquina " + esq);
            }
            // de cerca: la casa y cada piso
            int[] casa = {2, -7, 51, 54};
            v.iso(new File(out, "mansion_casa.png"), 60, 2, new int[] {-2, -8, 55, 56}, 9, "La casa");
            v.iso(new File(out, "mansion_corte_sotano.png"), 5, 0, casa, 9, "Sótano");
            v.iso(new File(out, "mansion_corte_baja.png"), 13, 0, casa, 9, "Planta baja");
            v.iso(new File(out, "mansion_corte_alta.png"), 20, 0, casa, 9, "Planta alta");
            v.iso(new File(out, "mansion_corte_atico.png"), 29, 0, casa, 9, "Ático");
            v.iso(new File(out, "mansion_vestibulo.png"), 20, 0, new int[] {15, -6, 38, 24}, 18, "Vestíbulo");
            v.iso(new File(out, "mansion_parada.png"), 14, 0, new int[] {-14, -36, 22, -1}, 16, "La parada del autobús y la reja");
            fallas += r.cuantos("cuarto inaccesible") + r.cuantos("no se llega") + r.cuantos("no cabe nadie") + r.cuantos("mueble partido");
        }
        if (cual.equals("hotel") || cual.equals("todo")) {
            fallas += hotel(out, deco, tex);
        }
        if (cual.equals("celdas") || cual.equals("todo")) {
            fallas += celdas(out, deco, tex);
        }
        if (cual.equals("estructura") || cual.equals("todo")) {
            fallas += estructura(deco);
        }
        if (cual.equals("caminos") || cual.equals("todo")) {
            fallas += caminos(out, deco, tex);
        }
        if (cual.equals("caminos") || cual.equals("todo")) {
            fallas += cochera(out, deco, tex);
        }
        if (cual.equals("pantallas") || cual.equals("caminos") || cual.equals("todo")) {
            fallas += pantallas(deco);
        }
        if (estricto && fallas > 0) {
            System.out.println("REVISION_MAPAS_FALLO " + fallas);
            System.exit(1);
        }
        System.out.println("REVISION_MAPAS_OK");
    }
}
