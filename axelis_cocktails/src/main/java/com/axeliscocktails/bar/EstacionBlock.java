package com.axeliscocktails.bar;

import com.axeliscocktails.Cocktails;
import com.axeliscocktails.Logros;
import com.axeliscocktails.bebida.Calidad;
import com.axeliscocktails.bebida.Ingredientes;
import com.axeliscocktails.bebida.Licor;
import com.axeliscocktails.bebida.Mezcla;
import com.axeliscocktails.bebida.Tragos;
import com.axeliscocktails.flair.Flair;
import com.axeliscocktails.item.BebidaItem;
import com.axeliscocktails.item.VasoItem;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscocktails.registry.ModSounds;
import com.axeliscocktails.util.Util;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.fx.Efectos;
import com.axeliscore.plat.Plat;
import com.axeliscore.ui.InfoBlock;
import com.axeliscore.ui.InfoCard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

import java.util.Map;

/**
 * Barra de coctelería: aquí se preparan las bebidas.
 * <ol>
 *     <li>Pon una copa o vaso (clic con él).</li>
 *     <li>Echa los ingredientes: cada clic con una botella de licor sirve una medida; los refrescos, frutas, hielo, azúcar... uno por clic.</li>
 *     <li>Clic con la mano vacía: a agitar la coctelera (minijuego al ritmo). Sale la bebida en la copa; otro clic para tomarla.</li>
 * </ol>
 * Con una copa puesta y nada en la coctelera, una botella de licor se sirve sola en su copa. Shift + clic con la mano vacía tira lo que
 * hay en la coctelera. Al mirarla dice qué lleva, a qué receta se parece y qué le falta.
 */
public class EstacionBlock extends Orientado implements EntityBlock, InfoBlock {
    public static final String KEY_AGITAR = Cocktails.MODID + ":agitar";

    public EstacionBlock(Properties props) {
        super(props, Shapes.or(Block.box(0, 0, 2, 16, 14, 16), Block.box(0, 14, 0, 16, 16, 16)));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EstacionBE(pos, state);
    }

    @Override
    protected InteractionResult onUse(BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof EstacionBE be)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return Plat.ok(true);
        }
        ServerPlayer sp = (ServerPlayer) p;
        ItemStack st = p.getItemInHand(hand);
        // ya hay algo servido: tomarlo
        if (!be.servido.isEmpty()) {
            if (st.isEmpty()) {
                Plat.give(p, be.servido);
                be.servido = ItemStack.EMPTY;
                be.changed();
                level.playSound(null, pos, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 0.7F, 1.3F);
            } else {
                Plat.msg(p, Component.translatable("axelis_cocktails.barra.toma_primero"), true);
            }
            return Plat.ok(false);
        }
        // tirar lo que hay
        if (st.isEmpty() && p.isShiftKeyDown()) {
            if (!be.ingredientes.isEmpty()) {
                be.ingredientes.clear();
                be.changed();
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6F, 1.4F);
                ((ServerLevel) level).sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 12, 0.2, 0.05, 0.2, 0.1);
                Plat.msg(p, Component.translatable("axelis_cocktails.barra.tirado"), true);
            } else if (!be.vaso.isEmpty()) {
                Plat.give(p, be.vaso);
                be.vaso = ItemStack.EMPTY;
                be.changed();
            }
            return Plat.ok(false);
        }
        // poner la copa
        if (st.getItem() instanceof VasoItem) {
            if (be.vaso.isEmpty()) {
                be.vaso = st.copyWithCount(1);
                Util.gastarUno(p, st);
                be.changed();
                level.playSound(null, pos, SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 0.8F, 1.3F);
            } else {
                Plat.msg(p, Component.translatable("axelis_cocktails.barra.ya_hay_vaso"), true);
            }
            return Plat.ok(false);
        }
        // licor: una medida (o servirlo solo si la copa es la suya y la coctelera está vacía)
        if (st.getItem() instanceof BebidaItem b && b.licor.tipo == Licor.Tipo.LICOR) {
            if (BebidaItem.tragos(st) <= 0) {
                return Plat.ok(false);
            }
            Tragos.Trago solo = Tragos.solo(b.licor);
            if (be.ingredientes.isEmpty() && !be.vaso.isEmpty() && solo != null && be.vaso.getItem() instanceof VasoItem v && v.vaso.equals(solo.vaso())) {
                ItemStack t = ModRegistry.stack(solo.id());
                int cal = Calidad.oTres(st) + Flair.bonoCalidad(sp);
                Calidad.poner(t, cal);
                be.servido = t;
                be.vaso = ItemStack.EMPTY;
                servir(sp, be, b.licor.color);
                usarMedida(p, hand, st);
                Logros.preparo(sp, solo.id());
                Flair.usarEstilo(sp);
                return Plat.ok(false);
            }
            if (be.total() >= EstacionBE.MAXIMO) {
                Plat.msg(p, Component.translatable("axelis_cocktails.barra.llena"), true);
                return Plat.ok(false);
            }
            be.agregar(b.licor.id, Calidad.oTres(st));
            servir(sp, be, b.licor.color);
            usarMedida(p, hand, st);
            return Plat.ok(false);
        }
        // otro ingrediente
        String clave = Ingredientes.clave(st);
        if (clave != null) {
            if (be.total() >= EstacionBE.MAXIMO) {
                Plat.msg(p, Component.translatable("axelis_cocktails.barra.llena"), true);
                return Plat.ok(false);
            }
            be.agregar(clave, Calidad.oTres(st));
            if (st.getItem() instanceof BebidaItem bm) {
                servir(sp, be, bm.licor.color);
                Util.gastarUno(p, st);
                Util.devolver(p, hand, new ItemStack(Items.GLASS_BOTTLE));
            } else {
                Util.gastarUno(p, st);
                be.changed();
                level.playSound(null, pos, "hielo".equals(clave) ? ModSounds.HIELO.get() : SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 1.2F);
            }
            return Plat.ok(false);
        }
        // mano vacía: agitar
        if (st.isEmpty()) {
            if (be.ingredientes.isEmpty()) {
                if (!be.vaso.isEmpty()) {
                    Plat.give(p, be.vaso);
                    be.vaso = ItemStack.EMPTY;
                    be.changed();
                } else {
                    Plat.msg(p, Component.translatable("axelis_cocktails.barra.como"), true);
                }
                return Plat.ok(false);
            }
            if (be.vaso.isEmpty()) {
                Plat.msg(p, Component.translatable("axelis_cocktails.barra.falta_vaso"), true);
                return Plat.ok(false);
            }
            CompoundTag t = new CompoundTag();
            t.putInt("x", pos.getX());
            t.putInt("y", pos.getY());
            t.putInt("z", pos.getZ());
            t.putInt("n", be.total());
            t.putLong("t", level.getGameTime());
            PlayerStore.Sync.toPlayer(sp, KEY_AGITAR, t);
            return Plat.ok(false);
        }
        Plat.msg(p, Component.translatable("axelis_cocktails.barra.no_sirve"), true);
        return Plat.ok(false);
    }

    private static void usarMedida(Player p, InteractionHand hand, ItemStack st) {
        if (p.getAbilities().instabuild) {
            return;
        }
        int n = BebidaItem.tragos(st) - 1;
        if (n <= 0) {
            p.setItemInHand(hand, new ItemStack(Items.GLASS_BOTTLE));
        } else {
            BebidaItem.tragos(st, n);
        }
    }

    /** Sonido y chorro al servir una medida. */
    private static void servir(ServerPlayer p, EstacionBE be, int color) {
        Level level = be.getLevel();
        BlockPos pos = be.getBlockPos();
        be.servidoEn = level.getGameTime();
        be.colorChorro = color;
        be.changed();
        level.playSound(null, pos, ModSounds.SERVIR.get(), SoundSource.BLOCKS, 0.9F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        com.axeliscore.anim.mc.PosesJugador.tocar(p, com.axeliscore.plat.Ids.rl(Cocktails.MODID, "animations/jugador.animation.json"), "servir");
    }

    /** El minijuego de agitar terminó: sale la bebida en la copa. */
    public static void mezclar(ServerPlayer p, BlockPos pos, int estrellas) {
        Level level = p.level();
        if (p.distanceToSqr(Vec3.atCenterOf(pos)) > 49 || !(level.getBlockEntity(pos) instanceof EstacionBE be) || be.ingredientes.isEmpty()
                || be.vaso.isEmpty() || !be.servido.isEmpty()) {
            return;
        }
        Map<String, Integer> hay = be.cantidades();
        Mezcla.Resultado r = Mezcla.buscar(hay);
        Tragos.Trago t = r.trago();
        // calidad: la de los licores, cómo se agitó, si las medidas son exactas, si es su copa y el show de flair
        float licores = 0;
        int nl = 0;
        for (var e : be.ingredientes.entrySet()) {
            if (Ingredientes.esLicor(e.getKey())) {
                licores += e.getValue()[1];
                nl += e.getValue()[0];
            }
        }
        float base = nl == 0 ? 3 : licores / nl;
        float q = 0.5F * base + 0.5F * estrellas;
        q += r.diferencia() == 0 ? 0.5F : -Math.min(1.5F, r.diferencia() * 0.5F);
        boolean copaBuena = be.vaso.getItem() instanceof VasoItem v && v.vaso.equals(t.vaso());
        if (!copaBuena) {
            q -= 1;
        }
        q += Flair.bonoCalidad(p);
        int cal = t.id().equals(Tragos.RARA) ? 1 : Calidad.limitar(q);
        ItemStack bebida = ModRegistry.stack(t.id());
        Calidad.poner(bebida, cal);
        be.servido = bebida;
        be.vaso = ItemStack.EMPTY;
        be.ingredientes.clear();
        be.agitadoEn = level.getGameTime();
        be.servidoEn = level.getGameTime();
        be.colorChorro = t.color();
        be.changed();
        level.playSound(null, pos, ModSounds.SERVIR.get(), SoundSource.BLOCKS, 1F, 1F);
        Vec3 c = Vec3.atCenterOf(pos).add(0, 0.7, 0);
        if (t.id().equals(Tragos.RARA)) {
            Plat.msg(p, Component.translatable("axelis_cocktails.barra.rara"), false);
            level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.7F, 0.6F);
        } else {
            Efectos.lanzar((ServerLevel) level, Cocktails.MODID + (cal >= 5 ? ":servido_perfecto" : ":servido"), c);
            Plat.msg(p, Component.translatable("axelis_cocktails.barra.listo", Component.translatable("item.axelis_cocktails." + t.id()),
                    Calidad.linea(cal)), true);
            if (!copaBuena) {
                Plat.msg(p, Component.translatable("axelis_cocktails.barra.otra_copa",
                        Component.translatable("item.axelis_cocktails." + t.vaso())), false);
            }
        }
        Logros.preparo(p, t.id());
        Flair.usarEstilo(p);
    }

    @Override
    protected void onPlayerBreak(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof EstacionBE be) {
            if (!be.vaso.isEmpty()) {
                Block.popResource(level, pos, be.vaso);
            }
            if (!be.servido.isEmpty()) {
                Block.popResource(level, pos, be.servido);
            }
        }
    }

    @Override
    public void axInfo(Level level, BlockPos pos, BlockState s, InfoCard card, boolean detail) {
        if (!(level.getBlockEntity(pos) instanceof EstacionBE be)) {
            return;
        }
        if (!be.servido.isEmpty()) {
            card.icon(be.servido);
            card.text(Component.translatable("axelis_cocktails.barra.servido", be.servido.getHoverName()), 0xFF8EE08A);
            card.stars(Component.translatable("axelis_cocktails.tip.calidad"), Calidad.de(be.servido), 5);
            card.hint(Component.translatable("axelis_cocktails.barra.pista_tomar"));
            return;
        }
        if (!be.vaso.isEmpty()) {
            card.pair(Component.translatable("axelis_cocktails.barra.vaso"), be.vaso.getHoverName());
        }
        if (be.ingredientes.isEmpty()) {
            card.hint(Component.translatable(be.vaso.isEmpty() ? "axelis_cocktails.barra.pista_vaso" : "axelis_cocktails.barra.pista_echar"));
            return;
        }
        card.divider();
        for (var e : be.ingredientes.entrySet()) {
            card.pair(Ingredientes.nombre(e.getKey()), Component.literal("x" + e.getValue()[0]));
        }
        Map<String, Integer> hay = be.cantidades();
        Mezcla.Resultado exacta = Mezcla.buscar(hay);
        if (!exacta.trago().id().equals(Tragos.RARA)) {
            card.divider();
            card.text(Component.translatable("axelis_cocktails.barra.va_a_salir", Component.translatable("item.axelis_cocktails." + exacta.trago().id())),
                    0xFF8EE08A);
            if (exacta.diferencia() > 0) {
                card.text(Component.translatable("axelis_cocktails.barra.medidas"), 0xFFE0C060);
            }
        } else {
            Mezcla.Resultado r = Mezcla.parecida(hay);
            if (r != null) {
                card.divider();
                card.text(Component.translatable("axelis_cocktails.barra.parece", Component.translatable("item.axelis_cocktails." + r.trago().id())),
                        0xFFE0C060);
                if (!r.faltan().isEmpty()) {
                    card.text(Component.translatable("axelis_cocktails.barra.falta", lista(r.faltan())), 0xFFFF9C80);
                }
                if (!r.sobran().isEmpty()) {
                    card.text(Component.translatable("axelis_cocktails.barra.sobra", lista(r.sobran())), 0xFFFF9C80);
                }
            } else {
                card.text(Component.translatable("axelis_cocktails.barra.nada"), 0xFFFF9C80);
            }
        }
        card.hint(Component.translatable(be.vaso.isEmpty() ? "axelis_cocktails.barra.falta_vaso" : "axelis_cocktails.barra.pista_agitar"));
    }

    private static String lista(java.util.List<String> claves) {
        StringBuilder b = new StringBuilder();
        for (String k : claves) {
            if (b.length() > 0) {
                b.append(", ");
            }
            b.append(Ingredientes.nombre(k).getString());
        }
        return b.toString();
    }
}
