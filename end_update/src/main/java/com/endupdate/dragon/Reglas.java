package com.endupdate.dragon;

import com.axeliscore.combat.Combate;
import com.axeliscore.fx.Fx;
import com.axeliscore.plat.Plat;
import com.endupdate.EndUpdate;
import com.endupdate.Ver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.EndCrystalItem;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
//#if MC >= 26.1
//$$ import net.minecraftforge.common.util.Result;
//#else
import net.minecraftforge.eventbus.api.Event.Result;
//#endif
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Las reglas de la pelea, desde el tercer toque de la campana hasta que el dragón muere (o hasta que no queda nadie):
 * <ul>
 *     <li>En la isla del centro no se construye ni se rompe nada. Antes y después, sí.</li>
 *     <li>Nadie entra al End: el portal lo escupe. Quien cae ya no regresa a esa pelea.</li>
 * </ul>
 * En creativo no aplican.
 */
public final class Reglas {
    /** Hasta dónde llega la isla de la pelea. */
    private static final int RADIO = 200;
    /** Los que ya cayeron en esta pelea (para decirlo una sola vez). */
    private static final Set<UUID> CAIDOS = new HashSet<>();

    private Reglas() {
    }

    public static void registrar() {
        //#if MC >= 26.1
        //$$ PlayerInteractEvent.RightClickBlock.BUS.addListener((java.util.function.Consumer<PlayerInteractEvent.RightClickBlock>) Reglas::alPoner);
        //$$ PlayerInteractEvent.RightClickItem.BUS.addListener((java.util.function.Predicate<PlayerInteractEvent.RightClickItem>) e -> cubeta(e.getEntity(), e.getItemStack().getItem()));
        //$$ BlockEvent.EntityPlaceEvent.BUS.addListener((java.util.function.Predicate<BlockEvent.EntityPlaceEvent>) e -> e.getEntity() instanceof Player p && p.isAlive() && prohibido(p, e.getPos()));
        //$$ // (en 26.x no mira si se canceló: decide con el resultado)
        //$$ BlockEvent.BreakEvent.BUS.addListener((java.util.function.Consumer<BlockEvent.BreakEvent>) e -> {
        //$$     if (prohibido(e.getPlayer(), e.getPos())) {
        //$$         e.setResult(Result.DENY);
        //$$         decir(e.getPlayer());
        //$$     }
        //$$ });
        //$$ PlayerEvent.BreakSpeed.BUS.addListener((java.util.function.Consumer<PlayerEvent.BreakSpeed>) Reglas::alPicar);
        //$$ EntityTravelToDimensionEvent.BUS.addListener((java.util.function.Predicate<EntityTravelToDimensionEvent>) e -> rechaza(e.getEntity(), e.getDimension() == Level.END));
        //#else
        var bus = net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        bus.addListener(Reglas::alPoner);
        bus.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (cubeta(e.getEntity(), e.getItemStack().getItem())) {
                e.setCanceled(true);
            }
        });
        bus.addListener((BlockEvent.EntityPlaceEvent e) -> {
            if (e.getEntity() instanceof Player p && p.isAlive() && prohibido(p, e.getPos())) {
                e.setCanceled(true);
            }
        });
        bus.addListener((BlockEvent.BreakEvent e) -> {
            if (prohibido(e.getPlayer(), e.getPos())) {
                e.setCanceled(true);
                decir(e.getPlayer());
            }
        });
        bus.addListener(Reglas::alPicar);
        bus.addListener((EntityTravelToDimensionEvent e) -> {
            if (rechaza(e.getEntity(), e.getDimension() == Level.END)) {
                e.setCanceled(true);
            }
        });
        //#endif
    }

    // ------------------------------------------------------------------ no se construye

    /** ¿Hay pelea en este mundo? (sirve igual en el servidor y en el cliente: así ni siquiera parpadea el bloque) */
    public static boolean peleando(Level l) {
        if (l.dimension() != Level.END) {
            return false;
        }
        AABB isla = new AABB(-RADIO, -64, -RADIO, RADIO, 320, RADIO);
        return !l.getEntitiesOfClass(Guardian.class, isla, g -> g.isAlive() && g.deathTime <= 0).isEmpty()
                || !l.getEntitiesOfClass(Campana.class, isla, c -> c.toques() >= Campana.PIDE).isEmpty();
    }

    /** (A quien acaba de morir no se le detiene nada: su lápida o su cuerpo, de otros mods, sí se puede poner.) */
    private static boolean prohibido(Player p, BlockPos q) {
        return p != null && !p.isCreative() && !p.isSpectator() && Math.hypot(q.getX(), q.getZ()) < RADIO && peleando(p.level());
    }

    /** ¿Con esto se pone algo en el mundo? */
    private static boolean pone(Item i) {
        return i instanceof BlockItem || i instanceof BucketItem || i instanceof EndCrystalItem || i instanceof FlintAndSteelItem || i instanceof FireChargeItem;
    }

    private static void alPoner(PlayerInteractEvent.RightClickBlock e) {
        // (solo se detiene lo de poner: si el bloque es comida, se puede seguir comiendo)
        if (pone(e.getItemStack().getItem()) && prohibido(e.getEntity(), e.getPos())) {
            e.setUseItem(Result.DENY);
            decir(e.getEntity());
        }
    }

    private static boolean cubeta(Player p, Item i) {
        if (i instanceof BucketItem && prohibido(p, p.blockPosition())) {
            decir(p);
            return true;
        }
        return false;
    }

    private static void alPicar(PlayerEvent.BreakSpeed e) {
        if (prohibido(e.getEntity(), e.getEntity().blockPosition())) {
            e.setNewSpeed(0);
            if (e.getEntity().tickCount % 20 == 0) {
                decir(e.getEntity());
            }
        }
    }

    private static void decir(Player p) {
        if (!p.level().isClientSide()) {
            Plat.msg(p, Component.translatable("end_update.regla.construir"), true);
        }
    }

    // ------------------------------------------------------------------ no se entra

    /** Los que siguen en pie en el End. */
    static int vivos(ServerLevel l) {
        int n = 0;
        for (ServerPlayer p : l.players()) {
            if (p.isAlive() && !p.isSpectator()) {
                n++;
            }
        }
        return n;
    }

    private static boolean rechaza(Entity e, boolean alEnd) {
        if (!alEnd || !(e instanceof ServerPlayer p) || p.isCreative() || p.isSpectator() || !EndUpdate.dragonNuevo()) {
            return false;
        }
        ServerLevel aqui = (ServerLevel) p.level(), fin = aqui.getServer().getLevel(Level.END);
        BlockPos portal = portal(aqui, p.blockPosition());
        if (fin == null || fin == aqui || portal == null) {
            return false;               // (llegó de otra forma: un comando)
        }
        Guardian g = Pelea.vivo(fin);
        Campana c = Pelea.campana(fin);
        if (g == null && (c == null || c.toques() < Campana.PIDE)) {
            return false;
        }
        int n = vivos(fin);
        if (n == 0) {
            // ya no queda nadie adentro: la pelea se acabó, que pase
            if (g != null) {
                Pelea.reiniciar(g, fin);
            }
            return false;
        }
        p.setPortalCooldown();
        aqui.getServer().execute(() -> escupir(aqui, p, portal, n));
        return true;
    }

    private static BlockPos portal(ServerLevel l, BlockPos p) {
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
            if (l.getBlockState(q).is(Blocks.END_PORTAL)) {
                return q.immutable();
            }
        }
        return null;
    }

    /** El portal no lo deja pasar: lo avienta a un lugar firme junto a él (debajo de esos portales suele haber lava). */
    private static void escupir(ServerLevel l, ServerPlayer p, BlockPos portal, int adentro) {
        p.setDeltaMovement(Vec3.ZERO);
        BlockPos mejor = null;
        double cerca = 1e9;
        for (BlockPos q : BlockPos.betweenClosed(portal.offset(-6, -2, -6), portal.offset(6, 4, 6))) {
            BlockPos abajo = q.below();
            double d = q.distToCenterSqr(p.position());
            if (d < cerca && d > 1 && l.getBlockState(abajo).isFaceSturdy(l, abajo, Direction.UP) && libre(l, q) && libre(l, q.above())) {
                cerca = d;
                mejor = q.immutable();
            }
        }
        l.sendParticles(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 60, 0.4, 0.8, 0.4, 0.25);
        if (mejor != null) {
            Vec3 c = Vec3.atBottomCenterOf(mejor);
            Ver.llevar(p, l, c.x, c.y + 0.1, c.z, Combate.giro(c, Vec3.atCenterOf(portal)), 12);
            Plat.push(p, 0, 0.32, 0);
        } else {
            Plat.push(p, 0, 1.1, 0);
        }
        p.fallDistance = 0;
        l.sendParticles(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 40, 0.3, 0.8, 0.3, 0.1);
        Combate.sonido(l, p.position(), "end_update:campana.sorda", 1.6F, 0.8F);
        Combate.sonido(l, p.position(), "end_update:nova.onda", 1.2F, 1.3F);
        Fx.shake(p, 0.7F, 14);
        Fx.titleAxelis(p, Component.translatable("end_update.regla.portal"), Component.translatable("end_update.regla.portal.abajo", adentro), 0xFF5A6E);
    }

    private static boolean libre(ServerLevel l, BlockPos q) {
        var b = l.getBlockState(q);
        return b.getFluidState().isEmpty() && b.getCollisionShape(l, q).isEmpty() && !b.is(Blocks.END_PORTAL) && !b.is(Blocks.FIRE);
    }

    // ------------------------------------------------------------------ los avisos

    /** Con el primer toque: quiénes van a pelear y qué va a pasar. Todavía se puede ir quien no quiera. */
    static void anunciar(ServerLevel l) {
        CAIDOS.clear();
        java.util.List<String> quienes = new java.util.ArrayList<>();
        for (ServerPlayer p : l.players()) {
            if (p.isAlive() && !p.isSpectator() && Math.hypot(p.getX(), p.getZ()) < 300) {
                quienes.add(p.getName().getString());
            }
        }
        int n = quienes.size();
        for (ServerPlayer p : l.players()) {
            Fx.titleAxelis(p, n == 1 ? Component.translatable("end_update.regla.empieza.uno") : Component.translatable("end_update.regla.empieza", n),
                    Component.translatable("end_update.regla.empieza.abajo"), 0xC79BFF);
            if (n > 1) {
                Plat.msg(p, Component.translatable("end_update.regla.quienes", String.join(", ", quienes)).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), false);
            }
            if (n > 1 && Espectador.activo()) {
                Plat.msg(p, Component.translatable("end_update.regla.mira").withStyle(net.minecraft.ChatFormatting.GRAY), false);
            }
            Plat.msg(p, Component.translatable("end_update.regla.lista").withStyle(net.minecraft.ChatFormatting.GRAY), false);
        }
    }

    /** Alguien cayó: los que siguen se enteran, una sola vez. */
    static void cayo(ServerLevel l, ServerPlayer p) {
        if (!CAIDOS.add(p.getUUID())) {
            return;
        }
        int n = vivos(l);
        for (ServerPlayer q : l.players()) {
            if (q != p && n > 0) {
                Plat.msg(q, Component.translatable("end_update.regla.cayo", p.getName(), n).withStyle(net.minecraft.ChatFormatting.RED), false);
            }
        }
    }

    static void empezar() {
        CAIDOS.clear();
        Espectador.empieza();
    }
}
