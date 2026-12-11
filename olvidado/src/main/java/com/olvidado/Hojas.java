package com.olvidado;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Hojas que caen rápido: al cortar un tronco, las hojas que se quedan sin árbol (las que Minecraft marca para caerse solas, a
 * distancia 7 de cualquier tronco) caen en unos segundos en vez de tardar minutos. Las que pone el jugador nunca se caen.
 */
public final class Hojas {
    private record Zona(ServerLevel level, BlockPos centro, long hasta) {
    }

    private static final List<Zona> ZONAS = new ArrayList<>();
    /** Hojas que ya se van a caer, con el tick en que caen (un poco al azar, para que se vea natural). */
    private static final Map<BlockPos, Long> CAEN = new HashMap<>();
    private static final Map<BlockPos, ServerLevel> DONDE = new HashMap<>();

    private Hojas() {
    }

    /** Se rompió un bloque: si es un tronco, durante 12 segundos se revisan las hojas de alrededor. */
    static void rompio(ServerLevel level, BlockPos pos, BlockState st) {
        if (!Config.hojasRapidas || !st.is(BlockTags.LOGS)) {
            return;
        }
        ZONAS.add(new Zona(level, pos.immutable(), Tareas.ahora() + 240));
        if (ZONAS.size() > 64) {
            ZONAS.remove(0);
        }
    }

    static void tick() {
        long ahora = Tareas.ahora();
        if (ahora % 4 == 0 && !ZONAS.isEmpty()) {
            for (Iterator<Zona> it = ZONAS.iterator(); it.hasNext(); ) {
                Zona z = it.next();
                if (ahora > z.hasta) {
                    it.remove();
                    continue;
                }
                buscar(z, ahora);
            }
        }
        if (!CAEN.isEmpty()) {
            for (Iterator<Map.Entry<BlockPos, Long>> it = CAEN.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<BlockPos, Long> e = it.next();
                if (e.getValue() > ahora) {
                    continue;
                }
                it.remove();
                ServerLevel l = DONDE.remove(e.getKey());
                if (l != null) {
                    caer(l, e.getKey());
                }
            }
        }
    }

    private static void buscar(Zona z, long ahora) {
        BlockPos c = z.centro;
        if (!z.level.isLoaded(c)) {
            return;
        }
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dy = -4; dy <= 10; dy++) {
            for (int dx = -7; dx <= 7; dx++) {
                for (int dz = -7; dz <= 7; dz++) {
                    m.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                    BlockState st = z.level.getBlockState(m);
                    if (sola(st) && !CAEN.containsKey(m)) {
                        BlockPos q = m.immutable();
                        CAEN.put(q, ahora + 2 + z.level.getRandom().nextInt(40));
                        DONDE.put(q, z.level);
                    }
                }
            }
        }
    }

    /** ¿Hoja natural que ya no toca ningún árbol? */
    static boolean sola(BlockState st) {
        return st.getBlock() instanceof LeavesBlock && st.hasProperty(LeavesBlock.DISTANCE) && st.hasProperty(LeavesBlock.PERSISTENT)
                && !st.getValue(LeavesBlock.PERSISTENT) && st.getValue(LeavesBlock.DISTANCE) >= LeavesBlock.DECAY_DISTANCE;
    }

    private static void caer(ServerLevel level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        if (!sola(st)) {
            return; // ya no está, o algo la volvió a unir a un árbol
        }
        Block.dropResources(st, level, pos);
        level.removeBlock(pos, false);
        if (level.getRandom().nextInt(3) == 0) {
            level.levelEvent(2001, pos, Block.getId(st));
        }
    }

    static void limpiar() {
        ZONAS.clear();
        CAEN.clear();
        DONDE.clear();
    }
}
