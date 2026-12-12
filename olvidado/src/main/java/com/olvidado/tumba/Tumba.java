package com.olvidado.tumba;

import com.olvidado.Config;
import com.olvidado.Registro;
import com.olvidado.plat.Plat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * La tumba: al morir, todo lo que ibas a tirar queda guardado en una lápida donde caíste (cada cosa recuerda en qué lugar del
 * inventario iba, la armadura incluida) junto con tu experiencia. Solo tú la abres; al abrirla, todo vuelve a su lugar.
 */
public final class Tumba {
    /** Dónde quedó la tumba de cada jugador que acaba de morir (la experiencia y lo que tiren otros mods llegan un momento después). */
    private static final Map<UUID, BlockPos> RECIENTE = new HashMap<>();
    /** Solo para las pruebas del servidor: deja que el jugador de prueba tenga tumba. */
    public static boolean conFalso;

    private Tumba() {
    }

    /**
     * Al morir (antes de que Minecraft tire las cosas): todo el inventario pasa a la tumba, cada cosa con el lugar donde iba, y el
     * inventario queda vacío (así Minecraft ya no tira nada). En 26.x Minecraft tira el inventario directo al mundo, sin pasar por la
     * lista de cosas del evento, por eso se guarda aquí y no al final.
     */
    public static void murio(ServerPlayer p) {
        if (!Config.tumba || (!conFalso && com.olvidado.plat.JugadorPrueba.falso(p)) || guardaInventario((ServerLevel) p.level())) {
            return;
        }
        Inventory inv = p.getInventory();
        List<TumbaBE.Cosa> cosas = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && !seDesvanece(s)) {
                cosas.add(new TumbaBE.Cosa(i, s.copy()));
            }
        }
        if (cosas.isEmpty()) {
            return;
        }
        ServerLevel level = (ServerLevel) p.level();
        BlockPos pos = crear(level, p.blockPosition(), p.getUUID(), p.getGameProfile().getName(), cosas, p.getDirection());
        if (pos == null) {
            return; // no hubo lugar: las cosas caen como siempre
        }
        for (TumbaBE.Cosa c : cosas) {
            inv.setItem(c.lugar(), ItemStack.EMPTY);
        }
        RECIENTE.put(p.getUUID(), pos);
        Plat.msg(p, Component.translatable("olvidado.tumba.aqui", pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.GOLD), false);
    }

    /** Lo que todavía se iba a tirar (por ejemplo, cosas de otros mods): también a la tumba recién hecha. */
    public static void cosas(ServerPlayer p, java.util.Collection<ItemEntity> drops) {
        BlockPos pos = RECIENTE.remove(p.getUUID()); // (lo último que pasa al morir: después ya no hace falta recordarla)
        if (pos == null || drops.isEmpty() || !(p.level().getBlockEntity(pos) instanceof TumbaBE be)) {
            return;
        }
        for (ItemEntity ie : drops) {
            ItemStack s = ie.getItem().copy();
            if (!s.isEmpty()) {
                be.cosas.add(new TumbaBE.Cosa(-1, s));
            }
        }
        be.changed();
        drops.clear();
    }

    /** ¿Está activa la regla de conservar el inventario? (entonces no hace falta tumba). */
    private static boolean guardaInventario(ServerLevel level) {
        //#if MC >= 26.3
        //$$ return Boolean.TRUE.equals(level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY));
        //#else
        return level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY);
        //#endif
    }

    /** ¿Tiene la maldición de desaparecer? (esas cosas se pierden al morir, como siempre). */
    private static boolean seDesvanece(ItemStack s) {
        //#if MC >= 26.1
        //$$ return net.minecraft.world.item.enchantment.EnchantmentHelper.has(s, net.minecraft.world.item.enchantment.EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP);
        //#else
        return net.minecraft.world.item.enchantment.EnchantmentHelper.hasVanishingCurse(s);
        //#endif
    }

    /** La experiencia que iba a soltar: también a la tumba. Devuelve cuánta se queda afuera (0 si la guardó). */
    public static int experiencia(ServerPlayer p, int xp) {
        BlockPos pos = RECIENTE.get(p.getUUID());
        if (pos == null || xp <= 0) {
            return xp;
        }
        if (p.level().getBlockEntity(pos) instanceof TumbaBE be) {
            be.xp += xp;
            be.changed();
            return 0;
        }
        return xp;
    }

    /** Pone una tumba con esas cosas lo más cerca posible de {@code donde}. Devuelve dónde quedó (o null si no hubo lugar). */
    public static BlockPos crear(ServerLevel level, BlockPos donde, UUID dueno, String nombre, List<TumbaBE.Cosa> cosas, Direction mira) {
        BlockPos pos = lugar(level, donde);
        if (pos == null) {
            return null;
        }
        Direction f = mira.getAxis().isHorizontal() ? mira.getOpposite() : Direction.NORTH;
        level.setBlock(pos, Registro.TUMBA.get().defaultBlockState().setValue(TumbaBlock.FACING, f), 3);
        if (!(level.getBlockEntity(pos) instanceof TumbaBE be)) {
            return null;
        }
        be.dueno = dueno;
        be.nombre = nombre;
        be.cuando = System.currentTimeMillis();
        be.cosas.addAll(cosas);
        be.changed();
        return pos;
    }

    /** Un lugar libre para la tumba: donde cayó, o un poco más arriba (fuera de la lava y de los bloques), o abajo si no. */
    static BlockPos lugar(ServerLevel level, BlockPos donde) {
        int min = Plat.minY(level) + 1, max = Plat.maxY(level) - 2;
        boolean vacio = donde.getY() < min;
        BlockPos base = new BlockPos(donde.getX(), Math.max(min, Math.min(max, donde.getY())), donde.getZ());
        for (int dy = 0; dy <= 16; dy++) {
            BlockPos q = base.above(dy);
            if (q.getY() <= max && libre(level, q)) {
                if (vacio && level.getBlockState(q.below()).isAir()) {
                    level.setBlock(q.below(), Blocks.COBBLESTONE.defaultBlockState(), 3); // cayó al vacío: un bloque para pararse
                }
                return q;
            }
        }
        for (int dy = 1; dy <= 8; dy++) {
            BlockPos q = base.below(dy);
            if (q.getY() >= min && libre(level, q)) {
                return q;
            }
        }
        return null;
    }

    private static boolean libre(Level level, BlockPos q) {
        BlockState st = level.getBlockState(q);
        return (st.isAir() || st.canBeReplaced()) && !st.getFluidState().is(FluidTags.LAVA) && level.getBlockEntity(q) == null;
    }

    /** Clic derecho en la tumba. */
    static void abrir(ServerPlayer p, Level level, BlockPos pos, TumbaBE be) {
        boolean puede = !Config.tumbaSoloDueno || be.esDueno(p) || (p.isCreative() && Plat.isOp(p));
        if (!puede) {
            Plat.msg(p, Component.translatable("olvidado.tumba.ajena", be.nombre).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        int n = devolver(p, be);
        level.removeBlock(pos, false);
        level.playSound(null, pos, Registro.TUMBA_ABRIR.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        if (level instanceof ServerLevel sl) {
            // las almas suben con chispitas y un poco de humo (sin la nube grande de antes, que tapaba la vista)
            sl.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 12, 0.3, 0.4, 0.3, 0.02);
            sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 6, 0.25, 0.3, 0.25, 0.03);
            sl.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 6, 0.25, 0.1, 0.25, 0.01);
        }
        Plat.msg(p, Component.translatable("olvidado.tumba.recuperaste", n).withStyle(ChatFormatting.GREEN), true);
    }

    /** Le devuelve todo al jugador: cada cosa a su lugar si está libre (si no, a donde quepa o a sus pies). Devuelve cuántas cosas. */
    public static int devolver(Player p, TumbaBE be) {
        Inventory inv = p.getInventory();
        int n = 0;
        List<ItemStack> sobra = new ArrayList<>();
        for (TumbaBE.Cosa c : be.cosas) {
            n++;
            if (c.lugar() >= 0 && c.lugar() < inv.getContainerSize() && inv.getItem(c.lugar()).isEmpty()) {
                inv.setItem(c.lugar(), c.stack().copy());
            } else {
                sobra.add(c.stack().copy());
            }
        }
        for (ItemStack s : sobra) {
            Plat.give(p, s);
        }
        be.cosas.clear();
        if (be.xp > 0) {
            p.giveExperiencePoints(be.xp);
            be.xp = 0;
        }
        be.changed();
        return n;
    }

    public static void salio(UUID u) {
        RECIENTE.remove(u);
    }
}
