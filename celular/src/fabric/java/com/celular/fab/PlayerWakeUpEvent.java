package com.celular.fab;

import net.minecraft.world.entity.player.Player;

public final class PlayerWakeUpEvent {
    private final Player p;

    public PlayerWakeUpEvent(Player p) {
        this.p = p;
    }

    public Player getEntity() {
        return p;
    }
}
