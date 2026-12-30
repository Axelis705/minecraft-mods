package com.axelismon;

import com.axelismon.compat.CnpcCompat;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/** Axelismon: la moneda propia del servidor (saldo virtual por jugador). */
public final class Axelismon implements ModInitializer {
    public static final String ID = "axelismon";
    public static final Logger LOG = LoggerFactory.getLogger("Axelismon");

    private static MinecraftServer servidor;

    @Override
    public void onInitialize() {
        Config.cargar();
        PayloadTypeRegistry.playS2C().register(SaldoPayload.TYPE, SaldoPayload.CODEC);

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> Comandos.registrar(dispatcher));

        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            servidor = server;
            Config.cargar();
            Banco.abrir(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            Banco.cerrar();
            servidor = null;
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer p = handler.getPlayer();
            boolean nueva = Banco.abrirCuenta(p.getUUID(), p.getGameProfile().getName());
            if (nueva) {
                LOG.info("[Axelismon] Cuenta nueva para {} con {}", p.getGameProfile().getName(), Config.formatear(Banco.saldo(p.getUUID())));
            }
            enviarSaldo(p);
        });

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
            ServerPlayer p = s.getPlayerList().getPlayer(id);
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
        ServerPlayNetworking.send(p, new SaldoPayload(Banco.saldo(p.getUUID()), c.nombre, c.simbolo, c.formato, c.separadorMiles));
    }

    public static void enviarATodos() {
        MinecraftServer s = servidor;
        if (s != null) {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                enviarSaldo(p);
            }
        }
    }
}
