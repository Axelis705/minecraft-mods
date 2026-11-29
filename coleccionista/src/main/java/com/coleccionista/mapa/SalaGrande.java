package com.coleccionista.mapa;

/**
 * La sala grande (del otro lado del portón del patio): desde el 28-nov-2026, el PASILLO DE LOS ASCENSORES del hotel. Un pasillo largo y
 * elegante (mármol en tablero, tapete rojo, madera y papel tapiz, arañas de velas) con 40 ascensores de una persona, 20 de cada lado,
 * numerados del 1 al 40 (cada uno lleva a una llegada distinta del hotel). Al fondo, la pantalla gigante.
 * <pre>
 *   x: 0 ... 56 (la pared del oeste es la del patio, con el portón; la pantalla al este en x 56)
 *   z: el pasillo en z 14..22 (9 de ancho); los ascensores del norte (1..20) en z 11..13, los del sur (21..40) en z 23..25
 *   y: el pasillo de 1 a 8 (techo en 9)
 * </pre>
 * Los ascensores de equipo ya no están aquí: están en la sala de los equipos ({@link SalaEquipos}), a donde llegan después del hotel.
 * Marcas: {@code sala.centro}, {@code sala.entrada}, {@code sala.pantalla} y las de cada ascensor ({@code cab.hotel_sN.*}, ver
 * {@link Cabinas#individual}).
 */
public final class SalaGrande {
    /** (Los ascensores de equipo ahora están en la sala de los equipos.) */
    public static final int ASCENSORES = SalaEquipos.ASCENSORES;
    private static final String C = "coleccionista:";
    private static final int X1 = 56, Z1 = 34, TECHO = 13;
    /** El pasillo: de z {@link #PZ0} a {@link #PZ1}, de 1 a {@link #ALTO} de alto. */
    public static final int PZ0 = 14, PZ1 = 22, ALTO = 8;
    /** Cuántos ascensores de una persona hay (20 de cada lado) y dónde empiezan (x del primero; van de 2 en 2). */
    public static final int INDIVIDUALES = 40, AX0 = 7;

    private SalaGrande() {
    }

    /** El marco del ascensor de equipo N (ahora en la sala de los equipos). */
    public static Marco marco(int n) {
        return SalaEquipos.marco(n);
    }

    /** Dónde va el ascensor de una persona N (1..40): el bloque de adentro y hacia dónde se camina al entrar. */
    public static int[] individual(int n) {
        int i = (n - 1) % 20;
        int x = AX0 + 2 * i;
        return n <= 20 ? new int[] {x, PZ0 - 2, 180} : new int[] {x, PZ1 + 2, 0};
    }

    public static Plano crear(long semilla) {
        Plano p = new Plano(semilla);
        // casco macizo (sin la pared del oeste, que es la del patio) del mismo tamaño que antes, y el pasillo
        p.caja(0, 0, -6, X1 + 2, TECHO, Z1 + 1, C + "marmol_negro");
        p.caja(10, 0, Z1 + 2, X1 + 2, TECHO, Z1 + 5, C + "marmol_negro");
        p.caja(0, 1, PZ0, X1, ALTO, PZ1, "air");
        // piso de mármol en tablero, con el tapete rojo del portón a la pantalla (a ras del piso)
        for (int x = 0; x <= X1; x++) {
            for (int z = PZ0; z <= PZ1; z++) {
                p.set(x, 0, z, C + ((x / 2 + z / 2) % 2 == 0 ? "marmol_negro" : "marmol_crema"));
            }
            for (int z = 16; z <= 20; z++) {
                p.set(x, 0, z, C + (z == 16 || z == 20 ? "tapete_orilla" : "tapete_rojo"));
            }
        }
        // las paredes de arriba de los ascensores: madera, moldura dorada y papel tapiz
        for (int x = 0; x <= X1; x++) {
            for (int y = 1; y <= ALTO; y++) {
                String b = y <= 4 ? C + "madera_pulida" : y == 5 ? C + "marco_dorado" : C + "papel_tapiz";
                p.set(x, y, PZ0 - 1, b);
                p.set(x, y, PZ1 + 1, b);
            }
        }
        for (int n = 1; n <= INDIVIDUALES; n++) {
            int[] c = individual(n);
            Cabinas.individual(p, "hotel_s" + n, Marco.deBloque(c[0], c[1], c[2]), 0, String.valueOf(n));
            // el marco de latón de cada puerta (las columnas entre puertas)
            int zf = n <= 20 ? PZ0 - 1 : PZ1 + 1;
            for (int y = 1; y <= 3; y++) {
                p.set(c[0] - 1, y, zf, C + "marco_dorado");
                p.set(c[0] + 1, y, zf, C + "marco_dorado");
            }
            p.set(c[0], 4, zf, C + "marco_dorado");
        }
        pantalla(p);
        lamparas(p);
        muebles(p);
        p.marca("sala.centro", 48, 1, 18, 270);
        p.marca("sala.entrada", 2, 1, 18, 270);
        return p;
    }

    /** La pantalla gigante del fondo, con cortinas de terciopelo y candelabros. */
    private static void pantalla(Plano p) {
        int x = X1;
        for (int z = PZ0; z <= PZ1; z++) {
            for (int y = 1; y <= ALTO; y++) {
                p.set(X1 + 1, y, z, C + "metal_negro");
            }
        }
        p.set(x, 5, 18, C + "pantalla[facing=west,grande=true]");
        p.nbt(x, 5, 18, "{tam:1}");
        p.marca("sala.pantalla", x, 5, 18, 90);
        for (int z : new int[] {PZ0, PZ1}) {
            for (int y : new int[] {1, 3, 5}) {
                p.set(x, y, z, C + "cortina[facing=west,half=lower]");
                p.set(x, y + 1, z, C + "cortina[facing=west,half=upper]");
            }
            p.set(x, 8, z == PZ0 ? PZ0 + 1 : PZ1 - 1, C + "bocina[facing=west]");
        }
        for (int z : new int[] {PZ0 + 1, PZ1 - 1}) {
            p.set(x - 1, 1, z, C + "candelabro[facing=west,half=lower]");
            p.set(x - 1, 2, z, C + "candelabro[facing=west,half=upper]");
        }
    }

    /** Arañas de velas colgando del techo a lo largo del pasillo y una luz pareja (invisible) para que no quede negro. */
    private static void lamparas(Plano p) {
        for (int x = 4; x <= X1 - 4; x += 8) {
            p.set(x, ALTO, 18, C + "arana");
        }
        for (int x = 2; x <= X1 - 1; x += 5) {
            for (int z : new int[] {PZ0 + 1, 18, PZ1 - 1}) {
                if (p.vacio(x, 6, z)) {
                    p.set(x, 6, z, "light[level=13]");
                }
            }
        }
        // el techo: yeso con vigas doradas
        for (int x = 0; x <= X1; x++) {
            for (int z = PZ0; z <= PZ1; z++) {
                p.set(x, ALTO + 1, z, C + (x % 8 == 0 ? "marco_dorado" : "techo_yeso"));
            }
        }
    }

    /** Estandartes arriba de los ascensores, el letrero de la entrada, relojes y cámaras. */
    private static void muebles(Plano p) {
        for (int x = AX0 + 1; x <= AX0 + 37; x += 6) {
            p.set(x, 6, PZ0, C + "estandarte_rojo[facing=south,half=lower]");
            p.set(x, 7, PZ0, C + "estandarte_rojo[facing=south,half=upper]");
            p.set(x, 6, PZ1, C + "estandarte_rojo[facing=north,half=lower]");
            p.set(x, 7, PZ1, C + "estandarte_rojo[facing=north,half=upper]");
        }
        p.letrero(1, 6, PZ0, "", "south", "gold", "UNO POR", "PERSONA");
        p.letrero(1, 6, PZ1, "", "north", "gold", "UNO POR", "PERSONA");
        p.set(X1 - 1, 1, PZ0, C + "reloj_pie[facing=south,half=lower]");
        p.set(X1 - 1, 2, PZ0, C + "reloj_pie[facing=south,half=upper]");
        p.set(X1 - 1, 1, PZ1, C + "reloj_pie[facing=north,half=lower]");
        p.set(X1 - 1, 2, PZ1, C + "reloj_pie[facing=north,half=upper]");
        p.set(2, 8, PZ0, C + "camara[facing=south]");
        p.set(2, 8, PZ1, C + "camara[facing=north]");
    }
}
