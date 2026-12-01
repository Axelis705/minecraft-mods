package com.axeliscocktails.util;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Cosas pequeñas que cambian entre versiones. */
public final class Util {
    private Util() {
    }

    /** Gasta un poco una herramienta (tijeras...). */
    public static void gastar(ItemStack st, Player p, InteractionHand hand) {
        if (p.getAbilities().instabuild) {
            return;
        }
        //#if MC >= 1.20.5
        //$$ st.hurtAndBreak(1, p, hand == InteractionHand.MAIN_HAND ? net.minecraft.world.entity.EquipmentSlot.MAINHAND
        //$$         : net.minecraft.world.entity.EquipmentSlot.OFFHAND);
        //#else
        st.hurtAndBreak(1, p, x -> x.broadcastBreakEvent(hand));
        //#endif
    }

    /** Quita uno de lo que tiene en la mano (no en creativo). */
    public static void gastarUno(Player p, ItemStack st) {
        if (!p.getAbilities().instabuild) {
            st.shrink(1);
        }
    }

    /** Le da algo a la mano o al inventario: si la mano quedó vacía, ahí; si no, al inventario (o al suelo). */
    public static void devolver(Player p, InteractionHand hand, ItemStack algo) {
        if (algo.isEmpty() || p.getAbilities().instabuild) {
            return;
        }
        if (p.getItemInHand(hand).isEmpty()) {
            p.setItemInHand(hand, algo);
        } else {
            com.axeliscore.plat.Plat.give(p, algo);
        }
    }

    /** ¿Mismo objeto con los mismos datos? */
    public static boolean mismo(ItemStack a, ItemStack b) {
        //#if MC >= 1.20.5
        //$$ return ItemStack.isSameItemSameComponents(a, b);
        //#else
        return ItemStack.isSameItemSameTags(a, b);
        //#endif
    }
}
