package com.axelismon.serie;

import com.axelismon.Axelismon;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.io.DataInputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Una construcción guardada en data/axelismon/*.bin: qué bloque va en cada lugar y cuál había antes en el mapa original. */
final class Diseno {
    private static final int BANDERAS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    record Cambio(BlockPos p, BlockState nuevo, BlockState antes) {
    }

    private final String archivo;
    /** Comparar lo que había con todos sus detalles, o solo qué bloque era. */
    private final boolean exacto;
    private Map<Long, List<Cambio>> cambios;

    Diseno(String archivo, boolean exacto) {
        this.archivo = archivo;
        this.exacto = exacto;
    }

    /** Lo pone en ese pedazo, solo donde el mapa sigue como venía ("todo": sin revisar). Devuelve cuántos bloques cambió. */
    int poner(ServerLevel w, ChunkPos c, boolean todo) {
        int n = 0;
        for (Cambio q : cambios().getOrDefault(c.toLong(), List.of())) {
            BlockState hay = w.getBlockState(q.p);
            if (todo || hay == q.antes || !exacto && hay.is(q.antes.getBlock())) {
                w.setBlock(q.p, q.nuevo, BANDERAS);
                n++;
            }
        }
        return n;
    }

    /** Lo deshace: donde sigue puesto, regresa lo que traía el mapa. */
    int quitar(ServerLevel w, ChunkPos c) {
        int n = 0;
        for (Cambio q : cambios().getOrDefault(c.toLong(), List.of())) {
            if (w.getBlockState(q.p).is(q.nuevo.getBlock())) {
                BlockState b = q.antes;
                if (b.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock) {
                    b = b.setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true); // que no se caigan solas
                }
                w.setBlock(q.p, b, BANDERAS);
                n++;
            }
        }
        return n;
    }

    Map<Long, List<Cambio>> cambios() {
        if (cambios == null) {
            cambios = new HashMap<>();
            try (DataInputStream r = new DataInputStream(new GZIPInputStream(Diseno.class.getResourceAsStream("/data/axelismon/" + archivo)))) {
                BlockState[] b = new BlockState[r.readUnsignedShort()];
                for (int i = 0; i < b.length; i++) {
                    b[i] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), r.readUTF(), false).blockState();
                }
                for (int n = r.readInt(); n > 0; n--) {
                    BlockPos p = new BlockPos(r.readShort(), r.readShort(), r.readShort());
                    cambios.computeIfAbsent(ChunkPos.asLong(p), k -> new ArrayList<>()).add(new Cambio(p, b[r.readUnsignedShort()], b[r.readUnsignedShort()]));
                }
            } catch (Exception e) {
                Axelismon.LOG.error("[Axelismon] No se pudo leer el diseño {}", archivo, e);
                cambios = new HashMap<>();
            }
        }
        return cambios;
    }
}
