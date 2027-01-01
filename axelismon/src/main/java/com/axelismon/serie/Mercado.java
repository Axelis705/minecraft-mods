package com.axelismon.serie;

import com.axelismon.Axelismon;
import com.axelismon.Config;
import com.google.gson.Gson;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * El centro comercial: la plaza de las cajas, 16 locales para las tiendas de los jugadores, los jardines y los adornos. El diseño
 * (data/axelismon/mercado.bin, hecho con herramientas/mercado) se pone una sola vez por pedazo, y solo donde el mapa sigue como venía: lo que
 * alguien ya haya cambiado se respeta.
 */
public final class Mercado {
    private Mercado() {
    }

    private static final int X0 = -272;
    private static final int Z0 = 402;
    private static final int X1 = -56;
    private static final int Z1 = 618;
    private static final long LOCALES = Long.MIN_VALUE;

    static final Diseno DISENO = new Diseno("mercado.bin", true);

    private static final class Local {
        String nombre = "";
        int[] min;
        int[] max;
    }

    private static final Deque<Long> COLA = new ArrayDeque<>();

    /** ¿Es la isla de Meridian Vale, con su centro comercial en el lugar de siempre? */
    private static boolean es(Datos d) {
        Datos.Cupula c = d.cupulas.get("mercado");
        return c != null && c.x0 == X0 && c.z0 == Z0;
    }

    private static boolean dentro(double x, double z) {
        return x >= X0 && x <= X1 && z >= Z0 && z <= Z1;
    }

    /** Mundos de antes: desde ahora se entra desde el día 1, sin medalla. */
    static void preparar(Datos d) {
        if (es(d)) {
            d.cupulas.get("mercado").medalla = 0;
            d.cupulas.get("mercado").dia = 1;
        }
    }

    static void registrar() {
        ServerChunkEvents.CHUNK_LOAD.register((w, c) -> {
            if (w.dimension() == Level.OVERWORLD && dentro(c.getPos().getMiddleBlockX(), c.getPos().getMiddleBlockZ()) && es(Datos.get())) {
                synchronized (COLA) {
                    COLA.add(c.getPos().toLong());
                }
            }
        });
        // los vendedores que traía el mapa aquí: ahora es de los jugadores
        ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
            if (w.dimension() == Level.OVERWORLD && dentro(e.getX(), e.getZ()) && vendedor(e) && es(Datos.get())) {
                w.getServer().execute(e::discard);
            }
        });
    }

    static boolean vendedor(Entity e) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals("cobbledollars:cobble_merchant") && e.getTags().stream().anyMatch(t -> t.startsWith("clerk"));
    }

    /** Si ahí todavía falta poner el diseño. */
    static boolean falta(BlockPos p) {
        return dentro(p.getX(), p.getZ()) && es(Datos.get()) && !Datos.get().mercado.contains(ChunkPos.asLong(p));
    }

    static void tick(MinecraftServer s) {
        Datos d = Datos.get();
        if (es(d) && d.mercado.add(LOCALES)) {
            locales(d);
            Datos.cambio();
        }
        for (int i = 0; i < 2; i++) {
            Long k;
            synchronized (COLA) {
                k = COLA.poll();
            }
            if (k == null) {
                return;
            }
            LevelChunk c = s.overworld().getChunkSource().getChunkNow(ChunkPos.getX(k), ChunkPos.getZ(k));
            if (c != null && !d.arreglados.contains(k)) {
                // primero lo que flotaba (Arreglos), para que el mapa esté como cuando se hizo el diseño
                synchronized (COLA) {
                    COLA.add(k);
                }
                return;
            }
            if (c != null && d.mercado.add(k)) {
                Datos.cambio();
                int n = poner(s.overworld(), c.getPos(), false);
                if (n > 0) {
                    Axelismon.LOG.info("[Axelismon] Centro comercial: {} bloques en el pedazo {}", n, c.getPos());
                }
            }
        }
    }

    /** Pone el diseño en ese pedazo; "todo" no revisa lo que había antes. Devuelve cuántos bloques cambió. */
    public static int poner(ServerLevel w, ChunkPos c, boolean todo) {
        return DISENO.poner(w, c, todo);
    }

    private static void locales(Datos d) {
        try (InputStreamReader r = new InputStreamReader(Mercado.class.getResourceAsStream("/data/axelismon/locales.json"), StandardCharsets.UTF_8)) {
            for (Local l : new Gson().fromJson(r, Local[].class)) {
                Datos.Parcela p = new Datos.Parcela();
                p.mundo = "minecraft:overworld";
                p.min = l.min;
                p.max = l.max;
                p.precio = Config.actual.precioLocal;
                if (d.parcelas.values().stream().noneMatch(x -> x.choca(p))) {
                    d.parcelas.putIfAbsent(l.nombre, p);
                }
            }
        } catch (Exception e) {
            Axelismon.LOG.error("[Axelismon] No se pudieron crear los locales", e);
        }
    }
}
