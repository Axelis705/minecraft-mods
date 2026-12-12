package com.aldeanosvivos;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
//#if MC < 26.1
import net.minecraftforge.common.MinecraftForge;
//#endif

/** Conecta todo con los eventos de Forge (1.20.1 y 26.x se registran distinto). */
public final class Eventos {
    private static long t;
    private static MinecraftServer servidor;

    private Eventos() {
    }

    static void init() {
        //#if MC >= 26.1
        //$$ PlayerInteractEvent.EntityInteractSpecific.BUS.addListener((java.util.function.Predicate<PlayerInteractEvent.EntityInteractSpecific>) Eventos::clic);
        //$$ EntityJoinLevelEvent.BUS.addListener((java.util.function.Consumer<EntityJoinLevelEvent>) e -> {
        //$$     Globos.cargado(e.getEntity(), e.loadedFromDisk());
        //$$     Golem.cargado(e.getEntity(), e.loadedFromDisk());
        //$$ });
        //$$ TickEvent.ServerTickEvent.Post.BUS.addListener(e -> tick(e.server()));
        //$$ RegisterCommandsEvent.BUS.addListener(e -> Pruebas.registrar(e.getDispatcher()));
        //#else
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener((PlayerInteractEvent.EntityInteractSpecific e) -> {
            if (clic(e)) {
                e.setCanceled(true);
            }
        });
        bus.addListener((EntityJoinLevelEvent e) -> {
            Globos.cargado(e.getEntity(), e.loadedFromDisk());
            Golem.cargado(e.getEntity(), e.loadedFromDisk());
        });
        bus.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                tick(e.getServer());
            }
        });
        bus.addListener((RegisterCommandsEvent e) -> Pruebas.registrar(e.getDispatcher()));
        //#endif
    }

    /** Clic derecho a un niño (escondidas) o al golem (flores). Devuelve true si se encargó (y Minecraft ya no hace lo suyo). */
    private static boolean clic(PlayerInteractEvent.EntityInteractSpecific e) {
        if (Escondidas.clic(e.getEntity(), e.getTarget(), e.getHand()) || Golem.clic(e.getEntity(), e.getTarget(), e.getHand())) {
            e.setCancellationResult(InteractionResult.SUCCESS);
            return true;
        }
        return false;
    }

    private static void tick(MinecraftServer s) {
        if (s != servidor) {
            // otro mundo (en un jugador solo se puede salir y entrar a otro): nada de lo de antes sirve
            servidor = s;
            Escondidas.limpiar();
            Horizonte.limpiar();
            Golem.limpiar();
            Globos.limpiar();
        }
        t++;
        Tareas.tick(s);
        Globos.seguir();
        if (t % 5 == 0) {
            Globos.tick();
        }
        for (ServerLevel l : s.getAllLevels()) {
            Golem.quietos(l);
            if (t % 5 == 0) {
                Escondidas.tick(l);
                Golem.tick(l);
            }
            if (t % 20 == 0) {
                Horizonte.tick(l);
            }
            if (t % 100 == 0) {
                Escondidas.empezarSolos(l);
                Golem.empezar(l);
            }
        }
    }
}
