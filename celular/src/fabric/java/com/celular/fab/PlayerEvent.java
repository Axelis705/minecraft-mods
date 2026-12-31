package com.celular.fab;

import net.minecraft.world.entity.player.Player;

public class PlayerEvent {
    private final Player p;

    PlayerEvent(Player p) {
        this.p = p;
    }

    public Player getEntity() {
        return p;
    }

    public static final class PlayerLoggedInEvent extends PlayerEvent {
        PlayerLoggedInEvent(Player p) {
            super(p);
        }
    }

    public static final class PlayerLoggedOutEvent extends PlayerEvent {
        PlayerLoggedOutEvent(Player p) {
            super(p);
        }
    }

    public static final class PlayerChangedDimensionEvent extends PlayerEvent {
        PlayerChangedDimensionEvent(Player p) {
            super(p);
        }
    }

    public static final class PlayerRespawnEvent extends PlayerEvent {
        PlayerRespawnEvent(Player p) {
            super(p);
        }
    }
}
