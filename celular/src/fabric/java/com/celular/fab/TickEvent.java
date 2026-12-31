package com.celular.fab;

import net.minecraft.server.MinecraftServer;

public final class TickEvent {
    public static final class ServerTickEvent {
        public record Post(MinecraftServer server) {
            public MinecraftServer getServer() {
                return server;
            }
        }
    }
}
