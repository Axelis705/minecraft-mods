package com.celular.xcraft;

import com.celular.Celular;
import com.celular.plat.Plat;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * De dónde salen las noticias de @NoticiasDelMundo: jugadores nuevos, muertes, logros, jefes derrotados, la primera vez en el Nether o
 * el End, los primeros diamantes, cada 10 días del mundo y las tormentas.
 */
@Mod.EventBusSubscriber(modid = Celular.MODID)
public final class XcraftEvents {
    private XcraftEvents() {
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            MinecraftServer s = Plat.server(p);
            Xcraft.ensure(s);
            Xcraft.rememberName(p);
            if (Xcraft.first(s, p.getUUID(), "joined")) {
                Xcraft.news(s, "minecraft:cake", true, "celular.xcraft.n.welcome", p.getScoreboardName());
            }
        }
    }

    @SubscribeEvent
    public static void onDeath(net.minecraftforge.event.entity.living.LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (dead.level().isClientSide()) {
            return;
        }
        if (dead instanceof ServerPlayer p) {
            String msg = e.getSource().getLocalizedDeathMessage(p).getString();
            Xcraft.news(Plat.server(p), "minecraft:skeleton_skull", false, "celular.xcraft.n.death", msg);
            return;
        }
        var key = ForgeRegistries.ENTITY_TYPES.getKey(dead.getType());
        String id = key == null ? "" : key.toString();
        String icon = switch (id) {
            case "minecraft:ender_dragon" -> "minecraft:dragon_head";
            case "minecraft:wither" -> "minecraft:nether_star";
            case "minecraft:warden" -> "minecraft:sculk_shrieker";
            case "minecraft:elder_guardian" -> "minecraft:sponge";
            default -> "";
        };
        if (!icon.isEmpty() && e.getSource().getEntity() instanceof ServerPlayer p) {
            Xcraft.news(Plat.server(p), icon, true, "celular.xcraft.n.boss", p.getScoreboardName(),
                    new Xcraft.Key(dead.getType().getDescriptionId()));
        }
    }

    @SubscribeEvent
    public static void onAdvancement(net.minecraftforge.event.entity.player.AdvancementEvent.AdvancementEarnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) {
            return;
        }
        try {
            //#if MC >= 1.20.2
            //$$ Object h = advancementOf(e);
            //$$ if (!(h instanceof net.minecraft.advancements.AdvancementHolder holder)) {
            //$$     return;
            //$$ }
            //$$ net.minecraft.advancements.DisplayInfo d = holder.value().display().orElse(null);
            //#else
            net.minecraft.advancements.DisplayInfo d = e.getAdvancement().getDisplay();
            //#endif
            if (d == null || !Boolean.TRUE.equals(call(d, "shouldAnnounceChat", "announceChat"))) {
                return;
            }
            Component title = (Component) call(d, "getTitle", "title");
            if (title == null) {
                return;
            }
            Object t = title.getContents() instanceof TranslatableContents tc ? new Xcraft.Key(tc.getKey()) : title.getString();
            Object ic = call(d, "getIcon", "icon");
            var k = ic instanceof ItemStack icon ? ForgeRegistries.ITEMS.getKey(icon.getItem()) : null;
            Xcraft.news(Plat.server(p), k == null ? "minecraft:knowledge_book" : k.toString(), false, "celular.xcraft.n.adv",
                    p.getScoreboardName(), t);
        } catch (Throwable ex) {
            Celular.LOGGER.debug("Xcraft: no se pudo leer el logro", ex);
        }
    }

    //#if MC >= 1.20.2
    //$$ /** El logro del evento (el nombre del método cambia entre versiones de Forge). */
    //$$ private static Object advancementOf(Object e) throws ReflectiveOperationException {
    //$$     for (String m : new String[] {"getAdvancement", "advancement"}) {
    //$$         try {
    //$$             return e.getClass().getMethod(m).invoke(e);
    //$$         } catch (NoSuchMethodException ignored) {
    //$$         }
    //$$     }
    //$$     return null;
    //$$ }
    //#endif

    /** Llama al primer método que exista (los nombres cambian entre versiones). */
    private static Object call(Object o, String... names) {
        for (String n : names) {
            try {
                return o.getClass().getMethod(n).invoke(o);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }

    private static int tick;

    /** Cada 2 segundos: Nether, End y diamonds por primera vez; días del mundo y tormentas. */
    public static void everyTick(MinecraftServer s) {
        if (++tick % 40 != 0) {
            return;
        }
        Xcraft.ensure(s);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            var dim = p.level().dimension();
            if (dim == net.minecraft.world.level.Level.NETHER && Xcraft.first(s, p.getUUID(), "nether")) {
                Xcraft.news(s, "minecraft:netherrack", false, "celular.xcraft.n.nether", p.getScoreboardName());
            } else if (dim == net.minecraft.world.level.Level.END && Xcraft.first(s, p.getUUID(), "end")) {
                Xcraft.news(s, "minecraft:end_stone", false, "celular.xcraft.n.end", p.getScoreboardName());
            }
            if (tick % 200 == 0 && hasDiamond(p) && Xcraft.first(s, p.getUUID(), "diamond")) {
                Xcraft.news(s, "minecraft:diamond", false, "celular.xcraft.n.diamond", p.getScoreboardName());
            }
        }
        ServerLevel ow = s.overworld();
        var w = Xcraft.world();
        long day = Plat.dayTime(ow) / 24000L + 1;
        if (!w.has("day")) {
            w.addProperty("day", day);
        } else if (day > w.get("day").getAsLong()) {
            w.addProperty("day", day);
            if (day % 10 == 0) {
                Xcraft.news(s, "minecraft:clock", false, "celular.xcraft.n.day", String.valueOf(day));
            }
        }
        boolean storm = ow.isThundering();
        boolean was = w.has("storm") && w.get("storm").getAsBoolean();
        if (storm != was) {
            w.addProperty("storm", storm);
            if (storm) {
                Xcraft.news(s, "minecraft:lightning_rod", false, "celular.xcraft.n.storm");
            }
        }
    }

    private static boolean hasDiamond(ServerPlayer p) {
        for (ItemStack st : Plat.mainAndOffhand(p.getInventory())) {
            if (st.is(Items.DIAMOND)) {
                return true;
            }
        }
        return false;
    }
}
