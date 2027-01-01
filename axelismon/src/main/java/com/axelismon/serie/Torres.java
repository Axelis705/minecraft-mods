package com.axelismon.serie;

import com.axelismon.Aviso;
import com.axelismon.Axelismon;
import com.axelismon.MapaIsla;
import com.axelismon.MapaPayload;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.stream.Collectors;

/** Las 9 torres, una por zona y fuera de su ciudad: se sube, se vence al vigía y esa parte de la isla aparece en el mapa (tecla M). */
public final class Torres {
    private Torres() {
    }

    static final Diseno DISENO = new Diseno("torres.bin", false);
    /** Los árboles del mapa que chocaban con una torre, enteros. */
    static final Diseno ARBOLES = new Diseno("torres_arboles.bin", false);
    /** Donde estaban antes: 1.11.0 (adentro de las ciudades) y 1.12.0 (junto al camino). Solo sirven para quitarlas de los mundos que ya las tenían. */
    static final Diseno V1 = new Diseno("torres_v1.bin", false);
    static final Diseno ARBOLES_V1 = new Diseno("torres_arboles_v1.bin", false);
    static final Diseno V2 = new Diseno("torres_v2.bin", false);
    static final Diseno ARBOLES_V2 = new Diseno("torres_arboles_v2.bin", false);
    private static final Deque<Long> COLA = new ArrayDeque<>();
    private static final long VIGIAS = Long.MIN_VALUE;
    private static final int TROZO = 200_000;

    /** ¿Es la isla de Meridian Vale? */
    static boolean es() {
        return Datos.get().cupulas.containsKey("zona2") && Datos.get().cupulas.containsKey("gimnasio1");
    }

    static void registrar() {
        ServerChunkEvents.CHUNK_LOAD.register((w, c) -> {
            if (w.dimension() == Level.OVERWORLD && es() && pendiente(Datos.get(), c.getPos().toLong())) {
                synchronized (COLA) {
                    COLA.add(c.getPos().toLong());
                }
            }
        });
        // el vigía que se quedó donde estaba la torre vieja
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
            Entrenador t = Lideres.de(e);
            Datos.Puesto q = t == null || !t.torre ? null : Datos.get().lideres.get(t.id);
            if (q != null && e.distanceToSqr(q.x, q.y, q.z) > 40 * 40) {
                w.getServer().execute(e::discard);
            }
        });
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> server.execute(() -> estado(h.getPlayer(), 0)));
    }

    private static boolean pendiente(Datos d, long k) {
        return DISENO.cambios().containsKey(k) && !d.torresLejos.contains(k) || ARBOLES.cambios().containsKey(k) && !d.clarosLejos.contains(k)
                || d.torres.contains(k) || d.arboles.contains(k) || d.torresAfuera.contains(k) || d.claros.contains(k);
    }

    static void tick(MinecraftServer s) {
        Datos d = Datos.get();
        if (es() && d.torresLejos.add(VIGIAS)) {
            d.torres.remove(VIGIAS);
            d.torresAfuera.remove(VIGIAS);
            Entrenador.todos().values().stream().filter(t -> t.torre).forEach(t -> d.lideres.remove(t.id)); // se mudan con su torre
            Lideres.colocar(d);
            Datos.cambio();
        }
        // el generador de la isla (para el mar de afuera) y nadie más allá de las nubes, llegue como llegue
        com.axelismon.Orilla.generador = es() ? s.overworld().getChunkSource().getGenerator() : null;
        if (es() && s.getTickCount() % 5 == 0) {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                orilla(p);
            }
        }
        Long k;
        synchronized (COLA) {
            k = COLA.poll();
        }
        if (k == null) {
            return;
        }
        LevelChunk c = s.overworld().getChunkSource().getChunkNow(ChunkPos.getX(k), ChunkPos.getZ(k));
        if (c == null) {
            return;
        }
        int fuera = quitar(s, c.getPos(), d.torres, V1) + quitar(s, c.getPos(), d.arboles, ARBOLES_V1) + quitar(s, c.getPos(), d.torresAfuera, V2) + quitar(s, c.getPos(), d.claros, ARBOLES_V2);
        if (fuera > 0) {
            Datos.cambio();
            Cartografo.olvidar();
            Axelismon.LOG.info("[Axelismon] Torre vieja: se quitaron {} bloques del pedazo {}", fuera, c.getPos());
        }
        if (ARBOLES.cambios().containsKey(k) && d.clarosLejos.add(k)) {
            Datos.cambio();
            ARBOLES.poner(s.overworld(), c.getPos(), false);
        }
        if (DISENO.cambios().containsKey(k) && d.torresLejos.add(k)) {
            Datos.cambio();
            Cartografo.olvidar();
            Axelismon.LOG.info("[Axelismon] Torre: {} bloques en el pedazo {}", DISENO.poner(s.overworld(), c.getPos(), false), c.getPos());
        }
    }

    private static int quitar(MinecraftServer s, ChunkPos c, java.util.Set<Long> tienen, Diseno que) {
        return tienen.remove(c.toLong()) ? que.quitar(s.overworld(), c) : 0;
    }

    /** Si se pasó de las nubes (con un comando, una perla...), lo regresa a este lado. */
    public static boolean orilla(ServerPlayer p) {
        if (p.isSpectator() || p.level().dimension() != Level.OVERWORLD || com.axelismon.Orilla.distancia(p.getX(), p.getZ()) < -com.axelismon.Orilla.MARGEN + 6) {
            return false;
        }
        var a = com.axelismon.Orilla.meter(p.position(), com.axelismon.Orilla.MARGEN + 3);
        p.stopRiding();
        p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        p.fallDistance = 0;
        if (p.connection == null) {
            p.setPos(a);
        } else {
            p.teleportTo(p.serverLevel(), a.x, a.y, a.z, p.getYRot(), p.getXRot());
        }
        return true;
    }

    // ------------------------------------------------------------------ el mapa de cada quien

    private static boolean abierta(ServerPlayer p, int zona) {
        Datos.Cupula c = Datos.get().cupulas.get("zona" + zona);
        return c == null || Cupulas.falta(p, c) == null;
    }

    static void estado(ServerPlayer p, int nueva) {
        if (!es() || p.connection == null || !ServerPlayNetworking.canSend(p, MapaPayload.TYPE)) {
            return;
        }
        String si = Datos.jugador(p.getUUID()).mapas.stream().map(String::valueOf).collect(Collectors.joining(","));
        String abre = java.util.stream.IntStream.rangeClosed(1, 9).filter(i -> abierta(p, i)).mapToObj(String::valueOf).collect(Collectors.joining(","));
        // por qué no puede entrar todavía a cada ciudad y a cada gimnasio
        java.util.List<String> faltan = new java.util.ArrayList<>();
        for (int i = 1; i <= 9; i++) {
            for (String que : new String[]{"zona", "gimnasio"}) {
                Datos.Cupula c = Datos.get().cupulas.get(que + i);
                String f = c == null ? null : Cupulas.falta(p, c);
                if (f != null) {
                    faltan.add(que.charAt(0) + "" + i + "=" + f.replace("vence a ???", "vence al líder anterior").replace(";", ",").replace("|", ""));
                }
            }
        }
        ServerPlayNetworking.send(p, new MapaPayload(0, si + "|" + abre + "|" + nueva + "|" + String.join(";", faltan), 0, 0, new byte[0]));
    }

    /** Venció al vigía de esa zona. */
    public static void descubrir(ServerPlayer p, int zona) {
        if (Datos.jugador(p.getUUID()).mapas.add(zona)) {
            Datos.cambio();
            Cartografo.pedir(p.server, zona); // que vaya quedando listo mientras platica
            Aviso.mandar(p, "", Aviso.Icono.ESTRELLA, Aviso.ORO, "¡Mapa descubierto!", MapaIsla.NOMBRE[zona] + " ya está en tu mapa (M)", "zona");
            estado(p, zona);
        }
    }

    /** El cliente pide cómo va ("estado") o el dibujo de una zona que ya descubrió. */
    static void pide(ServerPlayer p, String que) {
        if (!es() || !que.matches("estado|[1-9]")) {
            return;
        }
        if (que.equals("estado")) {
            estado(p, 0);
            return;
        }
        int z = Integer.parseInt(que);
        if (!Datos.jugador(p.getUUID()).mapas.contains(z) || !ServerPlayNetworking.canSend(p, MapaPayload.TYPE)) {
            return;
        }
        byte[] b = Cartografo.pedir(p.server, z);
        if (b == null) {
            ServerPlayNetworking.send(p, new MapaPayload(z, "", 0, 0, new byte[0]));
            return;
        }
        int n = (b.length + TROZO - 1) / TROZO;
        for (int i = 0; i < n; i++) {
            ServerPlayNetworking.send(p, new MapaPayload(z, "", i, n, java.util.Arrays.copyOfRange(b, i * TROZO, Math.min(b.length, (i + 1) * TROZO))));
        }
    }

    static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("mapa").requires(x -> x.hasPermission(2))
                .then(Commands.literal("dar").then(Commands.argument("jugador", EntityArgument.player()).then(Commands.argument("zona", IntegerArgumentType.integer(1, 9)).executes(c -> {
                    descubrir(EntityArgument.getPlayer(c, "jugador"), IntegerArgumentType.getInteger(c, "zona"));
                    return Parcelas.di(c.getSource(), "Listo.", 1);
                }))))
                .then(Commands.literal("quitar").then(Commands.argument("jugador", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "jugador");
                    Datos.jugador(p.getUUID()).mapas.clear();
                    Datos.jugador(p.getUUID()).vencidos.keySet().removeIf(k -> Entrenador.todos().containsKey(k) && Entrenador.todos().get(k).torre);
                    estado(p, 0);
                    return Parcelas.di(c.getSource(), "Su mapa quedó en blanco.", 1);
                })))
                .then(Commands.literal("redibujar").executes(c -> {
                    Cartografo.olvidar();
                    return Parcelas.di(c.getSource(), "El mapa se vuelve a dibujar cuando alguien lo abra.", 1);
                })));
    }
}
