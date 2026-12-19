package com.celular;

import com.celular.net.AppNet;
import com.celular.plat.Net;
import com.celular.plat.Plat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.Level;

/**
 * Para la app Sueño: el pronóstico de verdad (Minecraft decide de antemano cuándo empieza y termina la lluvia y la tormenta: lo
 * guarda en el mundo) y cuánto lleva el jugador sin dormir (la misma cuenta que usa el juego para mandar phantoms).
 */
public final class SuenoServidor {
    private SuenoServidor() {
    }

    public static void send(ServerPlayer p) {
        AppNet.SleepInfo i = new AppNet.SleepInfo();
        ServerLevel lvl = (ServerLevel) p.level();
        i.overworld = lvl.dimension() == Level.OVERWORLD;
        i.dayTime = Plat.dayTime(lvl);
        i.raining = lvl.isRaining();
        i.thundering = lvl.isThundering();
        try {
            //#if MC >= 26.1
            //$$ // en 26.x el clima se guarda en otro lugar: se busca por nombre
            //$$ Object data = Plat.server(p).getWorldData().overworldData();
            //$$ i.clear = (int) data.getClass().getMethod("getClearWeatherTime").invoke(data);
            //$$ i.rain = (int) data.getClass().getMethod("getRainTime").invoke(data);
            //$$ i.thunder = (int) data.getClass().getMethod("getThunderTime").invoke(data);
            //#else
            net.minecraft.world.level.storage.ServerLevelData data = (net.minecraft.world.level.storage.ServerLevelData) lvl.getLevelData();
            i.clear = data.getClearWeatherTime();
            i.rain = data.getRainTime();
            i.thunder = data.getThunderTime();
            //#endif
            i.weatherKnown = true;
        } catch (Throwable e) {
            i.weatherKnown = false;
        }
        i.insomnia = true;
        i.sinceRest = p.getStats().getValue(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
        i.sleeps = p.getStats().getValue(Stats.CUSTOM.get(Stats.SLEEP_IN_BED));
        i.playTime = p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
        Net.toPlayer(p, i);
    }
}
