package com.axeliscocktails.proceso;

import com.axeliscocktails.bar.Orientado;
import com.axeliscocktails.bebida.Calidad;
import com.axeliscocktails.bebida.Licor;
import com.axeliscocktails.item.BebidaItem;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscocktails.registry.ModSounds;
import com.axeliscocktails.util.Util;
import com.axeliscore.plat.Plat;
import com.axeliscore.ui.InfoBlock;
import com.axeliscore.ui.InfoCard;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Barril de roble: fermenta mostos (vino, sidra, fermentos), hace cerveza, macera licores y añeja destilados. Se le echa todo con clic
 * derecho (agua con cubeta), se cierra con Shift + clic con la mano vacía y se abre igual cuando terminó. Lo que sale se saca con botellas
 * vacías. Ver {@link Barricas}.
 */
public class BarrilBlock extends Orientado implements EntityBlock, InfoBlock {
    public static final BooleanProperty CERRADO = BooleanProperty.create("cerrado");

    public BarrilBlock(Properties props) {
        super(props, Block.box(0, 0, 0, 16, 16, 16));
        registerDefaultState(defaultBlockState().setValue(CERRADO, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(CERRADO);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BarrilBE(pos, state);
    }

    private static boolean ingrediente(ItemStack st) {
        String id = Plat.itemId(st.getItem());
        return st.is(Items.POTATO) || st.is(Items.SUGAR) || st.is(Items.HONEY_BOTTLE) || id.equals("axelis_cocktails:malta")
                || id.equals("axelis_cocktails:lupulo") || id.equals("axelis_cocktails:levadura") || id.equals("axelis_cocktails:granos_cafe")
                || id.equals("axelis_cocktails:naranja");
    }

    @Override
    protected InteractionResult onUse(BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof BarrilBE be)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return Plat.ok(true);
        }
        ItemStack st = p.getItemInHand(hand);
        if (be.cerrado) {
            if (st.isEmpty() && p.isShiftKeyDown()) {
                abrir(level, pos, s, be, p);
            } else {
                Plat.msg(p, Component.translatable("axelis_cocktails.barril.cerrado"), true);
            }
            return Plat.ok(false);
        }
        // sacar lo que salió
        if (st.is(Items.GLASS_BOTTLE) && be.unidades > 0) {
            Licor l = Licor.porId(be.producto);
            if (l != null) {
                Util.gastarUno(p, st);
                Util.devolver(p, hand, Calidad.poner(ModRegistry.stack(l.itemId()), be.calidad));
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1F, 0.9F);
            }
            be.unidades--;
            if (be.unidades <= 0) {
                be.producto = "";
            }
            be.changed();
            return Plat.ok(false);
        }
        if (be.unidades > 0 && !st.isEmpty()) {
            Plat.msg(p, Component.translatable("axelis_cocktails.barril.saca_primero"), true);
            return Plat.ok(false);
        }
        if (st.is(Items.WATER_BUCKET)) {
            if (!be.agua) {
                be.agua = true;
                be.changed();
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1F, 1F);
                if (!p.getAbilities().instabuild) {
                    p.setItemInHand(hand, new ItemStack(Items.BUCKET));
                }
            }
            return Plat.ok(false);
        }
        boolean botella = st.getItem() instanceof BebidaItem b && b.licor.tipo != Licor.Tipo.MEZCLADOR;
        if (botella || ingrediente(st)) {
            if (be.dentro.size() >= BarrilBE.LUGARES && !(ingrediente(st) && juntar(be, st, p) > 0)) {
                Plat.msg(p, Component.translatable("axelis_cocktails.barril.lleno"), true);
                return Plat.ok(false);
            }
            if (botella) {
                be.dentro.add(st.copyWithCount(1));
                boolean mosto = ((BebidaItem) st.getItem()).licor.tipo != Licor.Tipo.LICOR;
                Util.gastarUno(p, st);
                if (mosto) {
                    Util.devolver(p, hand, new ItemStack(Items.GLASS_BOTTLE));
                }
                level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.8F, 1F);
            } else if (juntar(be, st, p) == 0) {
                int n = p.isShiftKeyDown() ? st.getCount() : 1;
                be.dentro.add(st.copyWithCount(n));
                boolean miel = st.is(Items.HONEY_BOTTLE);
                if (!p.getAbilities().instabuild) {
                    st.shrink(n);
                }
                if (miel) {
                    Util.devolver(p, hand, new ItemStack(Items.GLASS_BOTTLE, n));
                }
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6F, 0.8F);
            }
            be.changed();
            return Plat.ok(false);
        }
        if (st.isEmpty()) {
            if (p.isShiftKeyDown()) {
                cerrar(level, pos, s, be, p);
            } else if (!be.dentro.isEmpty()) {
                Plat.give(p, be.dentro.remove(be.dentro.size() - 1));
                be.changed();
            } else if (be.unidades > 0) {
                Plat.msg(p, Component.translatable("axelis_cocktails.barril.saca_botellas"), true);
            } else {
                Plat.msg(p, Component.translatable("axelis_cocktails.barril.como"), true);
            }
            return Plat.ok(false);
        }
        return InteractionResult.PASS;
    }

    /** Si ya hay de ese ingrediente, lo suma ahí; devuelve cuántos sumó. */
    private static int juntar(BarrilBE be, ItemStack st, Player p) {
        for (ItemStack d : be.dentro) {
            if (Util.mismo(d, st) && d.getCount() < d.getMaxStackSize()) {
                int n = Math.min(d.getMaxStackSize() - d.getCount(), p.isShiftKeyDown() ? st.getCount() : 1);
                d.grow(n);
                boolean miel = st.is(Items.HONEY_BOTTLE);
                if (!p.getAbilities().instabuild) {
                    st.shrink(n);
                }
                if (miel) {
                    Plat.give(p, new ItemStack(Items.GLASS_BOTTLE, n));
                }
                return n;
            }
        }
        return 0;
    }

    private static void cerrar(Level level, BlockPos pos, BlockState s, BarrilBE be, Player p) {
        Barricas.Plan plan = Barricas.plan(be);
        if (plan == null) {
            Plat.msg(p, Component.translatable(be.dentro.isEmpty() ? "axelis_cocktails.barril.como" : "axelis_cocktails.barril.sin_receta"), true);
            return;
        }
        be.cerrado = true;
        be.desde = level.getGameTime();
        be.proceso = plan.proceso();
        be.changed();
        level.setBlock(pos, s.setValue(CERRADO, true), 3);
        level.playSound(null, pos, ModSounds.TAPA.get(), SoundSource.BLOCKS, 1F, 0.9F);
        Plat.msg(p, Component.translatable("axelis_cocktails.barril.cerrar." + plan.proceso(),
                Component.translatable("item.axelis_cocktails." + plan.producto().itemId())), true);
    }

    private static void abrir(Level level, BlockPos pos, BlockState s, BarrilBE be, Player p) {
        Barricas.Plan plan = Barricas.plan(be);
        long paso = level.getGameTime() - be.desde;
        if (plan != null && plan.ticks() > 0 && paso < plan.ticks()) {
            int min = (int) Math.ceil((plan.ticks() - paso) / 1200.0);
            Plat.msg(p, Component.translatable("axelis_cocktails.barril.falta", min), true);
            return;
        }
        if (plan == null || "anejar".equals(be.proceso)) {
            Barricas.anejar(be, paso);
        } else {
            be.dentro.clear();
            be.agua = false;
            be.producto = plan.producto().id;
            be.unidades = plan.unidades();
            be.calidad = plan.calidad();
            Plat.msg(p, Component.translatable("axelis_cocktails.barril.listo", plan.unidades(),
                    Component.translatable("item.axelis_cocktails." + plan.producto().itemId())), true);
            com.axeliscocktails.Logros.evento((net.minecraft.server.level.ServerPlayer) p, "barril");
        }
        be.cerrado = false;
        be.proceso = "";
        be.changed();
        level.setBlock(pos, s.setValue(CERRADO, false), 3);
        level.playSound(null, pos, ModSounds.TAPA.get(), SoundSource.BLOCKS, 1F, 1.2F);
    }

    @Override
    protected void onPlayerBreak(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BarrilBE be) {
            for (ItemStack st : be.dentro) {
                Block.popResource(level, pos, st);
            }
            be.dentro.clear();
        }
    }

    @Override
    public void axInfo(Level level, BlockPos pos, BlockState s, InfoCard card, boolean detail) {
        if (!(level.getBlockEntity(pos) instanceof BarrilBE be)) {
            return;
        }
        if (be.cerrado) {
            Barricas.Plan plan = Barricas.plan(be);
            long paso = level.getGameTime() - be.desde;
            if (plan != null) {
                card.icon(ModRegistry.stack(plan.producto().itemId()));
                card.text(Component.translatable("axelis_cocktails.barril.haciendo." + plan.proceso(),
                        Component.translatable("item.axelis_cocktails." + plan.producto().itemId())));
                if (plan.ticks() > 0) {
                    float f = Math.min(1, paso / (float) plan.ticks());
                    card.bar(Component.translatable("axelis_cocktails.info.avance"), f, 0xFFE0B050, f >= 1
                            ? Component.translatable("axelis_cocktails.info.listo").getString() : Math.round(f * 100) + "%");
                    card.hint(Component.translatable(f >= 1 ? "axelis_cocktails.barril.pista_abrir" : "axelis_cocktails.barril.pista_esperar"));
                } else {
                    card.pair(Component.translatable("axelis_cocktails.tip.anejado"), Component.translatable("axelis_cocktails.tip.dias",
                            paso / Barricas.DIA));
                    card.hint(Component.translatable("axelis_cocktails.barril.pista_anejar"));
                }
            }
            return;
        }
        if (be.unidades > 0) {
            Licor l = Licor.porId(be.producto);
            if (l != null) {
                card.icon(ModRegistry.stack(l.itemId()));
                card.bar(Component.translatable("item.axelis_cocktails." + l.itemId()), Math.min(1, be.unidades / 4F), l.color | 0xFF000000,
                        be.unidades + "");
                card.stars(Component.translatable("axelis_cocktails.tip.calidad"), be.calidad, 5);
            }
            card.hint(Component.translatable("axelis_cocktails.barril.saca_botellas"));
            return;
        }
        if (be.agua) {
            card.text(Component.translatable("axelis_cocktails.barril.con_agua"), 0xFF7FC8FF);
        }
        for (ItemStack st : be.dentro) {
            card.pair(st.getHoverName(), Component.literal("x" + st.getCount()));
        }
        Barricas.Plan plan = Barricas.plan(be);
        if (plan != null) {
            card.divider();
            card.text(Component.translatable("axelis_cocktails.barril.va_a." + plan.proceso(),
                    Component.translatable("item.axelis_cocktails." + plan.producto().itemId())), 0xFF8EE08A);
            card.hint(Component.translatable("axelis_cocktails.barril.pista_cerrar"));
        } else {
            card.hint(Component.translatable(be.dentro.isEmpty() ? "axelis_cocktails.barril.como" : "axelis_cocktails.barril.sin_receta"));
        }
    }
}
