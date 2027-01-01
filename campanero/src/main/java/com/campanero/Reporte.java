package com.campanero;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Lo que pasó en una pelea, para afinarla: sale en el chat de los operadores y en el registro ({@code CAMPANERO_REPORTE}). */
final class Reporte {
    private final Map<String, int[]> golpes = new TreeMap<>();
    private final Map<String, Integer> muertes = new TreeMap<>();
    private final long empezo;
    int doce, rotas, campanadas;

    Reporte(long tick) {
        empezo = tick;
    }

    /** Un golpe suyo entró: de qué ataque y cuánta vida (en décimas) quitó. */
    void golpe(String de, float quito, boolean mato) {
        int[] g = golpes.computeIfAbsent(de, k -> new int[2]);
        g[0]++;
        g[1] += Math.round(quito * 10);
        if (mato) {
            muertes.merge(de, 1, Integer::sum);
        }
    }

    void salir(Campanero j, String como) {
        long s = (j.level().getGameTime() - empezo) / 20;
        List<String> l = new ArrayList<>();
        golpes.forEach((k, v) -> l.add(k + " x" + v[0] + " (" + String.format(Locale.ROOT, "%.1f", v[1] / 20F) + " corazones)"));
        String a = "fin=" + como + " duro=" + s / 60 + "m" + s % 60 + "s fase=" + (j.fase() + 1) + " vida=" + Math.round(j.getHealth()) + "/" + Math.round(j.getMaxHealth())
                + " campanadas=" + campanadas + " doce=" + doce + " rotas=" + rotas;
        CampaneroMod.LOGGER.info("CAMPANERO_REPORTE {} golpes={} muertes={}", a, l, muertes);
        for (var p : j.level().players()) {
            if (p instanceof ServerPlayer sp && sp.hasPermissions(2) && sp.distanceTo(j) < 96) {
                sp.sendSystemMessage(Component.translatable("campanero.reporte", s / 60, s % 60, j.fase() + 1, campanadas, rotas, doce).withStyle(ChatFormatting.GOLD));
                sp.sendSystemMessage(Component.literal(l.isEmpty() ? "-" : String.join(", ", l)).withStyle(ChatFormatting.GRAY));
            }
        }
    }
}
