package com.axelismon.serie;

import com.axelismon.Axelismon;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;

/** Pone al día una isla que ya se había preparado con una versión anterior: nombres en español, sin premio por llegar y sin carteles. */
final class Isla {
    private Isla() {
    }

    private static final int VERSION = 2;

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
        d.version = VERSION;
        Datos.cambio();
    }
}
