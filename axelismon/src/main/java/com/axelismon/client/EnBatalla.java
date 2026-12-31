package com.axelismon.client;

import com.cobblemon.mod.common.client.CobblemonClient;
import net.fabricmc.loader.api.FabricLoader;

/** Si se está viendo una batalla de Cobblemon: ahí la esquina de arriba a la derecha es del rival. */
final class EnBatalla {
    private EnBatalla() {
    }

    private static final boolean HAY = FabricLoader.getInstance().isModLoaded("cobblemon");

    static boolean si() {
        return HAY && Cobble.si();
    }

    private static final class Cobble {
        static boolean si() {
            return CobblemonClient.INSTANCE.getBattle() != null;
        }
    }
}
