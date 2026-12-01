package com.axeliscocktails.proceso;

import com.axeliscocktails.Cocktails;
import com.axeliscocktails.bebida.Calidad;
import com.axeliscocktails.bebida.Licor;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscocktails.registry.ModSounds;
import com.axeliscocktails.util.Util;
import com.axeliscore.block.CoreBlock;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Tina de pisar: se llena con fruta (uvas, manzanas, caña o agave cocido), se pisa al ritmo (minijuego: cada golpe el jugador brinca y
 * la fruta salpica) y sale mosto, que se saca con botellas vacías. Pisar bien sube la calidad. Uvas tintas y blancas juntas dan rosado.
 */
public class TinaBlock extends CoreBlock implements EntityBlock, InfoBlock {
    public static final String KEY_PISAR = Cocktails.MODID + ":pisar";
    private static final VoxelShape FORMA = Shapes.or(Block.box(0, 0, 0, 16, 2, 16), Block.box(0, 2, 0, 2, 11, 16), Block.box(14, 2, 0, 16, 11, 16),
            Block.box(2, 2, 0, 14, 11, 2), Block.box(2, 2, 14, 14, 11, 16));

    public TinaBlock(Properties props) {
        super(props);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return FORMA;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TinaBE(pos, state);
    }

    /** Qué tipo de fruta es para la tina (o null si no va). */
    public static String fruta(ItemStack st) {
        if (st.is(Items.APPLE)) {
            return "manzana";
        }
        if (st.is(Items.SUGAR_CANE)) {
            return "cana";
        }
        String id = Plat.itemId(st.getItem());
        return switch (id) {
            case "axelis_cocktails:uva_roja" -> "uva_roja";
            case "axelis_cocktails:uva_blanca" -> "uva_blanca";
            case "axelis_cocktails:agave_cocido" -> "agave_cocido";
            case "axelis_cocktails:agave_ahumado" -> "agave_ahumado";
            default -> null;
        };
    }

    /** El mosto que sale de cada fruta. */
    public static Licor mosto(String fruta) {
        return switch (fruta) {
            case "uva_roja" -> Licor.MOSTO_TINTO;
            case "uva_blanca" -> Licor.MOSTO_BLANCO;
            case "uva_mezcla" -> Licor.MOSTO_ROSADO;
            case "manzana" -> Licor.MOSTO_MANZANA;
            case "cana" -> Licor.GUARAPO;
            case "agave_cocido" -> Licor.MOSTO_AGAVE;
            case "agave_ahumado" -> Licor.MOSTO_AGAVE_AHUMADO;
            default -> null;
        };
    }

    @Override
    protected InteractionResult onUse(BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof TinaBE be)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return Plat.ok(true);
        }
        ItemStack st = p.getItemInHand(hand);
        // sacar mosto
        if (st.is(Items.GLASS_BOTTLE)) {
            if (be.unidades <= 0) {
                Plat.msg(p, Component.translatable("axelis_cocktails.tina.sin_mosto"), true);
                return Plat.ok(false);
            }
            Licor m = Licor.porId(be.mosto);
            if (m != null) {
                ItemStack b = Calidad.poner(ModRegistry.stack(m.itemId()), be.calidad);
                Util.gastarUno(p, st);
                Util.devolver(p, hand, b);
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1F, 1F);
            }
            be.unidades--;
            if (be.unidades <= 0) {
                be.mosto = "";
            }
            be.changed();
            return Plat.ok(false);
        }
        // echar fruta
        String f = fruta(st);
        if (f != null) {
            if (be.unidades > 0) {
                Plat.msg(p, Component.translatable("axelis_cocktails.tina.saca_mosto"), true);
                return Plat.ok(false);
            }
            String junta = be.fruta.isEmpty() ? f : be.fruta.equals(f) ? f
                    : (be.fruta.startsWith("uva") && f.startsWith("uva")) ? "uva_mezcla" : null;
            if (junta == null) {
                Plat.msg(p, Component.translatable("axelis_cocktails.tina.no_mezclar"), true);
                return Plat.ok(false);
            }
            int cabe = TinaBE.MAXIMO - be.cantidad;
            if (cabe <= 0) {
                Plat.msg(p, Component.translatable("axelis_cocktails.tina.llena"), true);
                return Plat.ok(false);
            }
            int n = Math.min(cabe, p.isShiftKeyDown() ? st.getCount() : 1);
            int c = Calidad.oTres(st);
            be.fruta = junta;
            be.cantidad += n;
            be.sumaCalidad += c * n;
            if (!p.getAbilities().instabuild) {
                st.shrink(n);
            }
            be.changed();
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PLACE, SoundSource.BLOCKS, 1F, 0.8F);
            return Plat.ok(false);
        }
        if (st.isEmpty()) {
            if (be.cantidad <= 0) {
                Plat.msg(p, Component.translatable(be.unidades > 0 ? "axelis_cocktails.tina.saca_mosto" : "axelis_cocktails.tina.como"), true);
                return Plat.ok(false);
            }
            CompoundTag t = new CompoundTag();
            t.putInt("x", pos.getX());
            t.putInt("y", pos.getY());
            t.putInt("z", pos.getZ());
            t.putInt("golpes", 8 + be.cantidad / 2);
            t.putString("fruta", be.fruta);
            t.putLong("n", level.getGameTime());
            PlayerStore.Sync.toPlayer((ServerPlayer) p, KEY_PISAR, t);
            return Plat.ok(false);
        }
        return InteractionResult.PASS;
    }

    /** Un golpe del minijuego: suena y salpica (lo ven todos). */
    public static void pisada(ServerPlayer p, BlockPos pos, boolean bien) {
        Level level = p.level();
        if (p.distanceToSqr(Vec3.atCenterOf(pos)) > 25 || !(level.getBlockEntity(pos) instanceof TinaBE be) || be.cantidad <= 0) {
            return;
        }
        long ahora = level.getGameTime();
        if (ahora - be.pisadaEn < 2) {
            return;
        }
        be.pisadaEn = ahora;
        be.changed();
        level.playSound(null, pos, ModSounds.PISAR.get(), SoundSource.BLOCKS, bien ? 1F : 0.7F, 0.85F + level.getRandom().nextFloat() * 0.3F);
        String ef = switch (be.fruta) {
            case "uva_roja" -> ":pisada_tinto";
            case "uva_mezcla" -> ":pisada_rosado";
            case "uva_blanca", "cana" -> ":pisada_blanco";
            default -> ":pisada_ambar";
        };
        Efectos.lanzar((ServerLevel) level, Cocktails.MODID + ef, Vec3.atCenterOf(pos).add(0, 0.2, 0));
    }

    /** Terminó el minijuego: la fruta se vuelve mosto. */
    public static void terminar(ServerPlayer p, BlockPos pos, int estrellas) {
        Level level = p.level();
        if (p.distanceToSqr(Vec3.atCenterOf(pos)) > 36 || !(level.getBlockEntity(pos) instanceof TinaBE be) || be.cantidad <= 0) {
            return;
        }
        Licor m = mosto(be.fruta);
        if (m == null) {
            return;
        }
        float frutaCal = be.sumaCalidad / (float) be.cantidad;
        be.mosto = m.id;
        be.unidades = Math.max(1, be.cantidad / 2);
        be.calidad = Calidad.limitar(frutaCal * 0.6F + estrellas * 0.4F);
        be.fruta = "";
        be.cantidad = 0;
        be.sumaCalidad = 0;
        be.changed();
        level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1F, 0.7F);
        Plat.msg(p, Component.translatable("axelis_cocktails.tina.listo", be.unidades, Component.translatable("item.axelis_cocktails." + m.itemId()),
                Calidad.linea(be.calidad)), true);
        com.axeliscocktails.Logros.evento(p, "pisar");
    }

    @Override
    protected void onPlayerBreak(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof TinaBE be && be.cantidad > 0) {
            ItemStack f = switch (be.fruta) {
                case "manzana" -> new ItemStack(Items.APPLE, be.cantidad);
                case "cana" -> new ItemStack(Items.SUGAR_CANE, be.cantidad);
                case "uva_mezcla" -> ModRegistry.stack("uva_roja").copyWithCount(be.cantidad);
                default -> ModRegistry.stack(be.fruta).copyWithCount(be.cantidad);
            };
            Block.popResource(level, pos, f);
        }
    }

    @Override
    public void axInfo(Level level, BlockPos pos, BlockState s, InfoCard card, boolean detail) {
        if (!(level.getBlockEntity(pos) instanceof TinaBE be)) {
            return;
        }
        if (be.unidades > 0) {
            Licor m = Licor.porId(be.mosto);
            if (m != null) {
                card.icon(ModRegistry.stack(m.itemId()));
                card.bar(Component.translatable("item.axelis_cocktails." + m.itemId()), be.unidades / 8F, m.color | 0xFF000000,
                        be.unidades + "");
                card.stars(Component.translatable("axelis_cocktails.tip.calidad"), be.calidad, 5);
            }
            card.hint(Component.translatable("axelis_cocktails.tina.pista_botella"));
        } else if (be.cantidad > 0) {
            card.bar(Component.translatable("axelis_cocktails.tina.fruta." + be.fruta), be.cantidad / (float) TinaBE.MAXIMO, 0xFF9A4ACF,
                    be.cantidad + "/" + TinaBE.MAXIMO);
            card.hint(Component.translatable("axelis_cocktails.tina.pista_pisar"));
        } else {
            card.hint(Component.translatable("axelis_cocktails.tina.como"));
        }
    }
}
