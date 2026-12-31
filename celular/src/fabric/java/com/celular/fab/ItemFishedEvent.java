package com.celular.fab;

import net.minecraft.world.entity.player.Player;

public final class ItemFishedEvent {
    private final Player p;

    public ItemFishedEvent(Player p) {
        this.p = p;
    }

    public Player getEntity() {
        return p;
    }
}
