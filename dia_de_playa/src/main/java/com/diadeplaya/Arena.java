package com.diadeplaya;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Qué arena sirve para escarbar, dibujar y hacer castillos. */
public final class Arena {
    private Arena() {
    }

    /** Arena normal, roja, con dibujo o la mojada de antes (la "sospechosa" no: es de los arqueólogos). */
    public static boolean es(BlockState st) {
        return Playa.arena(st);
    }

    public static boolean roja(BlockState st) {
        return st.is(Blocks.RED_SAND) || st.is(Registro.ARENA_ROJA_MOJADA.get())
                || st.getBlock() instanceof com.diadeplaya.bloque.ArenaDibujada && st.getValue(com.diadeplaya.bloque.ArenaDibujada.ROJA);
    }
}
