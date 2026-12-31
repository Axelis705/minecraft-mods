package com.celular.fab;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

public final class BlockEvent {
    public static final class BreakEvent {
        private final Player p;
        private final BlockState s;

        public BreakEvent(Player p, BlockState s) {
            this.p = p;
            this.s = s;
        }

        public Player getPlayer() {
            return p;
        }

        public BlockState getState() {
            return s;
        }
    }

    public static final class EntityPlaceEvent {
        private final Entity e;
        private final BlockState s;

        public EntityPlaceEvent(Entity e, BlockState s) {
            this.e = e;
            this.s = s;
        }

        public Entity getEntity() {
            return e;
        }

        public BlockState getPlacedBlock() {
            return s;
        }
    }

    private BlockEvent() {
    }
}
