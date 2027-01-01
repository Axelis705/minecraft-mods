package com.axelismon;

import com.google.gson.Gson;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Las paradas del viaje rápido, una por ciudad, y el camino que sigue el Pokémon en el aire. Lo usan igual el servidor y el cliente. */
public final class Paradas {
    private Paradas() {
    }

    public static final class Parada {
        public int zona;
        /** El centro de la plataforma (y = donde se para uno). */
        public int x;
        public int y;
        public int z;
        /** Hacia dónde está despejado para despegar. */
        public int rumbo;
        /** El poste donde se reclama y se elige a dónde ir. */
        public int[] poste = new int[3];
        /** Qué Pokémon lleva la canasta desde aquí. */
        public String pokemon = "pidgeot";
    }

    private static final String[] POKEMON = {"", "pidgeot", "altaria", "skarmory", "pelipper", "corviknight", "crobat", "charizard", "togekiss", "dragonite"};
    private static Parada[] todas;

    /** La de esa zona (1 a 9), o null. */
    public static Parada de(int zona) {
        if (todas == null) {
            Parada[] l = new Parada[10];
            try (InputStreamReader r = new InputStreamReader(Paradas.class.getResourceAsStream("/data/axelismon/paradas.json"), StandardCharsets.UTF_8)) {
                for (Parada p : new Gson().fromJson(r, Parada[].class)) {
                    p.pokemon = POKEMON[p.zona];
                    l[p.zona] = p;
                }
            } catch (Exception e) {
                Axelismon.LOG.error("[Axelismon] No se pudieron leer las paradas", e);
            }
            todas = l;
        }
        return zona < 1 || zona > 9 ? null : todas[zona];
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
