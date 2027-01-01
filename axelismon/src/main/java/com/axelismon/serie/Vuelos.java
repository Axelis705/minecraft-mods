package com.axelismon.serie;

import com.axelismon.Aviso;
import com.axelismon.Axelismon;
import com.axelismon.Banco;
import com.axelismon.Config;
import com.axelismon.Cosas;
import com.axelismon.Paradas;
import com.axelismon.Vuelo;
import com.axelismon.VueloPayload;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * El viaje rápido: en cada ciudad hay una parada, y también en los volcanes, los santuarios y otros lugares. Se reclama yendo a ella, y desde entonces se puede volar, pagando poco, entre todas las reclamadas.
 * También el permiso (caro) para volar en los Pokémon propios.
 */
public final class Vuelos {
    private Vuelos() {
    }

    static final Diseno DISENO = new Diseno("paradas.bin", false);
    /** Donde estaban en la 1.13.0: solo sirve para quitarlas de los mundos que ya las tenían. */
    static final Diseno V1 = new Diseno("paradas_v1.bin", false);
    private static final Deque<Long> COLA = new ArrayDeque<>();
    private static final Map<UUID, Integer> CERCA = new HashMap<>();
    /** En el cliente: si al jugador de esta computadora le falta el permiso (lo dice el servidor). */
    public static volatile boolean clienteSinPermiso;

    static void registrar() {
        ServerChunkEvents.CHUNK_LOAD.register((w, c) -> {
            if (w.dimension() == Level.OVERWORLD && Torres.es() && pendiente(Datos.get(), c.getPos().toLong())) {
                synchronized (COLA) {
                    COLA.add(c.getPos().toLong());
                }
            }
        });
        UseBlockCallback.EVENT.register((p, w, mano, hit) -> {
            if (p.isSpectator() || !w.getBlockState(hit.getBlockPos()).is(Cosas.parada)) {
                return InteractionResult.PASS;
            }
            if (mano == InteractionHand.MAIN_HAND && p instanceof ServerPlayer sp) {
                usar(sp, hit.getBlockPos());
            }
            return InteractionResult.SUCCESS;
        });
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> server.execute(() -> mandar(h.getPlayer(), 0)));
        // si se va a medio vuelo, ya pagó: amanece en la parada a la que iba
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            CERCA.remove(h.getPlayer().getUUID());
            if (h.getPlayer().getVehicle() instanceof Vuelo v) {
                Paradas.Parada d = Paradas.de(v.destino);
                h.getPlayer().stopRiding();
                h.getPlayer().setPos(d.x + 0.5, d.y, d.z + 0.5);
                v.discard();
            }
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, s, n) -> !(e.getVehicle() instanceof Vuelo) || s.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
    }

    static boolean pendiente(Datos d, long k) {
        return d.paradas.contains(k) || DISENO.cambios().containsKey(k) && !d.paradasNuevas.contains(k);
    }

    static void tick(MinecraftServer s) {
        Long k;
        synchronized (COLA) {
            k = COLA.poll();
        }
        if (k == null) {
            return;
        }
        Datos d = Datos.get();
        LevelChunk c = s.overworld().getChunkSource().getChunkNow(ChunkPos.getX(k), ChunkPos.getZ(k));
        if (c != null && !d.arreglados.contains(k)) {
            synchronized (COLA) {
                COLA.add(k);
            }
            return;
        }
        if (c == null) {
            return;
        }
        if (d.paradas.remove(k)) {
            Datos.cambio();
            Cartografo.olvidar();
            Axelismon.LOG.info("[Axelismon] Parada vieja: se quitaron {} bloques del pedazo {}", V1.quitar(s.overworld(), c.getPos()), c.getPos());
        }
        if (DISENO.cambios().containsKey(k) && d.paradasNuevas.add(k)) {
            Datos.cambio();
            Cartografo.olvidar();
            Axelismon.LOG.info("[Axelismon] Parada de vuelo: {} bloques en el pedazo {}", DISENO.poner(s.overworld(), c.getPos(), false), c.getPos());
        }
    }

    /** Al llegar cerca de una que no ha reclamado, se le dice qué es. */
    static void segundo(MinecraftServer s) {
        if (!Torres.es()) {
            return;
        }
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            int z = cerca(p, 12);
            if (z != CERCA.getOrDefault(p.getUUID(), 0)) {
                CERCA.put(p.getUUID(), z);
                if (z > 0 && !Datos.jugador(p.getUUID()).paradas.contains(z) && !(p.getVehicle() instanceof Vuelo)) {
                    Aviso.mandar(p, "parada", Aviso.Icono.PLUMA, Aviso.AZUL, "Parada de vuelo", "Haz clic en el poste para reclamarla", "aviso");
                }
            }
        }
    }

    private static int cerca(ServerPlayer p, double d) {
        if (p.level().dimension() != Level.OVERWORLD) {
            return 0;
        }
        for (int i = 1; i <= Paradas.CUANTAS; i++) {
            Paradas.Parada q = Paradas.de(i);
            if (q != null && p.distanceToSqr(q.x + 0.5, q.y, q.z + 0.5) < d * d) {
                return i;
            }
        }
        return 0;
    }

    static void mandar(ServerPlayer p, int aqui) {
        if (!Torres.es() || p.connection == null || !ServerPlayNetworking.canSend(p, VueloPayload.TYPE)) {
            return;
        }
        Datos.Jugador j = Datos.jugador(p.getUUID());
        int r = 0;
        for (int z : j.paradas) {
            r |= 1 << z;
        }
        ServerPlayNetworking.send(p, new VueloPayload(aqui, r, Config.actual.precioVuelo, Config.actual.precioPermisoVuelo, j.permisoVuelo, Config.actual.pedirPermisoVuelo));
    }

    /** Clic en el poste: la primera vez se reclama; después, se elige a dónde ir. Devuelve en qué parada está. */
    public static int usar(ServerPlayer p, BlockPos pos) {
        for (int i = 1; i <= Paradas.CUANTAS; i++) {
            Paradas.Parada q = Paradas.de(i);
            if (q == null || !pos.equals(new BlockPos(q.poste[0], q.poste[1], q.poste[2]))) {
                continue;
            }
            Datos.Jugador j = Datos.jugador(p.getUUID());
            if (j.paradas.add(i)) {
                Datos.cambio();
                Datos.guardar(false);
                Aviso.mandar(p, "", Aviso.Icono.PLUMA, Aviso.ORO, "¡Parada reclamada!", j.paradas.size() == 1 ? "Reclama otra para volar entre las dos" : "Ya puedes volar a " + q.nombre() + " cuando quieras", "zona");
                p.serverLevel().sendParticles(ParticleTypes.FIREWORK, pos.getX() + 0.5, pos.getY() + 1.6, pos.getZ() + 0.5, 40, 0.4, 0.5, 0.4, 0.12);
                mandar(p, j.paradas.size() == 1 ? 0 : i);
            } else {
                mandar(p, i);
            }
            return i;
        }
        return 0;
    }

    /** Lo que elige en la ventana: "ir:7" o "permiso". El servidor revisa todo otra vez. */
    public static boolean pide(ServerPlayer p, String que) {
        if (!Torres.es()) {
            return false;
        }
        if (que.equals("permiso")) {
            return permiso(p);
        }
        return que.matches("ir:\\d{1,2}") && Paradas.de(Integer.parseInt(que.substring(3))) != null && volar(p, Integer.parseInt(que.substring(3)));
    }

    private static boolean permiso(ServerPlayer p) {
        Datos.Jugador j = Datos.jugador(p.getUUID());
        if (j.permisoVuelo) {
            return false;
        }
        long c = Config.actual.precioPermisoVuelo;
        if (!Banco.retirar(p.getUUID(), c)) {
            Aviso.no(p, "vuelo", "No te alcanza", "El permiso cuesta " + Config.formatear(c));
            return false;
        }
        j.permisoVuelo = true;
        Datos.cambio();
        Datos.guardar(true);
        Aviso.mandar(p, "", Aviso.Icono.PLUMA, Aviso.ORO, "¡Permiso de vuelo!", "Ya puedes volar en tus propios Pokémon", "medalla");
        mandar(p, 0);
        return true;
    }

    private static boolean no(ServerPlayer p, String t) {
        Aviso.no(p, "vuelo", "No se puede volar", t);
        return false;
    }

    public static boolean volar(ServerPlayer p, int a) {
        Datos.Jugador j = Datos.jugador(p.getUUID());
        int de = cerca(p, 9);
        Datos.Cupula z = Datos.get().cupulas.get("zona" + Paradas.de(a).zona);
        if (p.isPassenger() || !p.isAlive() || p.isSpectator() || de == a) {
            return false;
        }
        if (de == 0 || !j.paradas.contains(de)) {
            return no(p, "Acércate a una parada que ya sea tuya");
        }
        if (!j.paradas.contains(a)) {
            return no(p, "Primero ve a reclamar esa parada");
        }
        if (z != null && Cupulas.falta(p, z) != null && !p.isCreative()) {
            return no(p, Cupulas.falta(p, z));
        }
        if (Lideres.hay && com.axelismon.compat.CobblemonLideres.enBatalla(p)) {
            return no(p, "Termina tu batalla primero");
        }
        if (!Banco.retirar(p.getUUID(), Config.actual.precioVuelo)) {
            return no(p, "El viaje cuesta " + Config.formatear(Config.actual.precioVuelo));
        }
        ServerLevel w = p.serverLevel();
        Vuelo v = Vuelo.crear(w, de, Vuelo.DESPEGA, Paradas.de(de).pokemon);
        v.destino = a;
        w.addFreshEntity(v);
        w.sendParticles(ParticleTypes.CLOUD, v.getX(), v.getY() + 1.5, v.getZ(), 50, 1.2, 1, 1.2, 0.03);
        w.playSound(null, v.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 0.7f, 1.2f);
        p.startRiding(v, true);
        return true;
    }

    /** Cada tick del vuelo (lo llama la canasta). */
    public static void tick(Vuelo v) {
        ServerLevel w = (ServerLevel) v.level();
        Entity quien = v.getFirstPassenger();
        if (v.fase() != Vuelo.SE_VA && quien == null) {
            v.discard(); // se bajó por un comando, murió o se desconectó
            return;
        }
        if (v.edad % 14 == 0) {
            w.playSound(null, v.getX(), v.getY() + 3, v.getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 0.35f, 1.25f + w.random.nextFloat() * 0.15f);
        }
        if (v.fase() == Vuelo.DESPEGA && v.edad == Vuelo.ESPERA) {
            // que el otro lado vaya cargando
            Vec3 f = Paradas.camino(Paradas.de(v.destino), 0.6);
            BlockPos b = BlockPos.containing(f);
            w.getChunkSource().addRegionTicket(TicketType.PORTAL, new ChunkPos(b), 4, b);
        }
        if (!v.termino()) {
            return;
        }
        if (v.fase() == Vuelo.DESPEGA && quien instanceof ServerPlayer p) {
            Vuelo n = Vuelo.crear(w, v.destino, Vuelo.ATERRIZA, v.pokemon());
            n.destino = v.destino;
            p.stopRiding();
            v.discard();
            if (p.connection == null) {
                p.setPos(n.position());
            } else {
                p.teleportTo(w, n.getX(), n.getY(), n.getZ(), n.getYRot(), 12);
            }
            w.addFreshEntity(n);
            p.startRiding(n, true);
        } else if (v.fase() == Vuelo.ATERRIZA) {
            Paradas.Parada d = Paradas.de(v.zona());
            v.fase(Vuelo.SE_VA);
            quien.stopRiding();
            double g = Math.toRadians(d.mira);
            // se baja por un lado, viendo hacia el poste
            quien.teleportTo(w, d.x + 0.5 - Math.sin(g) * 2.4, d.y, d.z + 0.5 + Math.cos(g) * 2.4, java.util.Set.of(), d.mira, 0);
            quien.fallDistance = 0;
        } else {
            w.sendParticles(ParticleTypes.CLOUD, v.getX(), v.getY() + 2, v.getZ(), 30, 1.5, 1, 1.5, 0.02);
            v.discard();
        }
    }

    // ------------------------------------------------------------------ volar en los propios

    /** ¿Puede despegar en su Pokémon? Lo preguntan el servidor y el cliente de quien maneja. */
    public static boolean puedeVolar(LivingEntity e) {
        if (!(e instanceof Player p) || p.isCreative() || p.isSpectator()) {
            return true;
        }
        if (p.level().isClientSide) {
            return !(clienteSinPermiso && p.isLocalPlayer());
        }
        return !Config.actual.pedirPermisoVuelo || !Torres.es() || Datos.jugador(p.getUUID()).permisoVuelo;
    }

    static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("vuelo").requires(x -> x.hasPermission(2))
                .then(Commands.literal("permiso").then(Commands.argument("jugador", EntityArgument.player())
                        .then(Commands.literal("dar").executes(c -> permiso(c.getSource(), EntityArgument.getPlayer(c, "jugador"), true)))
                        .then(Commands.literal("quitar").executes(c -> permiso(c.getSource(), EntityArgument.getPlayer(c, "jugador"), false)))))
                .then(Commands.literal("parada").then(Commands.argument("jugador", EntityArgument.player())
                        .then(Commands.literal("dar").then(Commands.argument("numero", IntegerArgumentType.integer(1, Paradas.CUANTAS)).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "jugador");
                            Datos.jugador(p.getUUID()).paradas.add(IntegerArgumentType.getInteger(c, "numero"));
                            Datos.cambio();
                            mandar(p, 0);
                            return Parcelas.di(c.getSource(), "Listo: ya puede volar a esa parada.", 1);
                        })))
                        .then(Commands.literal("quitar").executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "jugador");
                            Datos.jugador(p.getUUID()).paradas.clear();
                            Datos.cambio();
                            mandar(p, 0);
                            return Parcelas.di(c.getSource(), "Ya no tiene ninguna parada.", 1);
                        })))));
    }

    private static int permiso(CommandSourceStack s, ServerPlayer p, boolean si) {
        Datos.jugador(p.getUUID()).permisoVuelo = si;
        Datos.cambio();
        mandar(p, 0);
        return Parcelas.di(s, p.getGameProfile().getName() + (si ? " ya tiene" : " ya no tiene") + " permiso para volar.", 1);
    }
}
