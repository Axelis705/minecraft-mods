package com.axelismon;

import com.google.gson.Gson;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Las paradas del viaje rápido (una por ciudad, de la 1 a la 9, y otras en lugares de la isla) y el camino que sigue el Pokémon en el aire. Lo usan igual el servidor y el cliente. */
public final class Paradas {
    private Paradas() {
    }

    public static final class Parada {
        public int id;
        /** De qué ciudad es; 0 si está afuera. */
        public int zona;
        /** De qué zona son sus colores. */
        public int color;
        public String nombre = "";
        /** El centro de la plataforma (y = donde se para uno). */
        public int x;
        public int y;
        public int z;
        /** Hacia dónde está despejado para despegar. */
        public int rumbo;
        /** Hacia dónde queda el poste desde el centro. */
        public int mira;
        /** El poste donde se reclama y se elige a dónde ir. */
        public int[] poste = new int[3];
        /** Qué Pokémon lleva la canasta desde aquí. */
        public String pokemon = "pidgeot";

        public String nombre() {
            return zona > 0 ? MapaIsla.NOMBRE[zona] : nombre;
        }
    }

    /** Cuántas hay. Las primeras 9 son las de las ciudades. */
    public static final int CUANTAS = 18;
    private static Parada[] todas;

    /** La que tiene ese número (1 a CUANTAS), o null. */
    public static Parada de(int id) {
        if (todas == null) {
            Parada[] l = new Parada[CUANTAS + 1];
            try (InputStreamReader r = new InputStreamReader(Paradas.class.getResourceAsStream("/data/axelismon/paradas.json"), StandardCharsets.UTF_8)) {
                for (Parada p : new Gson().fromJson(r, Parada[].class)) {
                    l[p.id] = p;
                }
            } catch (Exception e) {
                Axelismon.LOG.error("[Axelismon] No se pudieron leer las paradas", e);
            }
            todas = l;
        }
        return id < 1 || id > CUANTAS ? null : todas[id];
    }

    /** Dónde va al despegar: u = 0 en la plataforma, 1 ya entre las nubes. Para aterrizar se recorre al revés. */
    public static Vec3 camino(Parada p, double u) {
        u = Mth.clamp(u, 0, 1);
        double a = Math.min(1, u / 0.25);
        double alto = 7 * a * a * (3 - 2 * a) + 43 * Math.pow(Math.max(0, (u - 0.15) / 0.85), 1.5);
        double largo = 52 * Math.pow(Math.max(0, (u - 0.12) / 0.88), 1.7);
        double g = Math.toRadians(p.rumbo);
        return new Vec3(p.x + 0.5 - Math.sin(g) * largo, p.y + alto, p.z + 0.5 + Math.cos(g) * largo);
    }
}
