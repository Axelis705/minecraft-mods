package com.axelismon;

import com.axelismon.compat.CnpcCompat;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Axelismon: la moneda propia del servidor (saldo virtual por jugador). */
public final class Axelismon implements ModInitializer {
    public static final String ID = "axelismon";
    public static final Logger LOG = LoggerFactory.getLogger("Axelismon");

    private static MinecraftServer servidor;
    /** Lo último que se le mandó a cada jugador (para avisarle solo cuando cambia). */
    private static final Map<UUID, Long> ENVIADO = new HashMap<>();
    private static int reloj;
    private static final Map<UUID, Integer> RECIEN_LLEGADOS = new HashMap<>();

    @Override
    public void onInitialize() {
        Config.cargar();
        Cosas.registrar();
        PayloadTypeRegistry.playS2C().register(SaldoPayload.TYPE, SaldoPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(AvisoPayload.TYPE, AvisoPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CharlaPayload.TYPE, CharlaPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CajaPayload.TYPE, CajaPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(MapaPayload.TYPE, MapaPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(TiempoPayload.TYPE, TiempoPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(VueloPayload.TYPE, VueloPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(EquipoPayload.TYPE, EquipoPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SenalPayload.TYPE, SenalPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(DuenoPayload.TYPE, DuenoPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(RespuestaPayload.TYPE, RespuestaPayload.CODEC);

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            Comandos.registrar(dispatcher);
            com.axelismon.serie.Serie.comandos(dispatcher);
        });
        com.axelismon.serie.Serie.registrar();

        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            servidor = server;
            Config.cargar();
            Banco.abrir(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            Banco.cerrar();
            servidor = null;
            ENVIADO.clear();
        });
        // cada segundo se revisa el saldo de los conectados: con CobbleDollars el dinero también cambia en sus tiendas y batallas
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!RECIEN_LLEGADOS.isEmpty()) {
                var it = RECIEN_LLEGADOS.entrySet().iterator();
                while (it.hasNext()) {
                    var e = it.next();
                    if (e.getValue() > 1) {
                        e.setValue(e.getValue() - 1);
                        continue;
                    }
                    it.remove();
                    ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
                    if (p != null) {
                        bienvenida(p);
                    }
                }
            }
            if (++reloj % 20 != 0) {
                return;
            }
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                Long antes = ENVIADO.get(p.getUUID());
                if (antes == null || antes != Banco.saldo(p.getUUID())) {
                    enviarSaldo(p);
                }
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ENVIADO.remove(handler.getPlayer().getUUID());
            RECIEN_LLEGADOS.remove(handler.getPlayer().getUUID());
        });

        // la cuenta se abre 2 ticks después de entrar: así CobbleDollars ya terminó de cargar su saldo y el saldo inicial no se pisa
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> RECIEN_LLEGADOS.put(handler.getPlayer().getUUID(), 2));

        Banco.alCambiar = Axelismon::alCambiarSaldo;

        if (FabricLoader.getInstance().isModLoaded("cnpc_cobblemon")) {
            try {
                CnpcCompat.registrar();
            } catch (Throwable t) {
                // una versión distinta de CNPC no debe tumbar el servidor
                LOG.error("[Axelismon] No se pudo conectar con CNPC Cobblemon Trainers: {}", t.toString());
            }
        } else {
            LOG.info("[Axelismon] CNPC Cobblemon Trainers no está instalado: la moneda funciona sola");
        }
    }

    private static void bienvenida(ServerPlayer p) {
        boolean nueva = Banco.abrirCuenta(p.getUUID(), p.getGameProfile().getName());
        if (nueva) {
            LOG.info("[Axelismon] Cuenta nueva para {} con {}", p.getGameProfile().getName(), Config.formatear(Banco.saldo(p.getUUID())));
        }
        enviarSaldo(p);
    }

    public static MinecraftServer servidor() {
        return servidor;
    }

    private static void alCambiarSaldo(UUID id) {
        MinecraftServer s = servidor;
        if (s == null) {
            return;
        }
        // los cambios pueden llegar de otro hilo (otro mod): la pantalla se avisa desde el hilo del servidor
        s.execute(() -> {
            ServerPlayer p = s.getPlayerList() == null ? null : s.getPlayerList().getPlayer(id);
            if (p != null) {
                enviarSaldo(p);
            }
        });
    }

    /** Le manda su saldo a la esquina de la pantalla (solo si el jugador tiene el mod en su juego). */
    public static void enviarSaldo(ServerPlayer p) {
        if (!ServerPlayNetworking.canSend(p, SaldoPayload.TYPE)) {
            return;
        }
        Config c = Config.actual;
        long s = Banco.saldo(p.getUUID());
        ENVIADO.put(p.getUUID(), s);
        ServerPlayNetworking.send(p, new SaldoPayload(s, c.nombre, c.simbolo, c.formato, c.separadorMiles));
    }

    public static void enviarATodos() {
        MinecraftServer s = servidor;
        ENVIADO.clear();
        if (s != null && s.getPlayerList() != null) {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                enviarSaldo(p);
            }
        }
    }
}
