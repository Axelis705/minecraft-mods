package com.axelismon.serie;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.lighting.LevelLightEngine;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * El mapa se guardó con la luz cortada en los bordes de sus pedazos (se ven manchas oscuras con orilla recta). Al cargar dos pedazos vecinos se
 * revisa su orilla y, donde la luz de uno no pasó al otro, se le pide al juego que la vuelva a calcular ahí.
 */
public final class Luz {
    private Luz() {
    }

    private static final Deque<Long> COLA = new ArrayDeque<>();
    private static final long LIMITE = 2_000_000L;

    static void registrar() {
        ServerChunkEvents.CHUNK_LOAD.register((w, c) -> {
            if (w.dimension() == Level.OVERWORLD && Datos.get().cupulas.containsKey("zona2")) {
                synchronized (COLA) {
                    COLA.add(c.getPos().toLong());
                }
            }
        });
    }

    static void tick(MinecraftServer s) {
        long fin = System.nanoTime() + LIMITE;
        while (System.nanoTime() < fin) {
            Long k;
            synchronized (COLA) {
                k = COLA.poll();
            }
            if (k == null) {
                return;
            }
            revisar(s.overworld(), new ChunkPos(k));
        }
    }

    /** Revisa las 4 orillas de ese pedazo con los vecinos que estén cargados. Devuelve en cuántos bloques hubo que corregir. */
    public static int revisar(ServerLevel w, ChunkPos c) {
        LevelChunk a = w.getChunkSource().getChunkNow(c.x, c.z);
        int n = 0;
        if (a != null && a.isLightCorrect()) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                LevelChunk b = w.getChunkSource().getChunkNow(c.x + d.getStepX(), c.z + d.getStepZ());
                if (b != null && b.isLightCorrect()) {
                    n += orilla(w, a, b, d);
                }
            }
        }
        return n;
    }

    private static int orilla(ServerLevel w, LevelChunk a, LevelChunk b, Direction d) {
        LevelLightEngine luz = w.getLightEngine();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        int n = 0;
        for (LightLayer capa : LightLayer.values()) {
            for (int s = w.getMinSection(); s < w.getMaxSection(); s++) {
                var x = luz.getLayerListener(capa).getDataLayerData(SectionPos.of(a.getPos(), s));
                var y = luz.getLayerListener(capa).getDataLayerData(SectionPos.of(b.getPos(), s));
                if (x == null || y == null || x.isEmpty() && y.isEmpty()) {
                    continue;
                }
                for (int i = 0; i < 256; i++) {
                    int l = i & 15;
                    int xa = d.getStepX() == 0 ? l : d.getStepX() > 0 ? 15 : 0;
                    int za = d.getStepZ() == 0 ? l : d.getStepZ() > 0 ? 15 : 0;
                    int yy = i >> 4;
                    int va = x.get(xa, yy, za);
                    int vb = y.get(xa - 15 * d.getStepX(), yy, za - 15 * d.getStepZ());
                    if (Math.abs(va - vb) < 2) {
                        continue;
                    }
                    p.set(a.getPos().getMinBlockX() + xa, SectionPos.sectionToBlockCoord(s) + yy, a.getPos().getMinBlockZ() + za);
                    q.setWithOffset(p, d);
                    BlockPos oscuro = va > vb ? q : p;
                    BlockState o = w.getBlockState(oscuro);
                    BlockState claro = w.getBlockState(va > vb ? p : q);
                    // una pared, o algo con forma (losas, escaleras), sí puede cortar la luz: ahí no hay nada roto
                    if (o.useShapeForLightOcclusion() || claro.useShapeForLightOcclusion() || Math.abs(va - vb) <= Math.max(1, o.getLightBlock(w, oscuro))) {
                        continue;
                    }
                    luz.checkBlock(oscuro.immutable());
                    n++;
                }
            }
        }
        return n;
    }
}
