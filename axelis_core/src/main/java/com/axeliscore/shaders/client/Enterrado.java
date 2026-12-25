package com.axeliscore.shaders.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.Map;

/**
 * Qué pedazos del mundo están bajo tierra: ahí no llega el sol, así que no hacen falta en el mapa de sombras. Es la mayor parte de lo que
 * hay cerca (cuevas y roca), y dibujarlo en cada cuadro era lo que más pesaba. Se recuerda la altura más baja de cada columna de 16x16
 * unos segundos.
 */
public final class Enterrado {
    /** (Pruebas) Para comparar cuánto se ahorra. */
    public static boolean apagado;
    private static final Map<Long, long[]> ALTURAS = new HashMap<>();
    private static ClientLevel de;

    private Enterrado() {
    }

    /** ¿Ese pedazo (en coordenadas de 16) queda completo por debajo del piso, también el de sus vecinos (por si hay un barranco)? */
    static boolean esta(ClientLevel w, int sx, int sy, int sz) {
        if (apagado || !w.dimensionType().hasSkyLight()) {
            return false;
        }
        if (w != de || ALTURAS.size() > 4000) {
            de = w;
            ALTURAS.clear();
        }
        int techo = sy * 16 + 16 + 12;      // con un margen: un árbol o una cornisa no son "bajo tierra"
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (techo > baja(w, sx + x, sz + z)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static long baja(ClientLevel w, int cx, int cz) {
        long ahora = System.nanoTime() / 1_000_000L;
        long[] a = ALTURAS.computeIfAbsent((long) cx << 32 | cz & 0xFFFFFFFFL, k -> new long[]{0, 0});
        if (ahora >= a[1]) {
            long m = Long.MAX_VALUE;
            for (int i = 0; i < 256; i++) {
                m = Math.min(m, w.getHeight(Heightmap.Types.MOTION_BLOCKING, cx * 16 + (i & 15), cz * 16 + (i >> 4)));
            }
            a[0] = m;
            a[1] = ahora + 3000 + ((cx * 31L + cz * 17L) & 2047);      // no todas al mismo tiempo
        }
        return a[0];
    }
}
