package com.coleccionista.mapa;

import java.util.List;
import java.util.Random;

/**
 * Prueba sin Minecraft (9-dic-2026): las muñecas del cuarto de juegos del circuito de los sentidos. Con muchas semillas, siempre se ponen
 * todas, lejos de las rejas y entre sí, y siempre queda camino de una reja a la otra.
 */
public final class PruebaMunecas {
    private PruebaMunecas() {
    }

    public static void main(String[] a) {
        int malas = 0;
        for (long semilla = 0; semilla < 600; semilla++) {
            List<int[]> l = Circuito.munecasAlAzar(new Random(semilla));
            if (l.size() != Circuito.MUNECAS) {
                malas++;
                System.out.println("  semilla " + semilla + ": solo " + l.size() + " muñecas");
            }
            if (!Circuito.caminoLibre(l)) {
                malas++;
                System.out.println("  semilla " + semilla + ": sin camino de reja a reja");
            }
            for (int i = 0; i < l.size(); i++) {
                int[] m = l.get(i);
                if (!Circuito.casillaMuneca(m[0], m[1])) {
                    malas++;
                    System.out.println("  semilla " + semilla + ": muñeca en un mueble o junto a una reja " + m[0] + "," + m[1]);
                }
                for (int j = i + 1; j < l.size(); j++) {
                    int[] o = l.get(j);
                    if (Math.abs(o[0] - m[0]) < 2 && Math.abs(o[1] - m[1]) < 2) {
                        malas++;
                        System.out.println("  semilla " + semilla + ": dos muñecas pegadas");
                    }
                }
            }
        }
        // sin muñecas también hay camino (los muebles no lo tapan)
        if (!Circuito.caminoLibre(List.of())) {
            malas++;
            System.out.println("  los muebles tapan el camino de reja a reja");
        }
        System.out.println(malas == 0 ? "MUNECAS_OK" : "MUNECAS_FALLA " + malas);
        if (malas > 0) {
            System.exit(1);
        }
    }
}
