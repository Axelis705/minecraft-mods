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
    //$$ }
    //#elif MC >= 1.21
    //$$ @SubscribeEvent
    //$$ public static void onServerTick(net.minecraftforge.event.TickEvent.ServerTickEvent.Post e) {
    //$$     Mascotas.tick(e.getServer());
    //$$ }
    //#else
    @SubscribeEvent
    public static void onServerTick(net.minecraftforge.event.TickEvent.ServerTickEvent e) {
        if (e.phase == net.minecraftforge.event.TickEvent.Phase.END) {
            Mascotas.tick(e.getServer());
        }
    }
    //#endif

    @SubscribeEvent
    public static void onBreak(net.minecraftforge.event.level.BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p) {
            BlockState st = e.getState();
            if (st.is(BlockTags.LOGS)) {
                Mascotas.count(p, "talar", 1);
            } else if (st.is(BlockTags.BASE_STONE_OVERWORLD) || st.is(BlockTags.BASE_STONE_NETHER) || st.is(BlockTags.COAL_ORES)
                    || st.is(BlockTags.IRON_ORES) || st.is(BlockTags.COPPER_ORES) || st.is(BlockTags.GOLD_ORES) || st.is(BlockTags.DIAMOND_ORES)
                    || st.is(BlockTags.REDSTONE_ORES) || st.is(BlockTags.LAPIS_ORES) || st.is(BlockTags.EMERALD_ORES)) {
                Mascotas.count(p, "minar", 1);
            }
        }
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
        if (e.getEntity() instanceof ServerPlayer p && p.level().isDay()) {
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
