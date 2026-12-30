package net.cnpccobblemon.pokemon.economy;

import net.minecraft.server.level.ServerPlayer;

/** Copia de la interfaz de CNPC Cobblemon Trainers 1.0.3 (MIT), sacada de su jar: solo para compilar y probar. */
public interface EconomyProvider {
    String id();

    String currencyName();

    long getBalance(ServerPlayer player);

    boolean withdraw(ServerPlayer player, long amount);

    boolean deposit(ServerPlayer player, long amount);

    default String format(long amount) {
        return amount + " " + currencyName();
    }
}
