package com.celular.fab;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.world.entity.player.Player;

public final class AdvancementEvent {
    public static final class AdvancementEarnEvent {
        private final Player p;
        private final AdvancementHolder a;

        public AdvancementEarnEvent(Player p, AdvancementHolder a) {
            this.p = p;
            this.a = a;
        }

        public Player getEntity() {
            return p;
        }

        public AdvancementHolder getAdvancement() {
            return a;
        }
    }

    private AdvancementEvent() {
    }
}
