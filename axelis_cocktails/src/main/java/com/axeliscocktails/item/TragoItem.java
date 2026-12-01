package com.axeliscocktails.item;

import com.axeliscocktails.Logros;
import com.axeliscocktails.bar.PuestoBlock;
import com.axeliscocktails.bebida.Calidad;
import com.axeliscocktails.bebida.Tragos;
import com.axeliscocktails.borrachera.Borrachera;
import com.axeliscocktails.borrachera.Brindis;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.ui.InfoCard;
import com.axeliscore.ui.Rareza;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;
import java.util.function.IntFunction;

/**
 * Una bebida servida (cóctel o trago solo) en su copa o vaso. Se toma (deja la copa vacía), se brinda con otro jugador que también tenga
 * una (clic derecho sobre él) y se pone en la mesa con Shift + clic.
 */
public class TragoItem extends Tomable {
    public final String trago;

    public TragoItem(Properties props, String trago) {
        super(props);
        this.trago = trago;
    }

    public Tragos.Trago def() {
        return Tragos.get(trago);
    }

    @Override
    protected ItemStack alTomar(ItemStack st, Level level, LivingEntity quien) {
        Tragos.Trago t = def();
        if (quien instanceof ServerPlayer sp && t != null) {
            int c = Calidad.oTres(st);
            for (IntFunction<MobEffectInstance> f : t.efectos()) {
                MobEffectInstance e = f.apply(c);
                if (e != null) {
                    sp.addEffect(e);
                }
            }
            Borrachera.tomar(sp, t.alcohol());
            if (t.baja() > 0) {
                Borrachera.bajar(sp, t.baja());
            }
            Logros.tomo(sp, t.id());
        }
        if (quien instanceof Player p && p.getAbilities().instabuild) {
            return st;
        }
        ItemStack vaso = t == null ? ItemStack.EMPTY : ModRegistry.stack(t.vaso());
        st.shrink(1);
        if (st.isEmpty()) {
            return vaso;
        }
        if (quien instanceof Player p) {
            com.axeliscore.plat.Plat.give(p, vaso);
        }
        return st;
    }

    /** Clic derecho sobre otro jugador que también tiene una bebida: ¡salud! */
    @Override
    public InteractionResult interactLivingEntity(ItemStack st, Player p, LivingEntity otro, InteractionHand hand) {
        if (otro instanceof Player o && o.getMainHandItem().getItem() instanceof TragoItem) {
            if (!p.level().isClientSide() && p instanceof ServerPlayer a && o instanceof ServerPlayer b) {
                Brindis.brindar(a, b);
            }
            return com.axeliscore.plat.Plat.ok(p.level().isClientSide());
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown()) {
            return PuestoBlock.poner(ctx);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void tooltip(ItemStack stack, Consumer<Component> add) {
        int c = Calidad.de(stack);
        if (c > 0) {
            add.accept(Calidad.linea(c));
        }
        Tragos.Trago t = def();
        if (t != null) {
            add.accept(Component.translatable(t.sinAlcohol() ? "axelis_cocktails.tip.sin_alcohol" : "axelis_cocktails.tip.fuerza."
                    + BebidaItem.fuerza(t.alcohol() / 2 + 3)).withStyle(ChatFormatting.DARK_GRAY));
        }
        add.accept(Component.translatable("axelis_cocktails.tip.brindar").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InfoCard card(ItemStack stack, boolean detail) {
        Tragos.Trago t = def();
        if (t == null) {
            return null;
        }
        int c = Calidad.de(stack);
        InfoCard k = new InfoCard(stack.getHoverName()).icon(stack).color(t.color() | 0xFF000000)
                .rareza(c >= 5 ? Rareza.LEGENDARIO : c >= 4 ? Rareza.EPICO : c >= 3 ? Rareza.RARO : Rareza.COMUN);
        k.subtitle(Component.translatable(t.esCoctel() ? "axelis_cocktails.tip.coctel" : "axelis_cocktails.tip.solo"));
        if (c > 0) {
            k.stars(Component.translatable("axelis_cocktails.tip.calidad"), c, 5);
        }
        if (!t.sinAlcohol()) {
            k.bar(Component.translatable("axelis_cocktails.tip.alcohol"), Math.min(1, t.alcohol() / 20F), 0xFFE0603A, "");
        } else {
            k.text(Component.translatable("axelis_cocktails.tip.sin_alcohol"), 0xFF8EE08A);
        }
        if (t.esCoctel() && detail) {
            k.divider();
            for (var e : t.receta().entrySet()) {
                k.pair(com.axeliscocktails.bebida.Ingredientes.nombre(e.getKey()), Component.literal("x" + e.getValue()));
            }
        }
        k.text(Component.translatable("item.axelis_cocktails." + t.id() + ".desc"));
        k.hint(Component.translatable(detail ? "axelis_cocktails.tip.brindar" : "axelis_cocktails.tip.shift_receta"));
        return k;
    }
}
