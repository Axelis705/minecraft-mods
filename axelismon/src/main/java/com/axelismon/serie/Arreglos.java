package com.axelismon.serie;

import com.axelismon.Axelismon;
import com.google.gson.Gson;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Arregla lo que el mapa trae flotando, una sola vez por pedazo de isla: las cadenas de las lámparas llegan hasta su techo, los puestos del mercado
 * bajan al suelo, y los merenderos y un farol recuperan sus postes. La lista fija (data/axelismon/arreglos.json) se sacó revisando el mapa entero.
 */
public final class Arreglos {
    private Arreglos() {
    }

    private static final int BANDERAS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final int TECHO = 14;

    /** postes: x, y de abajo, y de arriba, z, bloque. baja: grupos de bloques que van un lugar más abajo. */
    private static final class Lista {
        List<List<Object>> postes = List.of();
        List<int[][]> baja = List.of();
    }

    private static final Deque<Long> COLA = new ArrayDeque<>();
    private static Map<Long, List<Runnable>> fijos;
    private static ServerLevel mundo;

    static void registrar() {
        ServerChunkEvents.CHUNK_LOAD.register((w, c) -> {
            Datos d = Datos.get();
            if (w.dimension() == Level.OVERWORLD && d.cupulas.containsKey("zona2") && !d.arreglados.contains(c.getPos().toLong())) {
                synchronized (COLA) {
                    COLA.add(c.getPos().toLong());
                }
            }
        });
    }

    static void tick(MinecraftServer s) {
        for (int i = 0; i < 60; i++) {
            Long k;
            synchronized (COLA) {
                k = COLA.poll();
            }
            if (k == null) {
                return;
            }
            LevelChunk c = s.overworld().getChunkSource().getChunkNow(ChunkPos.getX(k), ChunkPos.getZ(k));
            if (c != null) {
                arreglar(s.overworld(), c);
            }
        }
    }

    /** Devuelve cuántas cosas arregló en ese pedazo. */
    public static int arreglar(ServerLevel w, LevelChunk c) {
        if (!Datos.get().arreglados.add(c.getPos().toLong())) {
            return 0;
        }
        Datos.cambio();
        int n = cadenas(w, c);
        mundo = w;
        for (Runnable r : fijos().getOrDefault(c.getPos().toLong(), List.of())) {
            r.run();
            n++;
        }
        if (n > 0) {
            Axelismon.LOG.info("[Axelismon] {} arreglos en el pedazo {}", n, c.getPos());
        }
        return n;
    }

    private static int cadenas(ServerLevel w, LevelChunk c) {
        List<BlockPos> l = new ArrayList<>();
        for (int i = 0; i < c.getSectionsCount(); i++) {
            LevelChunkSection s = c.getSection(i);
            if (s.hasOnlyAir() || !s.maybeHas(b -> b.is(Blocks.CHAIN))) {
                continue;
            }
            int y0 = c.getMinBuildHeight() + i * 16;
            for (int q = 0; q < 4096; q++) {
                BlockState b = s.getBlockState(q & 15, q >> 8, q >> 4 & 15);
                if (b.is(Blocks.CHAIN) && b.getValue(ChainBlock.AXIS) == Direction.Axis.Y) {
                    l.add(new BlockPos(c.getPos().getMinBlockX() + (q & 15), y0 + (q >> 8), c.getPos().getMinBlockZ() + (q >> 4 & 15)));
                }
            }
        }
        int n = 0;
        for (BlockPos p : l) {
            BlockState arriba = w.getBlockState(p.above());
            if (arriba.getBlock() instanceof SlabBlock && arriba.getValue(SlabBlock.TYPE) == SlabType.TOP) {
                // media losa pegada arriba: deja medio bloque de hueco
                w.setBlock(p.above(), arriba.setValue(SlabBlock.TYPE, SlabType.DOUBLE).setValue(SlabBlock.WATERLOGGED, false), BANDERAS);
                n++;
            } else if (arriba.isAir()) {
                int alto = 1;
                while (alto <= TECHO && w.getBlockState(p.above(alto)).isAir()) {
                    alto++;
                }
                if (alto <= TECHO) {
                    for (int i = 1; i < alto; i++) {
                        w.setBlock(p.above(i), w.getBlockState(p), BANDERAS);
                    }
                    n++;
                }
            }
        }
        return n;
    }

    private static Map<Long, List<Runnable>> fijos() {
        if (fijos == null) {
            fijos = new HashMap<>();
            try (InputStreamReader r = new InputStreamReader(Arreglos.class.getResourceAsStream("/data/axelismon/arreglos.json"), StandardCharsets.UTF_8)) {
                Lista l = new Gson().fromJson(r, Lista.class);
                for (List<Object> p : l.postes) {
                    int x = num(p.get(0));
                    int z = num(p.get(3));
                    poner(x, z, () -> poste(x, num(p.get(1)), num(p.get(2)), z, (String) p.get(4)));
                }
                for (int[][] g : l.baja) {
                    poner(g[0][0], g[0][2], () -> bajar(g));
                }
            } catch (Exception e) {
                Axelismon.LOG.error("[Axelismon] No se pudo leer la lista de arreglos", e);
            }
        }
        return fijos;
    }

    private static int num(Object o) {
        return ((Number) o).intValue();
    }

    private static void poner(int x, int z, Runnable r) {
        fijos.computeIfAbsent(ChunkPos.asLong(x >> 4, z >> 4), k -> new ArrayList<>()).add(r);
    }

    private static void poste(int x, int y0, int y1, int z, String bloque) {
        Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(bloque));
        for (int y = y0; y <= y1; y++) {
            BlockPos p = new BlockPos(x, y, z);
            if (mundo.getBlockState(p).isAir()) {
                mundo.setBlock(p, b.defaultBlockState(), BANDERAS);
            }
        }
    }

    /** Baja el grupo un bloque, de abajo hacia arriba y con lo que tengan dentro (fogatas, barriles). */
    private static void bajar(int[][] g) {
        List<BlockPos> l = new ArrayList<>();
        for (int[] q : g) {
            l.add(new BlockPos(q[0], q[1], q[2]));
        }
        l.sort(Comparator.comparingInt(BlockPos::getY));
        // si ya pusieron algo debajo, se deja como está
        for (BlockPos p : l) {
            if (!l.contains(p.below()) && !mundo.getBlockState(p.below()).canBeReplaced()) {
                return;
            }
        }
        for (BlockPos p : l) {
            BlockState b = mundo.getBlockState(p);
            if (b.isAir()) {
                continue;
            }
            BlockEntity e = mundo.getBlockEntity(p);
            CompoundTag t = e == null ? null : e.saveWithoutMetadata(mundo.registryAccess());
            if (e != null) {
                mundo.removeBlockEntity(p);
            }
            mundo.setBlock(p, Blocks.AIR.defaultBlockState(), BANDERAS);
            mundo.setBlock(p.below(), b, BANDERAS);
            BlockEntity f = mundo.getBlockEntity(p.below());
            if (t != null && f != null) {
                f.loadWithComponents(t, mundo.registryAccess());
                f.setChanged();
            }
        }
    }
}
