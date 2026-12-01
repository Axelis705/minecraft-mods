package com.axeliscocktails.proceso;

import com.axeliscocktails.Cocktails;
import com.axeliscocktails.bar.Orientado;
import com.axeliscocktails.bebida.Calidad;
import com.axeliscocktails.bebida.Licor;
import com.axeliscocktails.item.BebidaItem;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscocktails.registry.ModSounds;
import com.axeliscocktails.util.Util;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.fx.Efectos;
import com.axeliscore.plat.Plat;
import com.axeliscore.ui.InfoBlock;
import com.axeliscore.ui.InfoCard;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * Alambique de cobre: destila los fermentos (y el vino) en licores fuertes. Necesita fuego abajo (fogata encendida, fuego, lava, magma
 * o un horno prendido). Se le echan las botellas (y las hierbas para ginebra o absenta) y con la mano vacía empieza la destilación:
 * minijuego de mantener el fuego en su punto y cortar a tiempo la "cabeza" y la "cola" (lo de en medio es lo bueno). 2 botellas de
 * fermento dan 1 botella de licor.
 * <ul>
 *     <li>Fermento de caña → ron blanco · de agave → tequila blanco · de agave ahumado → mezcal · de papa → vodka · de grano → whisky.</li>
 *     <li>Fermento de grano + 2 bayas dulces → ginebra · + 2 mentas y 1 helecho → absenta.</li>
 *     <li>Vino (tinto, blanco o rosado) → brandy.</li>
 * </ul>
 */
public class AlambiqueBlock extends Orientado implements EntityBlock, InfoBlock {
    public static final String KEY_DESTILAR = Cocktails.MODID + ":destilar";

    public AlambiqueBlock(Properties props) {
        super(props, Shapes.or(Block.box(2, 0, 2, 14, 10, 14), Block.box(5, 10, 5, 11, 15, 11), Block.box(7, 13, 0, 9, 15, 6)));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AlambiqueBE(pos, state);
    }

    /** ¿Hay fuego abajo? */
    public static boolean fuego(BlockGetter l, BlockPos pos) {
        BlockState b = l.getBlockState(pos.below());
        if (b.is(BlockTags.CAMPFIRES)) {
            return b.getValue(CampfireBlock.LIT);
        }
        if (b.getBlock() instanceof AbstractFurnaceBlock) {
            return b.getValue(AbstractFurnaceBlock.LIT);
        }
        return b.is(Blocks.FIRE) || b.is(Blocks.SOUL_FIRE) || b.is(Blocks.LAVA) || b.is(Blocks.MAGMA_BLOCK);
    }

    /** Qué sale de lo que tiene (o null). */
    public static Licor destilado(AlambiqueBE be) {
        Licor base = null;
        int botellas = 0, bayas = 0, menta = 0, helecho = 0, otros = 0;
        for (ItemStack st : be.carga) {
            if (st.getItem() instanceof BebidaItem b) {
                if (base != null && b.licor != base && !(esVino(base) && esVino(b.licor))) {
                    return null;
                }
                base = b.licor;
                botellas += st.getCount();
            } else if (st.is(Items.SWEET_BERRIES)) {
                bayas += st.getCount();
            } else if (Plat.itemId(st.getItem()).equals("axelis_cocktails:menta")) {
                menta += st.getCount();
            } else if (st.is(Items.FERN)) {
                helecho += st.getCount();
            } else {
                otros++;
            }
        }
        if (base == null || otros > 0 || botellas < 1) {
            return null;
        }
        if (base == Licor.FERMENTO_GRANO && bayas >= 2 && menta == 0 && helecho == 0) {
            return Licor.GINEBRA;
        }
        if (base == Licor.FERMENTO_GRANO && menta >= 2 && helecho >= 1 && bayas == 0) {
            return Licor.ABSENTA;
        }
        if (bayas + menta + helecho > 0) {
            return null;
        }
        return switch (base) {
            case FERMENTO_CANA -> Licor.RON_BLANCO;
            case FERMENTO_AGAVE -> Licor.TEQUILA_BLANCO;
            case FERMENTO_AGAVE_AHUMADO -> Licor.MEZCAL;
            case FERMENTO_PAPA -> Licor.VODKA;
            case FERMENTO_GRANO -> Licor.WHISKY;
            case VINO_TINTO, VINO_BLANCO, VINO_ROSADO -> Licor.BRANDY;
            default -> null;
        };
    }

    private static boolean esVino(Licor l) {
        return l == Licor.VINO_TINTO || l == Licor.VINO_BLANCO || l == Licor.VINO_ROSADO;
    }

    private static boolean carga(ItemStack st) {
        if (st.getItem() instanceof BebidaItem b) {
            return b.licor.tipo == Licor.Tipo.FERMENTO || esVino(b.licor);
        }
        return st.is(Items.SWEET_BERRIES) || st.is(Items.FERN) || Plat.itemId(st.getItem()).equals("axelis_cocktails:menta");
    }

    @Override
    protected InteractionResult onUse(BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof AlambiqueBE be)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return Plat.ok(true);
        }
        ItemStack st = p.getItemInHand(hand);
        if (st.is(Items.GLASS_BOTTLE) && be.unidades > 0) {
            Licor l = Licor.porId(be.producto);
            if (l != null) {
                Util.gastarUno(p, st);
                Util.devolver(p, hand, BebidaItem.nueva(l, be.calidad));
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1F, 1.1F);
            }
            be.unidades--;
            if (be.unidades <= 0) {
                be.producto = "";
            }
            be.changed();
            return Plat.ok(false);
        }
        if (be.unidades > 0 && !st.isEmpty()) {
            Plat.msg(p, Component.translatable("axelis_cocktails.alambique.saca_primero"), true);
            return Plat.ok(false);
        }
        if (carga(st)) {
            int total = 0;
            for (ItemStack c : be.carga) {
                total += c.getItem() instanceof BebidaItem ? c.getCount() : 0;
            }
            if (be.carga.size() >= AlambiqueBE.LUGARES || (st.getItem() instanceof BebidaItem && total >= 4)) {
                Plat.msg(p, Component.translatable("axelis_cocktails.alambique.lleno"), true);
                return Plat.ok(false);
            }
            boolean junto = false;
            for (ItemStack c : be.carga) {
                if (!(c.getItem() instanceof BebidaItem) && Util.mismo(c, st)) {
                    c.grow(1);
                    junto = true;
                    break;
                }
            }
            if (!junto) {
                be.carga.add(st.copyWithCount(1));
            }
            boolean botellita = st.getItem() instanceof BebidaItem b && b.licor.tipo == Licor.Tipo.FERMENTO;
            Util.gastarUno(p, st);
            if (botellita) {
                Util.devolver(p, hand, new ItemStack(Items.GLASS_BOTTLE));
            }
            be.changed();
            level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.8F, 0.9F);
            return Plat.ok(false);
        }
        if (st.isEmpty()) {
            if (p.isShiftKeyDown() && !be.carga.isEmpty()) {
                Plat.give(p, be.carga.remove(be.carga.size() - 1));
                be.changed();
                return Plat.ok(false);
            }
            if (be.carga.isEmpty()) {
                Plat.msg(p, Component.translatable(be.unidades > 0 ? "axelis_cocktails.alambique.saca_botellas" : "axelis_cocktails.alambique.como"), true);
                return Plat.ok(false);
            }
            if (destilado(be) == null) {
                Plat.msg(p, Component.translatable("axelis_cocktails.alambique.sin_receta"), true);
                return Plat.ok(false);
            }
            if (!fuego(level, pos)) {
                Plat.msg(p, Component.translatable("axelis_cocktails.alambique.sin_fuego"), true);
                return Plat.ok(false);
            }
            be.destilandoHasta = level.getGameTime() + 400;
            be.changed();
            CompoundTag t = new CompoundTag();
            t.putInt("x", pos.getX());
            t.putInt("y", pos.getY());
            t.putInt("z", pos.getZ());
            t.putLong("n", level.getGameTime());
            PlayerStore.Sync.toPlayer((ServerPlayer) p, KEY_DESTILAR, t);
            return Plat.ok(false);
        }
        return InteractionResult.PASS;
    }

    /** Terminó el minijuego: salen los licores. */
    public static void terminar(ServerPlayer p, BlockPos pos, int estrellas) {
        Level level = p.level();
        if (p.distanceToSqr(Vec3.atCenterOf(pos)) > 49 || !(level.getBlockEntity(pos) instanceof AlambiqueBE be) || be.carga.isEmpty()) {
            return;
        }
        Licor sale = destilado(be);
        if (sale == null) {
            return;
        }
        int botellas = 0, suma = 0;
        for (ItemStack c : be.carga) {
            if (c.getItem() instanceof BebidaItem) {
                botellas += c.getCount();
                suma += Calidad.oTres(c) * c.getCount();
            }
        }
        float entra = botellas == 0 ? 3 : suma / (float) botellas;
        be.carga.clear();
        be.producto = sale.id;
        be.unidades = Math.max(1, (botellas + 1) / 2);
        be.calidad = Calidad.limitar(entra * 0.4F + estrellas * 0.6F);
        be.destilandoHasta = -1;
        be.changed();
        level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1F, 0.8F);
        Efectos.lanzar((ServerLevel) level, Cocktails.MODID + ":destilado", Vec3.atCenterOf(pos).add(0, 0.6, 0));
        Plat.msg(p, Component.translatable("axelis_cocktails.alambique.listo", be.unidades, Component.translatable("item.axelis_cocktails."
                + sale.itemId()), Calidad.linea(be.calidad)), true);
        com.axeliscocktails.Logros.evento(p, "destilar");
    }

    /** El minijuego se canceló: deja de humear. */
    public static void cancelar(ServerPlayer p, BlockPos pos) {
        if (p.level().getBlockEntity(pos) instanceof AlambiqueBE be) {
            be.destilandoHasta = -1;
            be.changed();
        }
    }

    /** Un corte a tiempo en el minijuego: suena el goteo. */
    public static void goteo(ServerPlayer p, BlockPos pos) {
        p.level().playSound(null, pos, ModSounds.GOTEO.get(), SoundSource.BLOCKS, 1F, 1F);
    }

    @Override
    protected void onPlayerBreak(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof AlambiqueBE be) {
            for (ItemStack st : be.carga) {
                Block.popResource(level, pos, st);
            }
            be.carga.clear();
        }
    }

    @Override
    public void axInfo(Level level, BlockPos pos, BlockState s, InfoCard card, boolean detail) {
        if (!(level.getBlockEntity(pos) instanceof AlambiqueBE be)) {
            return;
        }
        boolean f = fuego(level, pos);
        card.text(Component.translatable(f ? "axelis_cocktails.alambique.con_fuego" : "axelis_cocktails.alambique.sin_fuego"),
                f ? 0xFFFFB050 : 0xFF9AA0B0);
        if (be.unidades > 0) {
            Licor l = Licor.porId(be.producto);
            if (l != null) {
                card.icon(ModRegistry.stack(l.itemId()));
                card.bar(Component.translatable("item.axelis_cocktails." + l.itemId()), Math.min(1, be.unidades / 2F), l.color | 0xFF000000,
                        be.unidades + "");
                card.stars(Component.translatable("axelis_cocktails.tip.calidad"), be.calidad, 5);
            }
            card.hint(Component.translatable("axelis_cocktails.alambique.saca_botellas"));
            return;
        }
        for (ItemStack st : be.carga) {
            card.pair(st.getHoverName(), Component.literal("x" + st.getCount()));
        }
        Licor sale = destilado(be);
        if (sale != null) {
            card.divider();
            card.text(Component.translatable("axelis_cocktails.alambique.va_a", Component.translatable("item.axelis_cocktails." + sale.itemId())),
                    0xFF8EE08A);
            card.hint(Component.translatable(f ? "axelis_cocktails.alambique.pista_destilar" : "axelis_cocktails.alambique.sin_fuego"));
        } else {
            card.hint(Component.translatable(be.carga.isEmpty() ? "axelis_cocktails.alambique.como" : "axelis_cocktails.alambique.sin_receta"));
        }
    }
}
