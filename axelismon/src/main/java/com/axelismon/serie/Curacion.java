package com.axelismon.serie;

import com.axelismon.Aviso;
import com.axelismon.compat.CobblemonNiveles;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.SignBlockEntity;

/** Los letreros "HEAL PARTY" de Meridian Vale curan de verdad al equipo (en seis ciudades no hay máquina de curar). */
final class Curacion {
    private Curacion() {
    }

    static boolean esDeCurar(SignBlockEntity s) {
        StringBuilder t = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            t.append(s.getFrontText().getMessage(i, false).getString()).append(' ');
        }
        return t.toString().toUpperCase(java.util.Locale.ROOT).contains("HEAL PARTY");
    }

    static boolean letrero(ServerPlayer p, SignBlockEntity s) {
        if (!esDeCurar(s) || !FabricLoader.getInstance().isModLoaded("cobblemon")) {
            return false;
        }
        boolean ok = CobblemonNiveles.curar(p);
        if (ok) {
            Aviso.mandar(p, "curar", Aviso.Icono.CORAZON, Aviso.VERDE, "Equipo curado", "Tus Pokémon quedaron como nuevos", "curar");
        } else {
            Aviso.no(p, "curar", "Ahora no", "No puedes curar en plena batalla");
        }
        return true;
    }
}
