package com.casino.arcade;

import com.casino.plat.CasinoBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Base de las máquinas de la sala recreativa: los dos ticks, mandar cambios a los clientes y el frente de la máquina. */
public abstract class ArcadeBE extends CasinoBE {
    protected ArcadeBE(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public void serverTick() {
    }

    public void clientTick() {
    }

    /** Hacia dónde mira el frente (donde se para el jugador). */
    public Direction facing() {
        BlockState s = getBlockState();
        return s.hasProperty(ArcadeBlock.FACING) ? s.getValue(ArcadeBlock.FACING) : Direction.NORTH;
    }

    protected void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public long now() {
        return level == null ? 0 : level.getGameTime();
    }

    @Override
    protected AABB renderBox() {
        return new AABB(worldPosition.getX() - 0.5, worldPosition.getY(), worldPosition.getZ() - 0.5, worldPosition.getX() + 1.5,
                worldPosition.getY() + 2.6, worldPosition.getZ() + 1.5);
    }

    /** ¿Está el jugador cerca de la máquina? */
    public boolean near(net.minecraft.world.entity.player.Player p, double r) {
        return p.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5) <= r * r;
    }
}
