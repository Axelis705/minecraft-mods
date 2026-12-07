package com.renacer.reliquia;

import com.renacer.Muerte;
import com.renacer.Registros;
import com.renacer.datos.Alma;
import com.renacer.datos.Almas;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Rarity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

import java.util.List;
import java.util.UUID;

/**
 * La reliquia de alguien que murió: se saca de su cuerpo y se lleva a un Altar del Renacer. No se quema, no desaparece del suelo y,
 * si cae al vacío, regresa al cuerpo de su dueño.
 */
public class ReliquiaItem extends Item {
    public ReliquiaItem() {
        super(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC).tab(ItemGroup.TAB_MISC));
    }

    public static ItemStack crear(UUID dueno, String nombre) {
        ItemStack st = new ItemStack(Registros.RELIQUIA.get());
        CompoundNBT t = st.getOrCreateTag();
        t.putUUID("dueno", dueno);
        t.putString("nombre", nombre);
        return st;
    }

    public static UUID dueno(ItemStack st) {
        CompoundNBT t = st.getTag();
        return t != null && t.hasUUID("dueno") ? t.getUUID("dueno") : null;
    }

    public static String nombre(ItemStack st) {
        CompoundNBT t = st.getTag();
        return t != null ? t.getString("nombre") : "";
    }

    @Override
    public ITextComponent getName(ItemStack st) {
        String n = nombre(st);
        return n.isEmpty() ? new TranslationTextComponent("item.renacer.reliquia")
                : new TranslationTextComponent("item.renacer.reliquia_de", n);
    }

    @Override
    public boolean isFoil(ItemStack st) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack st, World w, List<ITextComponent> l, ITooltipFlag flag) {
        l.add(new TranslationTextComponent("item.renacer.reliquia.ayuda1").withStyle(TextFormatting.AQUA));
        l.add(new TranslationTextComponent("item.renacer.reliquia.ayuda2").withStyle(TextFormatting.GRAY));
    }

    /** En el inventario de alguien: cada segundo se apunta quién la trae (para el rastreador de la misión). */
    @Override
    public void inventoryTick(ItemStack st, World w, Entity quien, int slot, boolean enMano) {
        if (w.isClientSide || !(w instanceof ServerWorld) || quien.tickCount % 20 != 0) {
            return;
        }
        UUID d = dueno(st);
        if (d == null) {
            return;
        }
        Almas almas = Almas.get(((ServerWorld) w).getServer());
        Alma a = almas.de(d);
        if (a == null || a.estado == Alma.PENDIENTE) {
            // su dueño ya renació (por ejemplo con /renacer revivir): la reliquia se deshace
            st.shrink(1);
            ((ServerWorld) w).sendParticles(ParticleTypes.SOUL, quien.getX(), quien.getY() + 1, quien.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
            return;
        }
        if (quien instanceof PlayerEntity) {
            Muerte.reliquiaCon(almas, a, (PlayerEntity) quien);
        }
    }

    @Override
    public int getEntityLifespan(ItemStack st, World w) {
        return Integer.MAX_VALUE;
    }

    /** Tirada en el suelo: no se quema ni se rompe, brilla para encontrarla y si cae al vacío regresa al cuerpo. */
    @Override
    public boolean onEntityItemUpdate(ItemStack st, ItemEntity e) {
        if (e.level.isClientSide) {
            if (e.tickCount % 6 == 0) {
                e.level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, e.getX() + (e.level.random.nextDouble() - 0.5) * 0.3, e.getY() + 0.4,
                        e.getZ() + (e.level.random.nextDouble() - 0.5) * 0.3, 0, 0.02, 0);
            }
            return false;
        }
        if (!e.isInvulnerable()) {
            e.setInvulnerable(true);
            e.setGlowing(true);
        }
        UUID d = dueno(st);
        if (d == null || !(e.level instanceof ServerWorld)) {
            return false;
        }
        ServerWorld w = (ServerWorld) e.level;
        Almas almas = Almas.get(w.getServer());
        Alma a = almas.de(d);
        if (a == null || a.estado == Alma.PENDIENTE) {
            e.remove();
            return true;
        }
        if (e.getY() < -40) {
            // cayó al vacío: regresa a su cuerpo
            e.remove();
            Muerte.regresarAlCuerpo(w.getServer(), almas, a);
            return true;
        }
        if (e.tickCount % 20 == 0) {
            Muerte.reliquiaEnSuelo(almas, a, e);
        }
        return false;
    }

    /** Para el chat y los mensajes: el nombre del dueño. */
    public static String de(ItemStack st) {
        return nombre(st);
    }

    public static boolean esReliquia(ItemStack st) {
        return !st.isEmpty() && st.getItem() instanceof ReliquiaItem;
    }

    /** ¿Lo que trae en la mano es la reliquia de alguien muerto? */
    public static boolean deMuerto(ServerPlayerEntity p, ItemStack st) {
        UUID d = dueno(st);
        return d != null && Almas.get(p.getServer()).muerto(d);
    }
}
