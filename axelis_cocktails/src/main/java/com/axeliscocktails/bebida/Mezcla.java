package com.axeliscocktails.bebida;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Qué sale de lo que hay en la coctelera: la receta exacta (o la más cercana para dar pistas). */
public final class Mezcla {
    /** {@code diferencia}: cuántas medidas de más o de menos; {@code faltan} y {@code sobran}: ingredientes que no van o faltan. */
    public record Resultado(Tragos.Trago trago, int diferencia, List<String> faltan, List<String> sobran) {
        public boolean exacta() {
            return diferencia == 0 && faltan.isEmpty() && sobran.isEmpty();
        }
    }

    private Mezcla() {
    }

    /** La receta con exactamente esos ingredientes (las cantidades pueden variar); si no hay, la mezcla rara. */
    public static Resultado buscar(Map<String, Integer> hay) {
        Resultado mejor = null;
        for (Tragos.Trago t : Tragos.cocteles()) {
            if (!t.receta().keySet().equals(hay.keySet())) {
                continue;
            }
            int d = 0;
            for (var e : t.receta().entrySet()) {
                d += Math.abs(e.getValue() - hay.getOrDefault(e.getKey(), 0));
            }
            if (mejor == null || d < mejor.diferencia()) {
                mejor = new Resultado(t, d, List.of(), List.of());
            }
        }
        return mejor != null ? mejor : new Resultado(Tragos.get(Tragos.RARA), 99, List.of(), List.of());
    }

    /** La receta que más se parece (para la pista "le falta..."); null si no se parece a nada. */
    public static Resultado parecida(Map<String, Integer> hay) {
        if (hay.isEmpty()) {
            return null;
        }
        Resultado mejor = null;
        int mejorPuntos = Integer.MIN_VALUE;
        for (Tragos.Trago t : Tragos.cocteles()) {
            int comunes = 0;
            List<String> faltan = new ArrayList<>(), sobran = new ArrayList<>();
            for (String k : t.receta().keySet()) {
                if (hay.containsKey(k)) {
                    comunes++;
                } else {
                    faltan.add(k);
                }
            }
            for (String k : hay.keySet()) {
                if (!t.receta().containsKey(k)) {
                    sobran.add(k);
                }
            }
            if (comunes == 0) {
                continue;
            }
            int puntos = comunes * 3 - faltan.size() - sobran.size() * 2;
            if (puntos > mejorPuntos) {
                int d = 0;
                for (var e : t.receta().entrySet()) {
                    d += Math.abs(e.getValue() - hay.getOrDefault(e.getKey(), 0));
                }
                mejorPuntos = puntos;
                mejor = new Resultado(t, d, faltan, sobran);
            }
        }
        return mejor;
    }
}
