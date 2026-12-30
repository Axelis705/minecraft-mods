package com.axelismon.compat;

import com.axelismon.Axelismon;
import com.axelismon.Banco;
import com.axelismon.Config;
import net.cnpccobblemon.pokemon.economy.Economy;
import net.cnpccobblemon.pokemon.economy.EconomyProvider;
import net.minecraft.server.level.ServerPlayer;

/**
 * Conexión con CNPC Cobblemon Trainers (sus tiendas, entrenadores, tutores y premios cobran y pagan con nuestra moneda).
 *
 * <p>Esta clase es la única que toca clases de ese mod, y solo se carga si está instalado
 * ({@code FabricLoader.isModLoaded("cnpc_cobblemon")}): sin él, Java nunca la abre y el juego no se cae.
 */
public final class CnpcCompat {
    private CnpcCompat() {
    }

    public static void registrar() {
        Economy.register(new Proveedor(), Config.actual.prioridadCnpc);
        Axelismon.LOG.info("[Axelismon] Conectado con CNPC Cobblemon Trainers (prioridad {}): sus NPCs usan {}", Config.actual.prioridadCnpc,
                Config.actual.nombre);
    }

    static final class Proveedor implements EconomyProvider {
        @Override
        public String id() {
            return Axelismon.ID;
        }

        @Override
        public String currencyName() {
            return Config.actual.nombre;
        }

        @Override
        public long getBalance(ServerPlayer player) {
            Banco.abrirCuenta(player.getUUID(), player.getGameProfile().getName());
            return Banco.saldo(player.getUUID());
        }

        @Override
        public boolean withdraw(ServerPlayer player, long amount) {
            if (amount == 0) {
                return true;
            }
            Banco.abrirCuenta(player.getUUID(), player.getGameProfile().getName());
            return Banco.retirar(player.getUUID(), amount);
        }

        @Override
        public boolean deposit(ServerPlayer player, long amount) {
            if (amount == 0) {
                return true;
            }
            Banco.abrirCuenta(player.getUUID(), player.getGameProfile().getName());
            return Banco.depositar(player.getUUID(), amount);
        }

        @Override
        public String format(long amount) {
            return Config.formatear(amount);
        }
    }
}
