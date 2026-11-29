package com.coleccionista.mapa;

/**
 * La sala de los equipos (28-nov-2026): a donde despiertan los que salieron del hotel. Un vestíbulo viejo del hotel (mármol, terciopelo,
 * arañas de velas) con diez ascensores de equipo en las paredes, cinco al norte y cinco al sur, y la pantalla gigante al fondo. Aquí el
 * Coleccionista pide equipos de 2 o de 3 y cada equipo se sube a un ascensor que lo lleva a su circuito (el minijuego 2).
 * <pre>
 *   x: 0 ... 58 (muros en x 0 y x 57; la pantalla al este)
 *   z: -6 ... 39 (la sala en z 0..34; los ascensores del norte en z -4..-1 y los del sur en z 35..38)
 * </pre>
 * Marcas: {@code equipos.centro} (donde despiertan), {@code equipos.entrada}, {@code equipos.pantalla}, {@code sala.asc.N.luz} (el foco de
 * arriba de cada puerta) y las de cada ascensor ({@code cab.sala_N.*}, ver {@link Cabinas#ascensor}).
 */
public final class SalaEquipos {
    public static final int ASCENSORES = 10;
    private static final String C = "coleccionista:";
    private static final int X1 = 56, Z1 = 34, TECHO = 13;

    private SalaEquipos() {
    }

    /** El marco del ascensor N (1..5 al norte, 6..10 al sur, de oeste a este). */
    public static Marco marco(int n) {
        int j = (n - 1) % 5, a = 12 + 9 * j;
        return n <= 5 ? new Marco(a + Cabinas.EQ_ANCHO, -1, 180) : new Marco(a, Z1 + 2, 0);
    }

    public static Plano crear(long semilla) {
        Plano p = new Plano(semilla);
        p.caja(0, 0, -6, X1 + 2, TECHO, Z1 + 5, C + "marmol_negro");
        p.caja(1, 1, 0, X1, TECHO - 1, Z1, "air");
        for (int x = 1; x <= X1; x++) {
            for (int z = 0; z <= Z1; z++) {
                p.set(x, 0, z, C + ((x / 2 + z / 2) % 2 == 0 ? "marmol_negro" : "marmol_crema"));
            }
            for (int z = 16; z <= 20; z++) {
                p.set(x, 0, z, C + (z == 16 || z == 20 ? "tapete_orilla" : "tapete_rojo"));
            }
        }
        // las paredes: madera pulida abajo, moldura dorada y papel tapiz arriba
        for (int y = 1; y < TECHO; y++) {
            String b = y <= 2 ? C + "madera_pulida" : y == 3 ? C + "marco_dorado" : C + "papel_tapiz";
            for (int x = 0; x <= X1 + 1; x++) {
                p.set(x, y, -1, b);
                p.set(x, y, Z1 + 1, b);
            }
            for (int z = 0; z <= Z1; z++) {
                p.set(0, y, z, b);
                p.set(X1 + 1, y, z, b);
            }
        }
        for (int n = 1; n <= ASCENSORES; n++) {
            ascensor(p, n);
        }
        pantalla(p);
        lamparas(p);
        muebles(p);
        p.marca("equipos.centro", 40, 1, 18, 90);
        p.marca("equipos.entrada", 6, 1, 18, 270);
        return p;
    }

    private static void ascensor(Plano p, int n) {
        Marco m = marco(n);
        Cabinas.ascensor(p, "sala_" + n, m);
        // por fuera: marco de latón alrededor de la puerta, la placa con el número, el foco (se prende cuando el equipo está bien) y el
        // letrero "2 o 3 personas" a un lado (en el marco, no encima de la puerta)
        for (int y = 1; y <= 3; y++) {
            m.set(p, 0, y, -1, C + "marco_dorado");
            m.set(p, 3, y, -1, C + "marco_dorado");
        }
        m.set(p, 1, 4, -1, C + "marco_dorado");
        m.set(p, 2, 4, -1, C + "marco_dorado");
        m.texto(p, 1, 3, -2, "placa", "north", 0xD9A93A, "ASCENSOR", String.valueOf(n));
        m.set(p, 2, 3, -2, C + "lampara_jaula[facing=north,encendida=false,falla=false]");
        m.marca(p, "sala.asc." + n + ".luz", 2, 3, -2, 0);
        m.texto(p, 0, 2, -2, "letrero", "north", 0xE8E2D0, "2 o 3", "personas");
    }

    /** La pantalla gigante del fondo, con cortinas de terciopelo y candelabros. */
    private static void pantalla(Plano p) {
        int x = X1;
        for (int z = 12; z <= 24; z++) {
            for (int y = 1; y <= 10; y++) {
                p.set(X1 + 1, y, z, C + "metal_negro");
            }
        }
        p.set(x, 6, 18, C + "pantalla[facing=west,grande=true]");
        p.marca("equipos.pantalla", x, 6, 18, 90);
        for (int z : new int[] {11, 25}) {
            for (int y : new int[] {1, 3, 5, 7}) {
                p.set(x, y, z, C + "cortina[facing=west,half=lower]");
                p.set(x, y + 1, z, C + "cortina[facing=west,half=upper]");
            }
            p.set(x, 9, z == 11 ? 13 : 23, C + "bocina[facing=west]");
        }
        for (int z : new int[] {14, 22}) {
            p.set(x - 1, 1, z, C + "candelabro[facing=west,half=lower]");
            p.set(x - 1, 2, z, C + "candelabro[facing=west,half=upper]");
        }
    }

    /** Arañas de velas colgando del techo, vigas doradas y una luz pareja (invisible). */
    private static void lamparas(Plano p) {
        for (int x = 3; x <= X1 - 1; x += 6) {
            for (int z = 3; z <= Z1 - 1; z += 6) {
                if (p.vacio(x, 5, z)) {
                    p.set(x, 5, z, "light[level=14]");
                }
            }
        }
        for (int x = 6; x <= X1; x += 12) {
            for (int z = 0; z <= Z1; z++) {
                p.set(x, TECHO - 1, z, C + "marco_dorado");
            }
        }
        for (int x = 9; x <= X1 - 4; x += 12) {
            for (int z : new int[] {9, 27}) {
                p.set(x, TECHO - 2, z, C + "arana");
                p.set(x, TECHO - 1, z, C + "techo_yeso");
            }
        }
    }

    /** Sillones contra las paredes entre los ascensores, estandartes, maletas olvidadas, relojes y cámaras. */
    private static void muebles(Plano p) {
        for (int j = 0; j < 5; j++) {
            int x = 12 + 9 * j - 3;
            p.set(x, 1, 0, C + "sillon[facing=south,half=lower]");
            p.set(x, 2, 0, C + "sillon[facing=south,half=upper]");
            p.set(x, 1, Z1, C + "sillon[facing=north,half=lower]");
            p.set(x, 2, Z1, C + "sillon[facing=north,half=upper]");
            p.set(x, 5, 0, C + "estandarte_rojo[facing=south,half=lower]");
            p.set(x, 6, 0, C + "estandarte_rojo[facing=south,half=upper]");
            p.set(x, 5, Z1, C + "estandarte_rojo[facing=north,half=lower]");
            p.set(x, 6, Z1, C + "estandarte_rojo[facing=north,half=upper]");
            p.set(x + 1, 1, 0, C + "maleta[facing=south]");
            p.set(x + 1, 1, Z1, C + "maleta[facing=north]");
        }
        for (int z : new int[] {1, Z1 - 1}) {
            p.set(X1 - 1, 1, z, C + "planta[facing=west,half=lower]");
            p.set(X1 - 1, 2, z, C + "planta[facing=west,half=upper]");
            p.set(1, 1, z, C + "reloj_pie[facing=east,half=lower]");
            p.set(1, 2, z, C + "reloj_pie[facing=east,half=upper]");
        }
        p.letrero(1, 4, 18, "", "east", "gold", "FORMEN", "EQUIPOS");
        p.set(1, 9, 1, C + "camara[facing=east]");
        p.set(1, 9, Z1 - 1, C + "camara[facing=east]");
        p.set(X1, 10, 1, C + "camara[facing=west]");
    }
}
