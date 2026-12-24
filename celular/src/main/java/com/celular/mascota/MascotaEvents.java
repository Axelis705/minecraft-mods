package com.celular.mascota;

import com.celular.Celular;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Lo que hacen los jugadores y cuenta para las misiones de su mascota: talar, minar, pescar, cazar, sembrar, dormir, criar y comer
 * (caminar se cuenta con las estadísticas, en {@link Mascotas#tick}).
 */
@Mod.EventBusSubscriber(modid = Celular.MODID)
public final class MascotaEvents {
    private MascotaEvents() {
    }

    //#if MC >= 26.1
    //$$ @SubscribeEvent
    //$$ public static void onServerTick(net.minecraftforge.event.TickEvent.ServerTickEvent.Post e) {
    //$$     Mascotas.tick(e.server());
    //$$     com.celular.cartas.Mesas.everyTick(e.server());
    //$$     com.celular.dibujo.Salas.everyTick(e.server());
    //$$     com.celular.draft.Subastas.everyTick(e.server());
    //$$     com.celular.xcraft.XcraftEvents.everyTick(e.server());
    //$$ }
    //#elif MC >= 1.21
    //$$ @SubscribeEvent
    //$$ public static void onServerTick(net.minecraftforge.event.TickEvent.ServerTickEvent.Post e) {
    //$$     Mascotas.tick(e.getServer());
    //$$     com.celular.cartas.Mesas.everyTick(e.getServer());
    //$$     com.celular.dibujo.Salas.everyTick(e.getServer());
    //$$     com.celular.draft.Subastas.everyTick(e.getServer());
    //$$     com.celular.xcraft.XcraftEvents.everyTick(e.getServer());
    //$$ }
    //#else
    @SubscribeEvent
    public static void onServerTick(net.minecraftforge.event.TickEvent.ServerTickEvent e) {
        if (e.phase == net.minecraftforge.event.TickEvent.Phase.END) {
            Mascotas.tick(e.getServer());
            com.celular.cartas.Mesas.everyTick(e.getServer());
            com.celular.dibujo.Salas.everyTick(e.getServer());
            com.celular.draft.Subastas.everyTick(e.getServer());
            com.celular.xcraft.XcraftEvents.everyTick(e.getServer());
        }
    }
    //#endif

    @SubscribeEvent
    public static void onBreak(net.minecraftforge.event.level.BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p) {
            BlockState st = e.getState();
            if (st.is(BlockTags.LOGS)) {
                Mascotas.count(p, "talar", 1);
            } else if (st.is(BlockTags.BASE_STONE_OVERWORLD) || st.is(BlockTags.BASE_STONE_NETHER) || isOre(st)) {
                Mascotas.count(p, "minar", 1);
            }
        }
    }

    /** Minerales de cualquier mod: el nombre del bloque termina en "_ore" (o es la chatarra antigua). */
    private static boolean isOre(BlockState st) {
        var k = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(st.getBlock());
        String path = k == null ? "" : k.getPath();
        return path.endsWith("_ore") || path.equals("ancient_debris");
    }

    @SubscribeEvent
    public static void onPlace(net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent e) {
        BlockState st = e.getPlacedBlock();
        if (e.getEntity() instanceof ServerPlayer p && (st.is(BlockTags.CROPS) || st.is(BlockTags.SAPLINGS)
                || st.getBlock() instanceof net.minecraft.world.level.block.CropBlock)) {
            Mascotas.count(p, "sembrar", 1);
        }
    }

    @SubscribeEvent
    public static void onFish(net.minecraftforge.event.entity.player.ItemFishedEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            Mascotas.count(p, "pescar", 1);
        }
    }

    @SubscribeEvent
    public static void onDeath(net.minecraftforge.event.entity.living.LivingDeathEvent e) {
        if (e.getEntity() instanceof Enemy && e.getSource().getEntity() instanceof ServerPlayer p) {
            Mascotas.count(p, "cazar", 1);
        }
    }

    @SubscribeEvent
    public static void onWake(net.minecraftforge.event.entity.player.PlayerWakeUpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Math.floorMod(com.celular.plat.Plat.dayTime(p.level()), 24000L) < 12000) {
            Mascotas.count(p, "dormir", 1);
        }
    }

    @SubscribeEvent
    public static void onBaby(net.minecraftforge.event.entity.living.BabyEntitySpawnEvent e) {
        if (e.getCausedByPlayer() instanceof ServerPlayer p) {
            Mascotas.count(p, "criar", 1);
        }
    }

    @SubscribeEvent
    public static void onEat(net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Finish e) {
        //#if MC >= 1.20.5
        //$$ boolean food = e.getItem().has(net.minecraft.core.component.DataComponents.FOOD);
        //#else
        boolean food = e.getItem().isEdible();
        //#endif
        if (e.getEntity() instanceof ServerPlayer p && food) {
            Mascotas.count(p, "comer", 1);
        }
    }
}
