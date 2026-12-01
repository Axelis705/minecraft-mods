package com.axeliscocktails.item;

import com.axeliscocktails.bar.PuestoBlock;
import com.axeliscocktails.bebida.Calidad;
import com.axeliscocktails.bebida.Licor;
import com.axeliscocktails.bebida.Tragos;
import com.axeliscocktails.borrachera.Borrachera;
import com.axeliscore.plat.ItemTag;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import com.axeliscore.ui.InfoCard;
import com.axeliscore.ui.Rareza;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * Una botella: de licor (3D, con 8 tragos; se toma directo, se sirve en la barra y se puede poner de adorno con Shift + clic) o una
 * botellita de mosto, fermento o refresco (un solo trago, sin alcohol casi).
 */
public class BebidaItem extends Tomable {
    public final Licor licor;

    public BebidaItem(Properties props, Licor licor) {
        super(props);
        this.licor = licor;
    }

    /** Tragos que le quedan (las botellas nuevas vienen llenas). */
    public static int tragos(ItemStack st) {
        if (!(st.getItem() instanceof BebidaItem b) || b.licor.tipo != Licor.Tipo.LICOR) {
            return st.isEmpty() ? 0 : 1;
        }
        var t = ItemTag.get(st);
        return Nbt.has(t, "tragos") ? Nbt.i(t, "tragos") : Licor.TRAGOS;
    }

    public static void tragos(ItemStack st, int n) {
        ItemTag.edit(st, t -> t.putInt("tragos", Math.max(0, n)));
    }

    /** Días que pasó añejándose en barril. */
    public static int anejo(ItemStack st) {
        return Nbt.i(ItemTag.get(st), "anejo");
    }

    /** Una botella llena de ese licor con esa calidad. */
    public static ItemStack nueva(Licor l, int calidad) {
        ItemStack st = new ItemStack(com.axeliscocktails.registry.ModRegistry.item(l.itemId()));
        Calidad.poner(st, calidad);
        return st;
    }

    @Override
    protected boolean puedeTomar(ItemStack st, Player p) {
        return tragos(st) > 0;
    }

    @Override
    protected int duracion(ItemStack st) {
        return licor.tipo == Licor.Tipo.LICOR ? 28 : 24;
    }

    @Override
    protected ItemStack alTomar(ItemStack st, Level level, LivingEntity quien) {
        if (quien instanceof ServerPlayer sp) {
            int c = Calidad.oTres(st);
            MobEffectInstance e = licor.efecto(c);
            if (e != null) {
                sp.addEffect(e);
            }
            // de la botella, sin medir: marea más que un trago servido
            Borrachera.tomar(sp, licor.tipo == Licor.Tipo.LICOR ? licor.alcohol * 1.5F : licor.alcohol);
            com.axeliscocktails.Logros.tomo(sp, licor.id);
        }
        if (quien instanceof Player p && p.getAbilities().instabuild) {
            return st;
        }
        if (licor.tipo == Licor.Tipo.LICOR) {
            int n = tragos(st) - 1;
            if (n <= 0) {
                return new ItemStack(Items.GLASS_BOTTLE);
            }
            tragos(st, n);
            return st;
        }
        st.shrink(1);
        if (quien instanceof Player p) {
            if (st.isEmpty()) {
                return new ItemStack(Items.GLASS_BOTTLE);
            }
            Plat.give(p, new ItemStack(Items.GLASS_BOTTLE));
        }
        return st;
    }

    /** Shift + clic derecho arriba de una mesa: se pone de adorno. */
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (licor.tipo == Licor.Tipo.LICOR && ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown()) {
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
        if (licor.tipo == Licor.Tipo.LICOR) {
            add.accept(Component.translatable("axelis_cocktails.tip.tragos", tragos(stack), Licor.TRAGOS).withStyle(ChatFormatting.GRAY));
            add.accept(Component.translatable("axelis_cocktails.tip.fuerza." + fuerza(licor.alcohol)).withStyle(ChatFormatting.DARK_GRAY));
            int a = anejo(stack);
            if (a > 0) {
                add.accept(Component.translatable("axelis_cocktails.tip.anejo", a).withStyle(ChatFormatting.GOLD));
            }
            if (Tragos.solo(licor) != null) {
                add.accept(Component.translatable("axelis_cocktails.tip.servir").withStyle(ChatFormatting.DARK_GRAY));
            }
        } else {
            add.accept(Component.translatable("axelis_cocktails.tip.tipo." + licor.tipo.name().toLowerCase(java.util.Locale.ROOT))
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    /** 0 suave, 1 media, 2 fuerte, 3 muy fuerte. */
    public static int fuerza(int alcohol) {
        return alcohol >= 11 ? 3 : alcohol >= 9 ? 2 : alcohol >= 5 ? 1 : 0;
    }

    @Override
    public InfoCard card(ItemStack stack, boolean detail) {
        int c = Calidad.de(stack);
        InfoCard k = new InfoCard(stack.getHoverName()).icon(stack).color(licor.color | 0xFF000000)
                .rareza(c >= 5 ? Rareza.LEGENDARIO : c >= 4 ? Rareza.EPICO : c >= 3 ? Rareza.RARO : Rareza.COMUN);
        k.subtitle(Component.translatable("axelis_cocktails.tip.tipo." + licor.tipo.name().toLowerCase(java.util.Locale.ROOT)));
        if (c > 0) {
            k.stars(Component.translatable("axelis_cocktails.tip.calidad"), c, 5);
        }
        if (licor.tipo == Licor.Tipo.LICOR) {
            k.bar(Component.translatable("axelis_cocktails.tip.quedan"), tragos(stack) / (float) Licor.TRAGOS, licor.color | 0xFF000000,
                    tragos(stack) + "/" + Licor.TRAGOS);
            k.bar(Component.translatable("axelis_cocktails.tip.alcohol"), Math.min(1, licor.alcohol / 12F), 0xFFE0603A,
                    Component.translatable("axelis_cocktails.tip.fuerza." + fuerza(licor.alcohol)).getString());
            int a = anejo(stack);
            if (a > 0) {
                k.pair(Component.translatable("axelis_cocktails.tip.anejado"), Component.translatable("axelis_cocktails.tip.dias", a));
            }
        }
        k.text(Component.translatable(getDescriptionId() + ".desc"));
        if (licor.tipo == Licor.Tipo.LICOR) {
            k.hint(Component.translatable("axelis_cocktails.tip.poner"));
        }
        return k;
    }
}
