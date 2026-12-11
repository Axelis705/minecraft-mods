package com.dulcessuenos;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BedBlock;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerWakeUpEvent;
import net.minecraftforge.event.level.BlockEvent;
//#if MC < 26.1
import net.minecraftforge.common.MinecraftForge;
//#endif

/** Conecta la cama y los bostezos con los eventos de Forge (en 1.20.1 y 26.x se registran distinto). */
public final class Eventos {
    private Eventos() {
    }

    static void init() {
        Config.cargar();
        //#if MC >= 26.1
        //$$ PlayerWakeUpEvent.BUS.addListener(e -> Cama.desperto(e.getEntity()));
        //$$ PlayerInteractEvent.RightClickBlock.BUS.addListener((java.util.function.Predicate<PlayerInteractEvent.RightClickBlock>) Eventos::clic);
        //$$ BlockEvent.BreakEvent.BUS.addListener(e -> {
        //$$     if (e.getLevel() instanceof ServerLevel sl && e.getState().getBlock() instanceof BedBlock) {
        //$$         Cama.rota(sl, e.getPos());
        //$$     }
        //$$ });
        //$$ TickEvent.ServerTickEvent.Post.BUS.addListener(e -> tick(e.server()));
        //$$ PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(e -> Bostezo.salio(e.getEntity().getUUID()));
        //$$ RegisterCommandsEvent.BUS.addListener(e -> Pruebas.registrar(e.getDispatcher()));
        //#else
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener((PlayerWakeUpEvent e) -> Cama.desperto(e.getEntity()));
        bus.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (clic(e)) {
                e.setCanceled(true);
            }
        });
        bus.addListener((BlockEvent.BreakEvent e) -> {
            if (e.getLevel() instanceof ServerLevel sl && e.getState().getBlock() instanceof BedBlock) {
                Cama.rota(sl, e.getPos());
            }
        });
        bus.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                tick(e.getServer());
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> Bostezo.salio(e.getEntity().getUUID()));
        bus.addListener((RegisterCommandsEvent e) -> Pruebas.registrar(e.getDispatcher()));
        //#endif
    }

    private static boolean clic(PlayerInteractEvent.RightClickBlock e) {
        Player p = e.getEntity();
        if (e.getLevel().isClientSide() || !(e.getLevel().getBlockState(e.getPos()).getBlock() instanceof BedBlock)) {
            return false;
        }
        if (Cama.tender(p, e.getPos())) {
            e.setCancellationResult(InteractionResult.SUCCESS);
            return true;
        }
        return false;
    }

    private static void tick(net.minecraft.server.MinecraftServer s) {
        Tareas.tick(s);
        Bostezo.tick(s);
    }
}
