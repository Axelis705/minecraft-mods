package com.animalesvivos;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
//#if MC < 26.1
import net.minecraftforge.common.MinecraftForge;
//#endif

/** Conecta los animales con los eventos de Forge (1.20.1 y 26.x se registran distinto). */
public final class Eventos {
    private static long t;

    private Eventos() {
    }

    static void init() {
        //#if MC >= 26.1
        //$$ EntityJoinLevelEvent.BUS.addListener((java.util.function.Consumer<EntityJoinLevelEvent>) e -> Pollitos.aparecio(e.getEntity(), e.loadedFromDisk()));
        //$$ PlayerInteractEvent.EntityInteractSpecific.BUS.addListener((java.util.function.Consumer<PlayerInteractEvent.EntityInteractSpecific>) e ->
        //$$         Pollitos.alimentar(e.getEntity(), e.getTarget(), e.getEntity().getItemInHand(e.getHand())));
        //$$ PlayerEvent.ItemPickupEvent.BUS.addListener(e -> Gallinas.recogio(e.getEntity(), e.getStack()));
        //$$ TickEvent.ServerTickEvent.Post.BUS.addListener(e -> tick(e.server()));
        //$$ RegisterCommandsEvent.BUS.addListener(e -> Pruebas.registrar(e.getDispatcher()));
        //#else
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener((EntityJoinLevelEvent e) -> Pollitos.aparecio(e.getEntity(), e.loadedFromDisk()));
        bus.addListener((PlayerInteractEvent.EntityInteractSpecific e) -> Pollitos.alimentar(e.getEntity(), e.getTarget(),
                e.getEntity().getItemInHand(e.getHand())));
        bus.addListener((PlayerEvent.ItemPickupEvent e) -> Gallinas.recogio(e.getEntity(), e.getStack()));
        bus.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                tick(e.getServer());
            }
        });
        bus.addListener((RegisterCommandsEvent e) -> Pruebas.registrar(e.getDispatcher()));
        //#endif
    }

    private static void tick(MinecraftServer s) {
        t++;
        Tareas.tick(s);
        Gallinas.tick();
        Pollitos.empujar();
        for (ServerLevel l : s.getAllLevels()) {
            if (t % 5 == 0) {
                Pollitos.tick(l);
            }
            if (t % 10 == 0) {
                Ovejas.tick(l);
            }
            if (t % 20 == 0) {
                Bienvenida.tick(l);
            }
        }
    }
}
