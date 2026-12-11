package com.diadeplaya;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Qué arena sirve para castillos y dibujos, y cuándo está mojada. */
public final class Arena {
    private Arena() {
    }

    /** Arena normal, roja o mojada (la "sospechosa" no: es de los arqueólogos). */
    public static boolean es(BlockState st) {
        return st.is(Blocks.SAND) || st.is(Blocks.RED_SAND) || st.is(Registro.ARENA_MOJADA.get()) || st.is(Registro.ARENA_ROJA_MOJADA.get());
    }

    public static boolean roja(BlockState st) {
        return st.is(Blocks.RED_SAND) || st.is(Registro.ARENA_ROJA_MOJADA.get());
    }

    /** Mojada de verdad: arena mojada, arena que toca el agua o arena bajo la lluvia. */
    public static boolean mojada(Level level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        if (st.is(Registro.ARENA_MOJADA.get()) || st.is(Registro.ARENA_ROJA_MOJADA.get())) {
            return true;
        }
        if (!es(st)) {
            return false;
        }
        for (Direction d : Direction.values()) {
            if (level.getFluidState(pos.relative(d)).is(FluidTags.WATER)) {
                return true;
            }
        }
        return level.isRainingAt(pos.above());
    }

    /** ¿Hay agua cerca (a 2 bloques)? Así la arena mojada no se seca junto al mar. */
    public static boolean aguaCerca(Level level, BlockPos pos) {
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 1, 2))) {
            if (level.getFluidState(q).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }

    /** El tipo de raya que deja un palo en esa arena (más oscura si está mojada, rojiza en la arena roja). */
    public static String tipoSurco(Level level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        boolean r = roja(st);
        boolean m = mojada(level, pos);
        return r ? (m ? "roja_mojada" : "roja") : (m ? "mojada" : "arena");
    }

    /** Mojar arena: la normal pasa a mojada (la que ya está mojada se queda igual). */
    public static boolean mojar(Level level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        if (st.is(Blocks.SAND)) {
            level.setBlock(pos, Registro.ARENA_MOJADA.get().defaultBlockState(), 3);
            return true;
        }
        if (st.is(Blocks.RED_SAND)) {
            level.setBlock(pos, Registro.ARENA_ROJA_MOJADA.get().defaultBlockState(), 3);
            return true;
        }
        return false;
    }
}
