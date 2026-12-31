package com.celular.fab;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class ItemHandlerHelper {
    private ItemHandlerHelper() {
    }

    /** Se lo da al jugador; lo que no cabe cae al suelo. */
    public static void giveItemToPlayer(Player p, ItemStack s) {
        p.getInventory().placeItemBackInInventory(s);
    }
}
