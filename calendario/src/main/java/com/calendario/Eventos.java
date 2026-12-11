package com.calendario;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
//#if MC < 26.1
import net.minecraftforge.common.MinecraftForge;
//#endif

/** Conecta el calendario con los eventos de Forge (1.20.1 y 26.x se registran distinto). */
public final class Eventos {
    private Eventos() {
    }

    static void init() {
        //#if MC >= 26.1
        //$$ PlayerEvent.PlayerLoggedInEvent.BUS.addListener(e -> { if (e.getEntity() instanceof ServerPlayer sp) Cumples.entro(sp); });
        //$$ TickEvent.ServerTickEvent.Post.BUS.addListener(e -> tick(e.server()));
        //$$ RegisterCommandsEvent.BUS.addListener(e -> Comandos.registrar(e.getDispatcher()));
        //#else
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) {
                Cumples.entro(sp);
            }
        });
        bus.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                tick(e.getServer());
            }
        });
        bus.addListener((RegisterCommandsEvent e) -> Comandos.registrar(e.getDispatcher()));
        //#endif
    }

    private static void tick(MinecraftServer s) {
        Tareas.tick(s);
        Cumples.tick(s);
    }
}
