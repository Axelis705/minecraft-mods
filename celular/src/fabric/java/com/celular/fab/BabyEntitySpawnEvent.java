package com.celular.fab;

import net.minecraft.world.entity.player.Player;

public final class BabyEntitySpawnEvent {
    private final Player p;

    public BabyEntitySpawnEvent(Player p) {
        this.p = p;
    }

    public Player getCausedByPlayer() {
        return p;
    }
}
