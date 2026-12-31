package com.celular.fab;

import net.minecraft.server.MinecraftServer;

public final class ServerLifecycleHooks {
    static volatile MinecraftServer actual;

    private ServerLifecycleHooks() {
    }

    public static MinecraftServer getCurrentServer() {
        return actual;
    }
}
