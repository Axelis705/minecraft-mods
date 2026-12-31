package com.celular.fab;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

public enum FMLPaths {
    GAMEDIR, CONFIGDIR;

    public Path get() {
        FabricLoader f = FabricLoader.getInstance();
        return this == GAMEDIR ? f.getGameDir() : f.getConfigDir();
    }
}
