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

    /** De coordenadas de la máquina (x a la derecha del jugador, z hacia el jugador) al mundo: {x, y, z}. */
    public double[] toWorld(double lx, double ly, double lz) {
        double a = Math.toRadians(-facing().toYRot());
        double wx = lx * Math.cos(a) + lz * Math.sin(a), wz = -lx * Math.sin(a) + lz * Math.cos(a);
        return new double[]{worldPosition.getX() + 0.5 + wx, worldPosition.getY() + ly, worldPosition.getZ() + 0.5 + wz};
    }

    /** Partículas en el cliente, en coordenadas de la máquina. */
    protected void particle(net.minecraft.core.particles.ParticleOptions type, double lx, double ly, double lz, double vx, double vy, double vz) {
        if (level == null) {
            return;
        }
        double[] w = toWorld(lx, ly, lz);
        double a = Math.toRadians(-facing().toYRot());
        double wvx = vx * Math.cos(a) + vz * Math.sin(a), wvz = -vx * Math.sin(a) + vz * Math.cos(a);
        level.addParticle(type, w[0], w[1], w[2], wvx, vy, wvz);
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
