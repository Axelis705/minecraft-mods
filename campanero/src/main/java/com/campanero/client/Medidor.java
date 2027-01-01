package com.campanero.client;

import com.axeliscore.shaders.client.ShadersCore;
import com.campanero.Campanero;
import com.campanero.CampaneroMod;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.TickEvent;

/** Mide los FPS mientras se pelea y los deja en el registro ({@code CAMPANERO_FPS}): para saber qué tan pesado es en esa computadora. */
final class Medidor {
    private static int t, n, suma, peor, doceN, doceSuma, docePeor;

    private Medidor() {
    }

    static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || ++t % 20 != 0) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Campanero j = null;
        if (mc.level != null) {
            for (Entity x : mc.level.entitiesForRendering()) {
                if (x instanceof Campanero c && !c.dormido() && c.distanceTo(mc.player) < 64) {
                    j = c;
                }
            }
        }
        if (j != null) {
            int f = mc.getFps();
            suma += f;
            peor = n++ == 0 ? f : Math.min(peor, f);
            if (j.detenido()) {
                doceSuma += f;
                docePeor = doceN++ == 0 ? f : Math.min(docePeor, f);
            }
        } else if (n > 0) {
            if (n > 5) {
                CampaneroMod.LOGGER.info("CAMPANERO_FPS segundos={} promedio={} peor={} doce_promedio={} doce_peor={} pantalla={}x{} graficos={} shaders={} distancia={} limite={}", n,
                        suma / n, peor, doceN == 0 ? "-" : doceSuma / doceN, doceN == 0 ? "-" : docePeor, mc.getWindow().getWidth(), mc.getWindow().getHeight(),
                        mc.options.graphicsMode().get(), ShadersCore.activos() ? ShadersCore.CALIDADES[ShadersCore.calidad()] : "no", mc.options.renderDistance().get(),
                        mc.options.framerateLimit().get());
            }
            n = suma = peor = doceN = doceSuma = docePeor = 0;
        }
    }
}
