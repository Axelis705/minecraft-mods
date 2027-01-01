package com.axelismon.serie;

import com.axelismon.Axelismon;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.io.DataInputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

/**
 * El repaso de la 1.14.0, una sola vez por pedazo de isla y cuando sus vecinos ya están cargados: une las cercas, muros y cristales que el mapa trae
 * sueltos, arregla el faro, completa los árboles que quedaron recortados junto a las torres, regresa la tierra a como estaba y quita los árboles que
 * crecieron de los retoños de adorno encima de las casas.
 */
public final class Repaso {
    private Repaso() {
    }

    private static final int BANDERAS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final int POR_TICK = 6;
    /** Hasta dónde llega un árbol alrededor de su retoño. */
    private static final int COPA = 7;
    static final Diseno FARO = new Diseno("faro.bin", false);
    /** Hojas que la 1.13.0 quitó de más (eran de árboles que se quedan). */
    private static final Diseno REPONER = new Diseno("torres_reponer.bin", false);
    private static final Set<Block> SUELO = Set.of(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.PODZOL, Blocks.DIRT_PATH, Blocks.MOSS_BLOCK, Blocks.SAND, Blocks.RED_SAND, Blocks.GRAVEL);

    private static final Deque<Long> COLA = new ArrayDeque<>();
    /** Los que esperan a que cargue algún vecino. */
    private static final Set<Long> ESPERAN = new HashSet<>();

    private static Map<Long, Map<BlockPos, Block>> retonos;
    /** Troncos y hojas que ya traía el mapa cerca de los retoños: esos no se tocan. */
    private static Set<BlockPos> originales;

    static void registrar() {
        ServerChunkEvents.CHUNK_LOAD.register((w, c) -> {
            if (w.dimension() != Level.OVERWORLD || !Torres.es()) {
                return;
            }
            synchronized (COLA) {
                if (!Datos.get().repasados.contains(c.getPos().toLong())) {
                    COLA.add(c.getPos().toLong());
                }
                for (int i = 0; i < 9 && !ESPERAN.isEmpty(); i++) {
                    long v = ChunkPos.asLong(c.getPos().x + i % 3 - 1, c.getPos().z + i / 3 - 1);
                    if (ESPERAN.remove(v)) {
                        COLA.add(v);
                    }
                }
            }
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
            synchronized (COLA) {
                COLA.clear();
                ESPERAN.clear();
            }
        });
    }

    static void tick(MinecraftServer s) {
        for (int i = 0; i < POR_TICK; i++) {
            Long k;
            synchronized (COLA) {
                k = COLA.poll();
            }
            if (k == null) {
                return;
            }
            Datos d = Datos.get();
            ServerLevel w = s.overworld();
            int cx = ChunkPos.getX(k);
            int cz = ChunkPos.getZ(k);
            LevelChunk c = w.getChunkSource().getChunkNow(cx, cz);
            if (c == null || d.repasados.contains(k)) {
                continue; // ya se hizo, o se descargó: vuelve cuando se cargue otra vez
            }
            boolean faltan = false;
            for (int q = 0; q < 9; q++) {
                faltan |= w.getChunkSource().getChunkNow(cx + q % 3 - 1, cz + q / 3 - 1) == null;
            }
            synchronized (COLA) {
                if (faltan) {
                    ESPERAN.add(k);
                    continue;
                }
                if (!d.arreglados.contains(k) || Torres.pendiente(d, k) || Vuelos.pendiente(d, k) || Lugares.pendiente(d, k)) {
                    COLA.add(k); // primero lo demás
                    continue;
                }
            }
            repasar(w, c);
        }
    }

    /** Devuelve cuántos bloques cambió. */
    public static int repasar(ServerLevel w, LevelChunk c) {
        ChunkPos p = c.getPos();
        if (!Datos.get().repasados.add(p.toLong())) {
            return 0;
        }
        Datos.cambio();
        int faro = FARO.poner(w, p, false);
        int hojas = REPONER.poner(w, p, false) + Torres.ARBOLES.poner(w, p, false);
        int tierra = tierra(w, p);
        int arboles = arboles(w, p);
        int cercas = unir(w, c);
        if (faro + hojas + tierra + arboles > 0) {
            Cartografo.olvidar();
        }
        int n = faro + hojas + tierra + arboles + cercas;
        if (n > 0) {
            Axelismon.LOG.info("[Axelismon] Repaso del pedazo {}: {} cercas, {} hojas, {} de suelo, {} de árboles crecidos, {} del faro", p, cercas, hojas, tierra, arboles, faro);
        }
        return n;
    }

    // ------------------------------------------------------------------ cercas, muros y cristales

    private static boolean une(BlockState b) {
        return b.getBlock() instanceof FenceBlock || b.getBlock() instanceof WallBlock || b.getBlock() instanceof IronBarsBlock;
    }

    /** Las que están junto a otra y no se tocan, se conectan como si se acabaran de poner. Un poste solo, pegado a una pared, se queda como está. */
    private static int unir(ServerLevel w, LevelChunk c) {
        int n = 0;
        for (int i = 0; i < c.getSectionsCount(); i++) {
            LevelChunkSection s = c.getSection(i);
            if (s.hasOnlyAir() || !s.maybeHas(Repaso::une)) {
                continue;
            }
            int y0 = c.getMinBuildHeight() + i * 16;
            for (int q = 0; q < 4096; q++) {
                BlockState b = s.getBlockState(q & 15, q >> 8, q >> 4 & 15);
                if (!une(b)) {
                    continue;
                }
                BlockPos p = new BlockPos(c.getPos().getMinBlockX() + (q & 15), y0 + (q >> 8), c.getPos().getMinBlockZ() + (q >> 4 & 15));
                BlockState r = b;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    BlockState v = w.getBlockState(p.relative(d));
                    if (une(v) || v.getBlock() instanceof FenceGateBlock) {
                        r = r.updateShape(d, v, w, p, p.relative(d));
                    }
                }
                if (r != b && une(r)) {
                    w.setBlock(p, r, BANDERAS);
                    n++;
                }
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ la tierra de donde estuvieron las torres viejas

    private static int tierra(ServerLevel w, ChunkPos c) {
        Set<BlockPos> ahora = new HashSet<>();
        for (Diseno d : List.of(Torres.DISENO, Torres.ARBOLES, Vuelos.DISENO, Lugares.DISENO)) {
            d.cambios().getOrDefault(c.toLong(), List.of()).forEach(q -> ahora.add(q.p()));
        }
        int n = 0;
        for (Diseno d : List.of(Torres.V1, Torres.ARBOLES_V1, Torres.V2, Torres.ARBOLES_V2, Vuelos.V1)) {
            for (Diseno.Cambio q : d.cambios().getOrDefault(c.toLong(), List.of())) {
                BlockState hay = w.getBlockState(q.p());
                if (!ahora.contains(q.p()) && !hay.is(q.antes().getBlock()) && SUELO.contains(hay.getBlock()) && SUELO.contains(q.antes().getBlock()) && !Proteccion.puesto(w, q.p())) {
                    w.setBlock(q.p(), q.antes(), BANDERAS);
                    n++;
                }
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ retoños que crecieron

    private static void leer() {
        retonos = new HashMap<>();
        originales = new HashSet<>();
        try (DataInputStream r = new DataInputStream(new java.io.BufferedInputStream(new GZIPInputStream(Repaso.class.getResourceAsStream("/data/axelismon/retonos.bin"))))) {
            Block[] t = new Block[r.readUnsignedShort()];
            for (int i = 0; i < t.length; i++) {
                t[i] = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(r.readUTF()));
            }
            for (int n = r.readInt(); n > 0; n--) {
                BlockPos p = new BlockPos(r.readShort(), r.readShort(), r.readShort());
                retonos.computeIfAbsent(ChunkPos.asLong(p), k -> new HashMap<>()).put(p, t[r.readUnsignedByte()]);
            }
            for (int n = r.readInt(); n > 0; n--) {
                originales.add(new BlockPos(r.readShort(), r.readShort(), r.readShort()));
            }
        } catch (Exception e) {
            Axelismon.LOG.error("[Axelismon] No se pudo leer la lista de retoños", e);
        }
    }

    /** Donde había un retoño del mapa y ahora hay un tronco: se quita ese árbol y se regresa el retoño. */
    private static int arboles(ServerLevel w, ChunkPos c) {
        if (retonos == null) {
            leer();
        }
        int n = 0;
        for (Map.Entry<BlockPos, Block> e : retonos.getOrDefault(c.toLong(), Map.of()).entrySet()) {
            BlockPos p = e.getKey();
            if (!w.getBlockState(p).is(BlockTags.LOGS) || Proteccion.puesto(w, p)) {
                continue;
            }
            String madera = BuiltInRegistries.BLOCK.getKey(e.getValue()).getPath().replace("_sapling", "");
            Block tronco = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(madera + "_log"));
            Block hoja = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(madera + "_leaves"));
            List<BlockPos> quita = new ArrayList<>();
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-COPA, 0, -COPA), p.offset(COPA, 15, COPA))) {
                BlockState b = w.getBlockState(q);
                if ((b.is(tronco) || b.is(hoja) && !b.getValue(LeavesBlock.PERSISTENT)) && !originales.contains(q) && !Proteccion.puesto(w, q)) {
                    quita.add(q.immutable());
                }
            }
            quita.forEach(q -> w.setBlock(q, Blocks.AIR.defaultBlockState(), BANDERAS));
            n += quita.size();
            if (w.getBlockState(p).isAir() && e.getValue().defaultBlockState().canSurvive(w, p)) {
                w.setBlock(p, e.getValue().defaultBlockState(), BANDERAS);
            }
        }
        return n;
    }
}
