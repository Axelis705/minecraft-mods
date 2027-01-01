package com.axelismon.serie;

import com.axelismon.Axelismon;
import com.axelismon.MapaIsla;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/**
 * Dibuja el mapa de una zona leyendo los pedazos guardados del mundo, en segundo plano y sin cargarlos. De cada columna guarda qué bloque se ve, a qué
 * altura, cuánta agua tiene encima y su bioma; los colores los pone el cliente con sus texturas. Queda en {@code <mundo>/axelismon/mapa/zonaN_2.bin}.
 */
public final class Cartografo {
    private Cartografo() {
    }

    private static final Map<Integer, byte[]> LISTOS = new ConcurrentHashMap<>();
    private static final Map<Integer, CompletableFuture<byte[]>> EN_ESO = new ConcurrentHashMap<>();
    private static Path carpeta;
    /** Para mezclar poco trabajo a la vez: cuántos pedazos se piden juntos. */
    private static final int TANDA = 24;

    private static String nombre(int zona) {
        return "zona" + zona + "_2.bin";
    }

    static void olvidar() {
        LISTOS.clear();
        for (int i = 1; i <= 9 && carpeta != null; i++) {
            try {
                Files.deleteIfExists(carpeta.resolve("zona" + i + ".bin")); // los de antes de la 1.14.0
                Files.deleteIfExists(carpeta.resolve(nombre(i)));
            } catch (java.io.IOException e) {
                Axelismon.LOG.warn("[Axelismon] {}", e.toString());
            }
        }
    }

    /** El dibujo de esa zona, o null si apenas se está haciendo (hay que volver a pedirlo). */
    public static byte[] pedir(MinecraftServer s, int zona) {
        Path c = s.getWorldPath(LevelResource.ROOT).resolve("axelismon").resolve("mapa");
        if (!c.equals(carpeta)) {
            carpeta = c;
            LISTOS.clear();
        }
        byte[] b = LISTOS.get(zona);
        if (b != null) {
            return b;
        }
        Path f = c.resolve(nombre(zona));
        try {
            if (Files.exists(f)) {
                b = Files.readAllBytes(f);
                LISTOS.put(zona, b);
                return b;
            }
        } catch (java.io.IOException e) {
            Axelismon.LOG.warn("[Axelismon] No se pudo leer {}: {}", f, e.toString());
        }
        ServerLevel w = s.overworld();
        EN_ESO.computeIfAbsent(zona, z -> CompletableFuture.supplyAsync(() -> {
            long t = Util.getMillis();
            byte[] r = dibujar(w, z);
            Axelismon.LOG.info("[Axelismon] Mapa de {} dibujado en {} ms ({} KB)", MapaIsla.NOMBRE[z], Util.getMillis() - t, r.length / 1024);
            try {
                Files.createDirectories(c);
                Files.write(f, r);
            } catch (java.io.IOException e) {
                Axelismon.LOG.warn("[Axelismon] No se pudo guardar {}: {}", f, e.toString());
            }
            return r;
        }, Util.ioPool()).whenComplete((r, e) -> {
            if (r != null) {
                LISTOS.put(z, r);
            } else {
                Axelismon.LOG.error("[Axelismon] No se pudo dibujar el mapa de la zona {}", z, e);
            }
            EN_ESO.remove(z);
        }));
        return null;
    }

    private static final class Dibujo {
        final int[] caja;
        final int ancho;
        final int alto;
        final List<String> bloques = new ArrayList<>(List.of("minecraft:air"));
        final List<String> biomas = new ArrayList<>(List.of("minecraft:plains"));
        final Map<String, Integer> nb = new HashMap<>(Map.of("minecraft:air", 0));
        final Map<String, Integer> nm = new HashMap<>(Map.of("minecraft:plains", 0));
        final short[] que;
        final byte[] altura;
        final byte[] agua;
        final byte[] bioma;

        Dibujo(int[] caja) {
            this.caja = caja;
            ancho = caja[2] - caja[0];
            alto = caja[3] - caja[1];
            que = new short[ancho * alto];
            altura = new byte[ancho * alto];
            agua = new byte[ancho * alto];
            bioma = new byte[ancho * alto];
        }
    }

    public static byte[] dibujar(ServerLevel w, int zona) {
        Dibujo d = new Dibujo(MapaIsla.caja(zona));
        List<ChunkPos> l = new ArrayList<>();
        for (int x = d.caja[0]; x < d.caja[2]; x += 16) {
            for (int z = d.caja[1]; z < d.caja[3]; z += 16) {
                if (MapaIsla.toca(x, z, zona) || MapaIsla.toca(x + 15, z, zona) || MapaIsla.toca(x, z + 15, zona) || MapaIsla.toca(x + 15, z + 15, zona)) {
                    l.add(new ChunkPos(x >> 4, z >> 4));
                }
            }
        }
        for (int i = 0; i < l.size(); i += TANDA) {
            List<CompletableFuture<java.util.Optional<CompoundTag>>> f = new ArrayList<>();
            List<ChunkPos> t = l.subList(i, Math.min(l.size(), i + TANDA));
            // los que están cargados se leen como están ahora (tal vez no se han guardado); los demás, del disco
            List<CompoundTag> vivos = w.getServer().submit(() -> t.stream().map(c -> {
                var q = w.getChunkSource().getChunkNow(c.x, c.z);
                return q == null ? null : net.minecraft.world.level.chunk.storage.ChunkSerializer.write(w, q);
            }).toList()).join();
            for (int j = 0; j < t.size(); j++) {
                f.add(vivos.get(j) != null ? CompletableFuture.completedFuture(java.util.Optional.of(vivos.get(j))) : w.getChunkSource().chunkMap.read(t.get(j)));
            }
            for (int j = 0; j < t.size(); j++) {
                try {
                    var n = f.get(j).join();
                    if (n.isPresent()) {
                        pedazo(d, zona, t.get(j), n.get(), w.getMinBuildHeight());
                    }
                } catch (Exception e) {
                    Axelismon.LOG.warn("[Axelismon] Pedazo {} sin leer: {}", t.get(j), e.toString());
                }
            }
        }
        return juntar(d);
    }

    private static final class Seccion {
        int[] bloques;
        SimpleBitStorage datos;
        boolean[] aire;
        boolean[] liquido;
        int[] biomas;
        SimpleBitStorage datosBioma;

        int bloque(int x, int y, int z) {
            return bloques.length == 1 || datos == null ? 0 : datos.get(y << 8 | z << 4 | x);
        }

        int bioma(int x, int y, int z) {
            return biomas.length == 0 ? 0 : biomas[datosBioma == null ? 0 : datosBioma.get(y >> 2 << 4 | z >> 2 << 2 | x >> 2)];
        }
    }

    private static void pedazo(Dibujo d, int zona, ChunkPos c, CompoundTag n, int minimo) {
        long[] h = n.getCompound("Heightmaps").getLongArray("WORLD_SURFACE");
        // unos pocos pedazos del mapa se guardaron sin sus alturas: en esos se busca desde arriba
        SimpleBitStorage alturas = h.length == 0 ? null : new SimpleBitStorage(9, 256, h);
        Map<Integer, Seccion> s = new HashMap<>();
        for (Tag q : n.getList("sections", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) q;
            if (!t.contains("block_states")) {
                continue;
            }
            Seccion e = new Seccion();
            ListTag p = t.getCompound("block_states").getList("palette", Tag.TAG_COMPOUND);
            e.bloques = new int[p.size()];
            e.aire = new boolean[p.size()];
            e.liquido = new boolean[p.size()];
            for (int i = 0; i < p.size(); i++) {
                String b = p.getCompound(i).getString("Name");
                e.aire[i] = b.endsWith(":air") || b.endsWith("_air") || b.equals("minecraft:barrier") || b.equals("minecraft:light");
                e.liquido[i] = b.equals("minecraft:water") || b.equals("minecraft:seagrass") || b.equals("minecraft:tall_seagrass") || b.startsWith("minecraft:kelp") || b.equals("minecraft:bubble_column");
                e.bloques[i] = e.aire[i] ? 0 : d.nb.computeIfAbsent(b, k -> {
                    d.bloques.add(k);
                    return d.bloques.size() - 1;
                });
            }
            long[] v = t.getCompound("block_states").getLongArray("data");
            e.datos = v.length == 0 ? null : new SimpleBitStorage(Math.max(4, Mth.ceillog2(p.size())), 4096, v);
            ListTag m = t.getCompound("biomes").getList("palette", Tag.TAG_STRING);
            e.biomas = new int[m.size()];
            for (int i = 0; i < m.size(); i++) {
                e.biomas[i] = Math.min(255, d.nm.computeIfAbsent(m.getString(i), k -> {
                    d.biomas.add(k);
                    return d.biomas.size() - 1;
                }));
            }
            long[] g = t.getCompound("biomes").getLongArray("data");
            e.datosBioma = g.length == 0 ? null : new SimpleBitStorage(Mth.ceillog2(m.size()), 64, g);
            s.put((int) t.getByte("Y"), e);
        }
        int cima = s.keySet().stream().mapToInt(q -> q).max().orElse(0) * 16 + 15;
        int bx = c.getMinBlockX();
        int bz = c.getMinBlockZ();
        for (int i = 0; i < 256; i++) {
            int x = i & 15;
            int z = i >> 4;
            int px = bx + x - d.caja[0];
            int pz = bz + z - d.caja[1];
            if (px < 0 || pz < 0 || px >= d.ancho || pz >= d.alto || !MapaIsla.toca(bx + x, bz + z, zona)) {
                continue;
            }
            int y = alturas == null ? cima : alturas.get(i) + minimo - 1;
            int prof = 0;
            for (int pasos = 0; pasos < (alturas == null ? 400 : 60) && y >= minimo; pasos++, y--) {
                Seccion e = s.get(y >> 4);
                if (e == null) {
                    continue;
                }
                int k = e.bloque(x, y & 15, z);
                if (e.aire[k]) {
                    continue;
                }
                if (e.liquido[k] && prof < 40) {
                    prof++;
                    continue;
                }
                int p = pz * d.ancho + px;
                d.que[p] = (short) e.bloques[k];
                d.altura[p] = (byte) Mth.clamp(y + prof - 40, 0, 255);
                d.agua[p] = (byte) prof;
                d.bioma[p] = (byte) e.bioma(x, y & 15, z);
                break;
            }
        }
    }

    private static byte[] juntar(Dibujo d) {
        try {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            try (DataOutputStream w = new DataOutputStream(new DeflaterOutputStream(o, new Deflater(7), 1 << 16))) {
                for (int q : d.caja) {
                    w.writeInt(q);
                }
                for (List<String> l : List.of(d.bloques, d.biomas)) {
                    w.writeShort(l.size());
                    for (String q : l) {
                        w.writeUTF(q);
                    }
                }
                // por planos y restando al vecino: se comprime mucho mejor
                for (short q : d.que) {
                    w.writeByte(q >> 8);
                }
                for (short q : d.que) {
                    w.writeByte(q);
                }
                byte a = 0;
                for (byte q : d.altura) {
                    w.writeByte(q - a);
                    a = q;
                }
                w.write(d.agua);
                w.write(d.bioma);
            }
            return o.toByteArray();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
