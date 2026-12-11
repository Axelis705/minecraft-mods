package com.diadeplaya.bloque;

import com.diadeplaya.Registro;
import com.diadeplaya.plat.UseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Una pieza de castillo de arena (torre, muralla o figura). Es frágil como un castillo de verdad: si alguien la pisa se derrumba, el
 * agua que llega se la lleva y si le quitan lo de abajo se cae. No da nada al romperse (era solo arena mojada).
 */
public abstract class Pieza extends UseBlock {
    protected Pieza(Properties p) {
        super(p);
    }

    /** Lo de abajo debe aguantar: un bloque firme o (para las torres) otra torre. */
    @Override
    public boolean canSurvive(BlockState st, LevelReader level, BlockPos pos) {
        BlockPos b = pos.below();
        BlockState abajo = level.getBlockState(b);
        return abajo.getBlock() instanceof Torre && this instanceof Torre || abajo.isFaceSturdy(level, b, Direction.UP);
    }

    @Override
    protected BlockState onNeighbor(BlockState st, Direction dir, BlockState neighbor, BlockGetter level, BlockPos pos, BlockPos neighborPos) {
        if (dir == Direction.DOWN && level instanceof LevelReader lr && !canSurvive(st, lr, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        // le llega el agua (una ola, un balde, un río): se deshace
        if (neighbor.getFluidState().is(FluidTags.WATER)) {
            return Blocks.AIR.defaultBlockState();
        }
        return st;
    }

    /** Pisarla la derrumba (agachado no: se pasa con cuidado). */
    @Override
    public void stepOn(Level level, BlockPos pos, BlockState st, Entity e) {
        if (!level.isClientSide() && com.diadeplaya.Config.pisarDerrumba && e instanceof LivingEntity && !e.isSteppingCarefully() && !e.isSpectator()) {
            derrumbar(level, pos);
        }
        super.stepOn(level, pos, st, e);
    }

    /** Se deshace en arena con su sonido. */
    public static void derrumbar(Level level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        if (!(st.getBlock() instanceof Pieza)) {
            return;
        }
        level.destroyBlock(pos, false);
        level.playSound(null, pos, Registro.DERRUMBE.get(), SoundSource.BLOCKS, 0.8F, 0.9F + level.getRandom().nextFloat() * 0.25F);
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()), pos.getX() + 0.5,
                    pos.getY() + 0.6, pos.getZ() + 0.5, 14, 0.3, 0.3, 0.3, 0.0);
        }
    }
}
