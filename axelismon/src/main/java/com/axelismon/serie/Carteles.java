package com.axelismon.serie;

import com.axelismon.Axelismon;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;

/**
 * Quita los carteles que trae el mapa. Cada pedazo de la isla se limpia una sola vez, la primera que se carga: los carteles que pongan después los
 * jugadores se quedan. Todo lo quitado se anota en {@code <mundo>/axelismon/carteles.txt}, y /carteles devolver lo vuelve a poner.
 */
public final class Carteles {
    private Carteles() {
    }

    private static final Deque<Long> COLA = new ArrayDeque<>();
    private static List<String> devolver = List.of();
    private static int va;

    static void registrar() {
        ServerChunkEvents.CHUNK_LOAD.register((w, c) -> {
            if (Datos.get().sinCarteles && w.dimension() == Level.OVERWORLD && !Datos.get().limpios.contains(c.getPos().toLong())) {
                synchronized (COLA) {
                    COLA.add(c.getPos().toLong());
                }
            }
        });
    }

    private static Path archivo(MinecraftServer s) {
        return s.getWorldPath(LevelResource.ROOT).resolve("axelismon").resolve("carteles.txt");
    }

    static void tick(MinecraftServer s) {
        for (int i = 0; i < 24 && va < devolver.size(); i++) {
            poner(s, devolver.get(va++));
            if (va == devolver.size()) {
                devolver = List.of();
                va = 0;
                try {
                    Files.move(archivo(s), archivo(s).resolveSibling("carteles-devueltos.txt"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception e) {
                    Axelismon.LOG.warn("[Axelismon] No se pudo mover carteles.txt: {}", e.toString());
                }
            }
        }
        if (!Datos.get().sinCarteles) {
            return;
        }
        for (int i = 0; i < 200; i++) {
            Long k;
            synchronized (COLA) {
                k = COLA.poll();
            }
            if (k == null) {
                return;
            }
            LevelChunk c = s.overworld().getChunkSource().getChunkNow(ChunkPos.getX(k), ChunkPos.getZ(k));
            if (c != null) {
                limpiar(s.overworld(), c);
            }
        }
    }

    /** Devuelve cuántos quitó. */
    public static int limpiar(ServerLevel w, LevelChunk c) {
        if (!Datos.get().limpios.add(c.getPos().toLong())) {
            return 0;
        }
        Datos.cambio();
        List<BlockPos> l = new ArrayList<>();
        c.getBlockEntities().forEach((p, b) -> {
            if (b instanceof SignBlockEntity) {
                l.add(p.immutable());
            }
        });
        StringBuilder t = new StringBuilder();
        for (BlockPos p : l) {
            BlockState st = w.getBlockState(p);
            SignBlockEntity b = (SignBlockEntity) w.getBlockEntity(p);
            if (b == null) {
                continue;
            }
            t.append(p.getX()).append(' ').append(p.getY()).append(' ').append(p.getZ()).append('\t').append(BlockStateParser.serialize(st)).append('\t')
                    .append(b.saveWithoutMetadata(w.registryAccess())).append('\n');
            boolean cura = Curacion.esDeCurar(b);
            w.setBlock(p, st.getFluidState().createLegacyBlock(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            if (cura) {
                maquina(w, p, st);
            }
        }
        if (!t.isEmpty()) {
            try {
                Files.createDirectories(archivo(w.getServer()).getParent());
                Files.writeString(archivo(w.getServer()), t, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Exception e) {
                Axelismon.LOG.error("[Axelismon] No se pudo anotar los carteles quitados: {}", e.toString());
            }
        }
        return l.size();
    }

    /** Los carteles de curar eran la única forma de curar en seis ciudades: en su lugar queda una máquina de Cobblemon. */
    private static void maquina(ServerLevel w, BlockPos p, BlockState cartel) {
        Block m = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("cobblemon", "healing_machine"));
        if (m == Blocks.AIR) {
            return;
        }
        BlockPos q = p;
        for (int i = 0; i < 4 && w.getBlockState(q.below()).getCollisionShape(w, q.below()).isEmpty(); i++) {
            q = q.below();
        }
        if (!w.getBlockState(q).canBeReplaced()) {
            q = p;
        }
        BlockState st = m.defaultBlockState();
        if (st.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            net.minecraft.core.Direction d = cartel.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? cartel.getValue(BlockStateProperties.HORIZONTAL_FACING)
                    : cartel.hasProperty(BlockStateProperties.ROTATION_16)
                    ? net.minecraft.core.Direction.fromYRot(cartel.getValue(BlockStateProperties.ROTATION_16) * 22.5) : net.minecraft.core.Direction.NORTH;
            st = st.setValue(BlockStateProperties.HORIZONTAL_FACING, d);
        }
        w.setBlock(q, st, Block.UPDATE_ALL);
        Axelismon.LOG.info("[Axelismon] Máquina de curar en {} (en lugar del cartel)", q.toShortString());
    }

    private static void poner(MinecraftServer s, String linea) {
        try {
            String[] a = linea.split("\t", 3);
            String[] n = a[0].split(" ");
            BlockPos p = new BlockPos(Integer.parseInt(n[0]), Integer.parseInt(n[1]), Integer.parseInt(n[2]));
            ServerLevel w = s.overworld();
            w.getChunkAt(p);
            BlockState st = BlockStateParser.parseForBlock(w.holderLookup(Registries.BLOCK), a[1], false).blockState();
            w.setBlock(p, st, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            BlockEntity b = w.getBlockEntity(p);
            if (b != null) {
                CompoundTag t = TagParser.parseTag(a[2]);
                b.loadWithComponents(t, w.registryAccess());
                b.setChanged();
                w.sendBlockUpdated(p, st, st, Block.UPDATE_CLIENTS);
            }
        } catch (Exception e) {
            Axelismon.LOG.warn("[Axelismon] No se pudo devolver un cartel: {}", e.toString());
        }
    }

    static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("carteles").requires(x -> x.hasPermission(2))
                .then(Commands.literal("quitar").executes(c -> {
                    Datos.get().sinCarteles = true;
                    // lo que ya está cargado alrededor de los jugadores; lo demás se limpia al cargarse
                    MinecraftServer s = c.getSource().getServer();
                    int r = s.getPlayerList().getViewDistance() + 2;
                    Set<Long> l = new java.util.HashSet<>();
                    for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                        ChunkPos.rangeClosed(p.chunkPosition(), r).forEach(k -> l.add(k.toLong()));
                    }
                    ChunkPos.rangeClosed(new ChunkPos(s.overworld().getSharedSpawnPos()), 4).forEach(k -> l.add(k.toLong()));
                    synchronized (COLA) {
                        COLA.addAll(l);
                    }
                    return Parcelas.di(c.getSource(), "Se quitan los carteles del mapa. Los lejanos desaparecen al acercarse.", 1);
                }))
                .then(Commands.literal("devolver").executes(c -> {
                    MinecraftServer s = c.getSource().getServer();
                    Datos.get().sinCarteles = false;
                    Datos.get().limpios.clear();
                    try {
                        devolver = Files.exists(archivo(s)) ? Files.readAllLines(archivo(s), StandardCharsets.UTF_8) : List.of();
                    } catch (Exception e) {
                        return Parcelas.di(c.getSource(), "No se pudo leer la lista: " + e, 0);
                    }
                    va = 0;
                    return Parcelas.di(c.getSource(), "Vuelven " + devolver.size() + " carteles.", devolver.size());
                })));
    }
}
