package com.coleccionista.mapa;

import java.util.ArrayList;
import java.util.List;

/**
 * El hotel abandonado del Coleccionista (el minijuego del principio del capítulo 1) y su sala de espera.
 * <p>
 * El hotel sale del plano de texto {@code planos/hotel.txt} (diez pisos de 51 x 51 dibujados a mano, ver
 * {@code herramientas/mapas/hotel_plano.py}); aquí se le pone lo que el texto no puede decir:
 * <ul>
 *   <li>los 32 ascensores de llegada ({@code hotel.cab.N} → {@code cab.hotel_hN.*}, idénticos por dentro a los de la torre de la sala);</li>
 *   <li>las 20 puertas de servicio ({@code hotel.serv.N}): un hueco con barrera (la puerta la dibuja una entidad), su placa "SERVICIO 4A"
 *   y las cuatro casillas de su clóset ({@code hotel.serv.N.k0..k3}, con el giro de la esquina del tobogán que les toca);</li>
 *   <li>los candelabros que se caen, los charcos, las tablas con clavos, los tubos sueltos, los nidos de ratas y los botiquines.</li>
 * </ul>
 * La sala de espera ({@link #espera}) es otra zona: un tubo de colores muy alto (por donde se cae al salir) que desemboca en un cuarto
 * de brincolín con colchones, bancas y la pared de monitores para ver a los que siguen adentro.
 */
public final class Hotel {
    private static final String C = "coleccionista:";
    public static final String PLANO = "/data/coleccionista/planos/hotel.txt";
    public static final int PISOS = HotelPisos.PISOS, ALTO_PISO = HotelPisos.ALTO;
    /** Cuántos ascensores de llegada y puertas de servicio tiene (los cuenta el plano). */
    public static int ascensores, puertas;
    private static final int[][] DIR = {{0, -1}, {0, 1}, {1, 0}, {-1, 0}};
    /** El nombre de cada dirección de {@link #DIR}. */
    private static final String[] HACIA = {"north", "south", "east", "west"};

    private Hotel() {
    }

    /** El piso (1..20) de una altura del plano. */
    public static int piso(int y) {
        return HotelPisos.piso(y);
    }

    /** "4A", "4B": el código de la puerta de servicio N (dos por piso, en el orden del plano). */
    public static String codigo(int n) {
        return (n / 2 + 1) + (n % 2 == 0 ? "A" : "B");
    }

    private static int[] dir(float yaw) {
        int y = Math.floorMod(Math.round(yaw), 360);
        return y == 0 ? new int[] {0, 1} : y == 90 ? new int[] {-1, 0} : y == 180 ? new int[] {0, -1} : new int[] {1, 0};
    }

    private static String haciaYaw(float yaw) {
        int y = Math.floorMod(Math.round(yaw), 360);
        return y == 0 ? "south" : y == 90 ? "west" : y == 180 ? "north" : "east";
    }

    public static Plano crear(long semilla) {
        Plano p = HotelPisos.crear(semilla);
        ascensores = HotelPisos.ascensores;
        puertas = HotelPisos.puertas;
        placasCuarto = HotelPisos.cuartos;
        cuadros = HotelPisos.muebles;
        telaranas = 0;
        manchas = HotelPisos.notas;
        return p;
    }

    /** Cuántos detalles se pusieron (para la revisión): cuartos con placa, muebles y lugares de pistas. */
    public static int placasCuarto, cuadros, telaranas, manchas;

    // ------------------------------------------------------------------ la sala de espera

    /** La sala de espera: el cuarto (de x 0 a 28, z 0 a 22) y, encima de su centro, el tubo del tobogán hasta y {@link #TUBO_ARRIBA}. */
    public static final int EX1 = 28, EZ1 = 22, ETECHO = 7, TUBO_X = 14, TUBO_Z = 11, TUBO_ARRIBA = 50;
    /** Cuántos monitores hay en la pared de los monitores (dos filas). */
    public static final int MONITORES = 12;
    /** El pizarrón del orden de salida: en la pared oeste (x 0), de z {@link #TAB_Z0} a {@link #TAB_Z1} y de y 3 a 5. */
    public static final int TAB_Z0 = 7, TAB_Z1 = 17;
    private static final String[] ARCOIRIS = {"minecraft:red_concrete", "minecraft:yellow_concrete", "minecraft:lime_concrete",
            "minecraft:light_blue_concrete", "minecraft:orange_concrete", "minecraft:blue_concrete"};

    public static Plano espera(long semilla) {
        Plano p = new Plano(semilla);
        // el casco y el hueco
        p.caja(0, 0, 0, EX1, ETECHO, EZ1, "minecraft:yellow_terracotta");
        p.caja(1, 1, 1, EX1 - 1, ETECHO - 1, EZ1 - 1, "air");
        // piso de cuadros de hule espuma de colores (como de brincolín) y paredes amarillas de papel viejo con zoclo
        String[] hule = {"minecraft:red_wool", "minecraft:yellow_wool", "minecraft:lime_wool", "minecraft:light_blue_wool"};
        for (int x = 1; x < EX1; x++) {
            for (int z = 1; z < EZ1; z++) {
                p.set(x, 0, z, hule[(x / 2 + z / 2 * 3) % 4]);
                p.set(x, ETECHO, z, (x + z) % 2 == 0 ? "minecraft:smooth_sandstone" : "minecraft:sandstone");
            }
        }
        for (int y = 1; y < ETECHO; y++) {
            String b = y == 1 ? "minecraft:yellow_glazed_terracotta" : y == 4 ? "minecraft:orange_terracotta" : "minecraft:yellow_terracotta";
            for (int x = 0; x <= EX1; x++) {
                p.set(x, y, 0, b);
                p.set(x, y, EZ1, b);
            }
            for (int z = 0; z <= EZ1; z++) {
                p.set(0, y, z, b);
                p.set(EX1, y, z, b);
            }
        }
        // luces de tubo (zumban) en el techo, como de oficina vieja
        for (int x = 4; x < EX1; x += 6) {
            for (int z = 4; z < EZ1; z += 7) {
                if (Math.abs(x - TUBO_X) > 2 || Math.abs(z - TUBO_Z) > 2) {
                    p.set(x, ETECHO - 1, z, C + "lampara_tubo[facing=north,encendida=true,falla=false]");
                }
                p.set(x, ETECHO - 2, z, "light[level=14]");
            }
        }
        tubo(p);
        // abajo del tubo: colchones de brincolín (3 x 3 y una orilla)
        for (int x = TUBO_X - 2; x <= TUBO_X + 2; x++) {
            for (int z = TUBO_Z - 2; z <= TUBO_Z + 2; z++) {
                p.set(x, 1, z, C + "colchon_brinco[facing=north]");
            }
        }
        p.marca("hotel.espera.colchon", TUBO_X, 2, TUBO_Z, 0);
        // la pared de los monitores (al norte): dos filas de seis teles en repisas, con bancas enfrente
        for (int i = 0; i < MONITORES; i++) {
            int fila = i / 6, col = i % 6;
            int x = 4 + col * 4, y = 2 + fila * 2, z = 1;
            p.set(x, y - 1, z, "minecraft:dark_oak_slab[type=top]");
            p.set(x - 1, y - 1, z, "minecraft:dark_oak_slab[type=top]");
            p.set(x + 1, y - 1, z, "minecraft:dark_oak_slab[type=top]");
            p.set(x, y, z, C + "monitor[facing=south]");
            p.marca("hotel.monitor." + i, x, y, z, 0);
        }
        for (int x = 4; x <= 26; x += 3) {
            p.set(x, 1, 6, C + "banca[facing=north]");
        }
        // sillones de colores en las orillas y un letrero
        for (int z = 9; z <= 15; z += 3) {
            p.set(2, 1, z, C + "sillon[facing=east,half=lower]");
            p.set(2, 2, z, C + "sillon[facing=east,half=upper]");
            p.set(EX1 - 2, 1, z, C + "sillon[facing=west,half=lower]");
            p.set(EX1 - 2, 2, z, C + "sillon[facing=west,half=upper]");
        }
        // el pizarrón del orden de salida (en la pared oeste, arriba de los sillones): lo escribe el juego con gis
        for (int z = TAB_Z0 - 1; z <= TAB_Z1 + 1; z++) {
            for (int y = 2; y <= 6; y++) {
                boolean marco = z == TAB_Z0 - 1 || z == TAB_Z1 + 1 || y == 2 || y == 6;
                p.set(0, y, z, marco ? "minecraft:dark_oak_planks" : "minecraft:green_terracotta");
            }
        }
        p.marca("hotel.espera.tablero", 1, 3, (TAB_Z0 + TAB_Z1) / 2, 90);
        // dos lámparas de pared arriba del pizarrón, para que se lea
        for (int z : new int[] {TAB_Z0 + 2, TAB_Z1 - 2}) {
            p.set(1, 6, z, C + "aplique[facing=east,encendida=true,falla=false]");
        }
        p.letrero(TUBO_X, 4, EZ1 - 1, "", "north", "gold", "SALA DE ESPERA", "(por ahora)");
        p.letrero(TUBO_X, 5, 1, "", "south", "red", "EN VIVO");
        p.marca("hotel.espera.centro", TUBO_X, 1, 17, 180);
        return p;
    }

    /**
     * El tubo del tobogán: de 3 x 3 por dentro, del techo de la sala hasta muy arriba, con rayas de colores en espiral (al caer parece
     * que se gira) y luz adentro. Arriba, la marca de donde aparece quien sale del hotel.
     */
    private static void tubo(Plano p) {
        // el hoyo del techo (con borde de lámina)
        for (int x = TUBO_X - 1; x <= TUBO_X + 1; x++) {
            for (int z = TUBO_Z - 1; z <= TUBO_Z + 1; z++) {
                p.set(x, ETECHO, z, "air");
            }
        }
        // la pared del tubo: 12 casillas alrededor del hueco, en espiral
        int[][] anillo = new int[16][];
        int n = 0;
        for (int i = -2; i <= 2; i++) {
            anillo[n++] = new int[] {TUBO_X + i, TUBO_Z - 2};
        }
        for (int i = -1; i <= 2; i++) {
            anillo[n++] = new int[] {TUBO_X + 2, TUBO_Z + i};
        }
        for (int i = 1; i >= -2; i--) {
            anillo[n++] = new int[] {TUBO_X + i, TUBO_Z + 2};
        }
        for (int i = 1; i >= -1; i--) {
            anillo[n++] = new int[] {TUBO_X - 2, TUBO_Z + i};
        }
        for (int y = ETECHO; y <= TUBO_ARRIBA; y++) {
            for (int i = 0; i < n; i++) {
                int[] q = anillo[i];
                int c = Math.floorMod((y / 2) + i / 3, ARCOIRIS.length);
                p.set(q[0], y, q[1], ARCOIRIS[c]);
            }
            if (y > ETECHO) {
                for (int x = TUBO_X - 1; x <= TUBO_X + 1; x++) {
                    for (int z = TUBO_Z - 1; z <= TUBO_Z + 1; z++) {
                        p.set(x, y, z, y % 6 == 0 && x == TUBO_X && z == TUBO_Z ? "light[level=12]" : "air");
                    }
                }
            }
        }
        p.caja(TUBO_X - 2, TUBO_ARRIBA + 1, TUBO_Z - 2, TUBO_X + 2, TUBO_ARRIBA + 1, TUBO_Z + 2, "minecraft:black_concrete");
        p.marca("hotel.tobogan.arriba", TUBO_X, TUBO_ARRIBA - 2, TUBO_Z, 0);
    }
}
