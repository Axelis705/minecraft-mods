package com.axelismon.serie;

import com.axelismon.Aviso;
import com.axelismon.Axelismon;
import com.google.gson.Gson;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Lo que hay por la isla fuera de las ciudades: un campamento por zona, con dos entrenadores que pagan una vez al día, y las ruinas, cada una con un
 * cofre que le da algo distinto a cada jugador. Se hacen con herramientas/lugares.
 */
public final class Lugares {
    private Lugares() {
    }

    public static final class Lugar {
        /** "campamento", "ruina" o "ayuntamiento" (este sí está en la ciudad: Pueblo Raíz). */
        public String tipo = "";
        public int zona;
        public int x;
        public int y;
        public int z;
        /** Solo las ruinas: dónde está su cofre. */
        public int[] cofre;
    }

    static final Diseno DISENO = new Diseno("lugares.bin", false);
    private static final Deque<Long> COLA = new ArrayDeque<>();
    private static final long CAMPISTAS = Long.MIN_VALUE;
    private static volatile List<Lugar> todos;
    private static volatile java.util.Set<Long> cofres;

    public static List<Lugar> todos() {
        if (todos == null) {
            try (InputStreamReader r = new InputStreamReader(Lugares.class.getResourceAsStream("/data/axelismon/lugares.json"), StandardCharsets.UTF_8)) {
                todos = List.of(new Gson().fromJson(r, Lugar[].class));
            } catch (Exception e) {
                Axelismon.LOG.error("[Axelismon] No se pudieron leer los campamentos y las ruinas", e);
                todos = List.of();
            }
        }
        return todos;
    }

    /** ¿Es el cofre de una ruina? */
    public static boolean cofre(BlockPos p) {
        return cofres().contains(p.asLong());
    }

    /** Dónde está el cofre de cada ruina. */
    public static java.util.Set<Long> cofres() {
        if (cofres == null) {
            java.util.Set<Long> s = new java.util.HashSet<>();
            todos().stream().filter(l -> l.cofre != null).forEach(l -> s.add(BlockPos.asLong(l.cofre[0], l.cofre[1], l.cofre[2])));
            cofres = s;
        }
        return cofres;
    }

    static boolean pendiente(Datos d, long k) {
        return DISENO.cambios().containsKey(k) && !d.campamentos.contains(k);
    }

    static void registrar() {
        ServerChunkEvents.CHUNK_LOAD.register((w, c) -> {
            if (w.dimension() == Level.OVERWORLD && Torres.es() && pendiente(Datos.get(), c.getPos().toLong())) {
                synchronized (COLA) {
                    COLA.add(c.getPos().toLong());
                }
            }
        });
    }

    static void tick(MinecraftServer s) {
        Datos d = Datos.get();
        if (Torres.es() && d.campamentos.add(CAMPISTAS)) {
            Lideres.colocar(d);
            Datos.cambio();
        }
        Long k;
        synchronized (COLA) {
            k = COLA.poll();
        }
        LevelChunk c = k == null ? null : s.overworld().getChunkSource().getChunkNow(ChunkPos.getX(k), ChunkPos.getZ(k));
        if (c == null) {
            return;
        }
        if (!d.arreglados.contains(k) || Torres.pendiente(d, k)) {
            synchronized (COLA) {
                COLA.add(k);
            }
            return;
        }
        if (d.campamentos.add(k)) {
            Datos.cambio();
            Cartografo.olvidar();
            Axelismon.LOG.info("[Axelismon] Campamentos y ruinas: {} bloques en el pedazo {}", DISENO.poner(s.overworld(), c.getPos(), false), c.getPos());
        }
    }

    /** La primera vez que alguien llega a uno, se le dice qué es. */
    static void segundo(MinecraftServer s) {
        if (!Torres.es()) {
            return;
        }
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.level().dimension() != Level.OVERWORLD || p.isSpectator()) {
                continue;
            }
            for (int i = 0; i < todos().size(); i++) {
                Lugar l = todos().get(i);
                if (p.distanceToSqr(l.x + 0.5, l.y, l.z + 0.5) < 20 * 20 && Datos.jugador(p.getUUID()).descubiertos.add(l.tipo + ":" + l.x + "," + l.z)) {
                    Datos.cambio();
                    switch (l.tipo) {
                        case "campamento" -> Aviso.mandar(p, "lugar", Aviso.Icono.ESPADA, Aviso.AZUL, "Campamento de entrenadores", "¿Te animas a pelear?", "zona");
                        case "ruina" -> Aviso.mandar(p, "lugar", Aviso.Icono.ESTRELLA, Aviso.ORO, "Ruinas antiguas", "¿Qué habrá adentro?", "zona");
                        default -> Aviso.mandar(p, "lugar", Aviso.Icono.ESCUDO, Aviso.VERDE, "Ayuntamiento", "Aquí se compran los permisos para montar Pokémon", "zona");
                    }
                }
            }
        }
    }
}
