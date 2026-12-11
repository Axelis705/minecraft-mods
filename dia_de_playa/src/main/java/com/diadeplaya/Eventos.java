package com.diadeplaya;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
//#if MC < 26.1
import net.minecraftforge.common.MinecraftForge;
//#endif

/** Conecta el dibujo con palo, las conchas de la playa y las pruebas con los eventos de Forge (1.20.1 y 26.x se registran distinto). */
public final class Eventos {
    private Eventos() {
    }

    static void init() {
        //#if MC >= 26.1
        //$$ PlayerInteractEvent.RightClickBlock.BUS.addListener((java.util.function.Predicate<PlayerInteractEvent.RightClickBlock>) Eventos::clic);
        //$$ BlockEvent.BreakEvent.BUS.addListener(Eventos::rompio);
        //$$ TickEvent.ServerTickEvent.Post.BUS.addListener(e -> tick(e.server()));
        //$$ PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(e -> { if (e.getEntity() instanceof ServerPlayer sp) Dibujo.soltar(sp); });
        //$$ RegisterCommandsEvent.BUS.addListener(e -> Pruebas.registrar(e.getDispatcher()));
        //#else
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (clic(e)) {
                e.setCanceled(true);
            }
        });
        bus.addListener(Eventos::rompio);
        bus.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                tick(e.getServer());
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) {
                Dibujo.soltar(sp);
            }
        });
        bus.addListener((RegisterCommandsEvent e) -> Pruebas.registrar(e.getDispatcher()));
        //#endif
    }

    /** Palo sobre la arena: dibujar (en los dos lados se cancela para que la mano haga el gesto; el dibujo lo hace el servidor). */
    private static boolean clic(PlayerInteractEvent.RightClickBlock e) {
        Player p = e.getEntity();
        if (e.getHand() != InteractionHand.MAIN_HAND || !Dibujo.esDibujo(p, e.getPos(), e.getHitVec().getDirection())) {
            return false;
        }
        if (p instanceof ServerPlayer sp && !e.getLevel().isClientSide()) {
            Dibujo.clic(sp, e.getPos());
        }
        e.setCancellationResult(InteractionResult.SUCCESS);
        return true;
    }

    /** Escarbando la arena de la playa a veces sale una concha. */
    private static void rompio(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel sl) || !Arena.es(e.getState()) || e.getPlayer() == null || e.getPlayer().getAbilities().instabuild) {
            return;
        }
        BlockPos pos = e.getPos();
        if (sl.getBiome(pos).is(BiomeTags.IS_BEACH) && sl.getRandom().nextInt(Config.conchaCada) == 0) {
            Block.popResource(sl, pos, new ItemStack(Registro.CONCHA.get()));
        }
    }

    private static void tick(net.minecraft.server.MinecraftServer s) {
        Tareas.tick(s);
        Dibujo.tick(s);
    }
}
