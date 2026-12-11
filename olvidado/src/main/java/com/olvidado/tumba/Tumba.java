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
    /** El inventario de cada jugador justo al morir (antes de que Minecraft lo tire), para saber dónde iba cada cosa. */
    private static final Map<UUID, ItemStack[]> FOTO = new HashMap<>();
    /** Dónde quedó la tumba de cada jugador que acaba de morir (la experiencia se tira un momento después). */
    private static final Map<UUID, BlockPos> RECIENTE = new HashMap<>();

    private Tumba() {
    }

    /** Al morir (antes de tirar las cosas). */
    public static void murio(ServerPlayer p) {
        if (!Config.tumba || p instanceof net.minecraftforge.common.util.FakePlayer) {
            return;
        }
        Inventory inv = p.getInventory();
        ItemStack[] foto = new ItemStack[inv.getContainerSize()];
        for (int i = 0; i < foto.length; i++) {
            foto[i] = inv.getItem(i).copy();
        }
        FOTO.put(p.getUUID(), foto);
    }

    /** Lo que Minecraft va a tirar: se guarda en la tumba (y ya no cae al suelo). */
    public static void cosas(ServerPlayer p, java.util.Collection<ItemEntity> drops) {
        ItemStack[] foto = FOTO.remove(p.getUUID());
        if (!Config.tumba || drops.isEmpty() || p instanceof net.minecraftforge.common.util.FakePlayer) {
            return;
        }
        boolean[] usado = new boolean[foto == null ? 0 : foto.length];
        List<TumbaBE.Cosa> cosas = new ArrayList<>();
        for (ItemEntity ie : drops) {
            ItemStack s = ie.getItem().copy();
            if (s.isEmpty()) {
                continue;
            }
            int lugar = -1;
            for (int i = 0; foto != null && i < foto.length; i++) {
                if (!usado[i] && ItemStack.matches(foto[i], s)) {
                    usado[i] = true;
                    lugar = i;
                    break;
                }
            }
            cosas.add(new TumbaBE.Cosa(lugar, s));
        }
        if (cosas.isEmpty()) {
            return;
        }
        ServerLevel level = (ServerLevel) p.level();
        BlockPos pos = crear(level, p.blockPosition(), p.getUUID(), p.getGameProfile().getName(), cosas, p.getDirection());
        if (pos == null) {
            return; // no hubo lugar: las cosas caen como siempre
        }
        drops.clear();
        RECIENTE.put(p.getUUID(), pos);
        Plat.msg(p, Component.translatable("olvidado.tumba.aqui", pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.GOLD), false);
    }

    /** La experiencia que iba a soltar: también a la tumba. Devuelve cuánta se queda afuera (0 si la guardó). */
    public static int experiencia(ServerPlayer p, int xp) {
        BlockPos pos = RECIENTE.remove(p.getUUID());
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
            sl.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 14, 0.3, 0.4, 0.3, 0.02);
            sl.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 10, 0.3, 0.2, 0.3, 0.01);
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
        FOTO.remove(u);
    }
}
