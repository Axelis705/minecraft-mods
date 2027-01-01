package com.axelismon.serie;

import com.axelismon.Axelismon;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;

/** Pone al día una isla que ya se había preparado con una versión anterior: nombres en español, sin premio por llegar y sin carteles. */
final class Isla {
    private Isla() {
    }

    private static final int VERSION = 5;

    /** Nombre viejo → clave nueva, nombre para los jugadores y altura del suelo. */
    private record Cambio(String clave, String titulo, int suelo) {
    }

    private static final Map<String, Cambio> CAMBIOS = new LinkedHashMap<>();

    static {
        CAMBIOS.put("Bellwater", new Cambio("zona1", "Pueblo Raíz", 70));
        CAMBIOS.put("Petalstep", new Cambio("zona2", "Ciudad Pétalo", 88));
        CAMBIOS.put("Copper_Mesa", new Cambio("zona3", "Pueblo Cobre", 108));
        CAMBIOS.put("Azure_Cay", new Cambio("zona4", "Bahía Azul", 80));
        CAMBIOS.put("Rimehall", new Cambio("zona5", "Ciudad Nevada", 123));
        CAMBIOS.put("Gloamwood", new Cambio("zona6", "Bosque Sombrío", 94));
        CAMBIOS.put("Cinderport", new Cambio("zona7", "Puerto Volcán", 72));
        CAMBIOS.put("Skymeadow", new Cambio("zona8", "Pradera Alta", 88));
        CAMBIOS.put("Crownspire", new Cambio("zona9", "Ciudad Corona", 138));
        CAMBIOS.put("Tidemark_Mall", new Cambio("mercado", "Centro Comercial", 93));
        CAMBIOS.put("Centro_Comercial", new Cambio("mercado", "Centro Comercial", 93));
        CAMBIOS.put("Gimnasio_de_Brock", new Cambio("gimnasio1", "Gimnasio de Brock", 69));
    }

    static void alDia(Datos d) {
        if (d.version >= VERSION) {
            return;
        }
        if (d.version < 2) {
            nombres(d);
        }
        if (d.version < 3) {
            gimnasios(d);
        }
        if (d.version < 5) {
            Mercado.preparar(d);
        }
        if (d.cupulas.containsKey("gimnasio1") && d.cupulas.containsKey("zona2")) {
            Lideres.colocar(d);
        }
        d.version = VERSION;
        Datos.cambio();
    }

    /** Dónde está el gimnasio de cada zona: x z, x z, altura. El gimnasio N abre el día N. */
    private static final int[][] GIMNASIOS = {{-54, 778, 54, 884, 69}, {-727, 529, -623, 631, 88}, {-912, 66, -806, 162, 108}, {-794, -796, -708, -706, 80},
            {-52, -1091, 52, -989, 123}, {626, -832, 730, -730, 94}, {945, -120, 1049, -18, 72}, {617, 523, 721, 625, 88}, {-52, -146, 52, -40, 138}};

    /** Las zonas se abren solo con la medalla anterior, sin importar el día; los gimnasios, uno cada día. */
    private static void gimnasios(Datos d) {
        if (!d.cupulas.containsKey("zona2")) {
            return;
        }
        d.cupulas.forEach((k, z) -> {
            if (k.startsWith("zona") || k.equals("mercado")) {
                z.dia = 1;
            }
        });
        for (int n = 1; n <= GIMNASIOS.length; n++) {
            int[] g = GIMNASIOS[n - 1];
            Datos.Cupula c = new Datos.Cupula();
            c.x0 = g[0];
            c.z0 = g[1];
            c.x1 = g[2];
            c.z1 = g[3];
            c.dia = n;
            c.suelo = g[4];
            d.cupulas.put("gimnasio" + n, c);
        }
        Axelismon.LOG.info("[Axelismon] Cada ciudad se abre con la medalla anterior y su gimnasio con su día");
    }

    private static void nombres(Datos d) {
        boolean preparada = d.lugares.containsKey("Bellwater") || d.cupulas.containsKey("Petalstep");
        if (preparada) {
            Map<String, Datos.Lugar> l = new LinkedHashMap<>();
            d.lugares.forEach((n, x) -> {
                Cambio c = CAMBIOS.get(n);
                x.premio = 0;
                x.titulo = c == null ? x.titulo : c.titulo;
                l.put(c == null ? n : c.clave, x);
            });
            d.lugares = l;
            Map<String, Datos.Cupula> q = new LinkedHashMap<>();
            d.cupulas.forEach((n, x) -> {
                Cambio c = CAMBIOS.get(n);
                if (c != null) {
                    x.titulo = c.titulo;
                    x.suelo = c.suelo;
                }
                q.put(c == null ? n : c.clave, x);
            });
            d.cupulas = q;
            d.jugadores.values().forEach(j -> {
                LinkedHashSet<String> s = new LinkedHashSet<>();
                j.descubiertos.forEach(n -> s.add(CAMBIOS.containsKey(n) ? CAMBIOS.get(n).clave : n));
                j.descubiertos = s;
            });
            d.sinCarteles = true;
            Axelismon.LOG.info("[Axelismon] La isla quedó al día: nombres en español, sin premio por llegar y sin carteles");
        }
    }
}
