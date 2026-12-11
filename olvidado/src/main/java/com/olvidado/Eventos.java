package com.olvidado;

import com.olvidado.tumba.Tumba;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
//#if MC < 26.1
import net.minecraftforge.common.MinecraftForge;
//#endif

/** Conecta cada mejora con los eventos de Forge (en 1.20.1 y en 26.x se registran distinto; lo de adentro es igual). */
public final class Eventos {
    private Eventos() {
    }

    static void init() {
        Config.cargar();
        //#if MC >= 26.1
        //$$ PlayerInteractEvent.RightClickBlock.BUS.addListener((java.util.function.Predicate<PlayerInteractEvent.RightClickBlock>) Eventos::clicDerecho);
        //$$ PlayerInteractEvent.LeftClickBlock.BUS.addListener((java.util.function.Predicate<PlayerInteractEvent.LeftClickBlock>) Eventos::clicIzquierdo);
        //$$ PlayerInteractEvent.EntityInteractSpecific.BUS.addListener((java.util.function.Predicate<PlayerInteractEvent.EntityInteractSpecific>) Eventos::clicEntidad);
        //$$ BlockEvent.BreakEvent.BUS.addListener(e -> {
        //$$     if (romper(e)) {
        //$$         e.setResult(net.minecraftforge.common.util.Result.DENY);
        //$$     }
        //$$ });
        //$$ BlockEvent.FarmlandTrampleEvent.BUS.addListener((java.util.function.Predicate<BlockEvent.FarmlandTrampleEvent>) Eventos::pisar);
        //$$ LivingAttackEvent.BUS.addListener((java.util.function.Predicate<LivingAttackEvent>) e -> Mascotas.proteger(e.getEntity(), e.getSource()));
        //$$ LivingDeathEvent.BUS.addListener(Eventos::muerte);
        //$$ LivingDropsEvent.BUS.addListener(Eventos::cosas);
        //$$ LivingExperienceDropEvent.BUS.addListener(Eventos::experiencia);
        //$$ EntityJoinLevelEvent.BUS.addListener((java.util.function.Consumer<EntityJoinLevelEvent>) e -> Soportes.aparecio(e.getEntity(), e.loadedFromDisk()));
        //$$ TickEvent.ServerTickEvent.Post.BUS.addListener(e -> tick());
        //$$ PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(e -> salio(e.getEntity()));
        //$$ RegisterCommandsEvent.BUS.addListener(e -> Pruebas.registrar(e.getDispatcher()));
        //#else
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (clicDerecho(e)) {
                e.setCanceled(true);
            }
        });
        bus.addListener((PlayerInteractEvent.LeftClickBlock e) -> {
            if (clicIzquierdo(e)) {
                e.setCanceled(true);
            }
        });
        bus.addListener((PlayerInteractEvent.EntityInteractSpecific e) -> {
            if (clicEntidad(e)) {
                e.setCanceled(true);
            }
        });
        bus.addListener((BlockEvent.BreakEvent e) -> {
            if (!e.isCanceled() && romper(e)) {
                e.setCanceled(true);
            }
        });
        bus.addListener((BlockEvent.FarmlandTrampleEvent e) -> {
            if (pisar(e)) {
                e.setCanceled(true);
            }
        });
        bus.addListener((LivingAttackEvent e) -> {
            if (Mascotas.proteger(e.getEntity(), e.getSource())) {
                e.setCanceled(true);
            }
        });
        bus.addListener(Eventos::muerte);
        bus.addListener(Eventos::cosas);
        bus.addListener(Eventos::experiencia);
        bus.addListener((EntityJoinLevelEvent e) -> Soportes.aparecio(e.getEntity(), e.loadedFromDisk()));
        bus.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                tick();
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> salio(e.getEntity()));
        bus.addListener((RegisterCommandsEvent e) -> Pruebas.registrar(e.getDispatcher()));
        //#endif
    }

    private static boolean clicDerecho(PlayerInteractEvent.RightClickBlock e) {
        Player p = e.getEntity();
        Puertas.clic(p, e.getLevel(), e.getPos());
        Soportes.colocando(p, e.getLevel(), e.getPos());
        if (Cosecha.clic(p, e.getLevel(), e.getPos(), e.getHand())) {
            e.setCancellationResult(InteractionResult.SUCCESS);
            return true;
        }
        return false;
    }

    private static boolean clicIzquierdo(PlayerInteractEvent.LeftClickBlock e) {
        if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) {
            return false;
        }
        return Puertas.tocar(e.getEntity(), e.getLevel(), e.getPos());
    }

    private static boolean clicEntidad(PlayerInteractEvent.EntityInteractSpecific e) {
        if (Soportes.clic(e.getEntity(), e.getTarget(), e.getHand())) {
            e.setCancellationResult(InteractionResult.SUCCESS);
            return true;
        }
        return false;
    }

    private static boolean romper(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel sl)) {
            return false;
        }
        if (Losas.romper(sl, e.getPos(), e.getState(), e.getPlayer())) {
            return true;
        }
        Hojas.rompio(sl, e.getPos(), e.getState());
        return false;
    }

    private static boolean pisar(BlockEvent.FarmlandTrampleEvent e) {
        return Config.noPisarCultivos && e.getEntity() instanceof Player;
    }

    private static void muerte(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            Tumba.murio(p);
        }
    }

    private static void cosas(LivingDropsEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            Tumba.cosas(p, e.getDrops());
        }
    }

    private static void experiencia(LivingExperienceDropEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            e.setDroppedExperience(Tumba.experiencia(p, e.getDroppedExperience()));
        }
    }

    private static void tick() {
        Tareas.tick(null);
        Hojas.tick();
    }

    private static void salio(Player p) {
        Puertas.salio(p.getUUID());
        Mascotas.salio(p.getUUID());
        Tumba.salio(p.getUUID());
    }
}
