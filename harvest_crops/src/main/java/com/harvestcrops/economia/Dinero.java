package com.harvestcrops.economia;

import com.axeliscore.data.PlayerStore;
import com.axeliscore.plat.Nbt;
import com.harvestcrops.HarvestCrops;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/**
 * El dinero de cada jugador (monedas de la granja). Es de cada quien: con él decide si mejora su arma o se compra otra. Se guarda con el
 * jugador y le llega a su juego (para la pantalla y el contador).
 */
public final class Dinero {
    private static final String M = HarvestCrops.MODID;

    private Dinero() {
    }

    public static CompoundTag datos(ServerPlayer p) {
        return PlayerStore.of(p, M);
    }

    public static int de(ServerPlayer p) {
        return Nbt.i(datos(p), "dinero");
    }

    /** Suma (o resta, si es negativo) y avisa al jugador con el número que sube. {@code motivo}: para el registro y el aviso. */
    public static void sumar(ServerPlayer p, int n, String motivo) {
        if (n == 0) {
            return;
        }
        CompoundTag d = datos(p);
        int nuevo = Math.max(0, Nbt.i(d, "dinero") + n);
        d.putInt("dinero", nuevo);
        if (n > 0) {
            d.putInt("ganado", Nbt.i(d, "ganado") + n);
        }
        d.putInt("ultimo", n);
        d.putString("motivo", motivo);
        d.putLong("cuando", p.level().getGameTime());
        PlayerStore.save(p, M);
        HarvestCrops.LOGGER.info("HARVEST_DINERO {} {}{} ({}) = {}", p.getGameProfile().getName(), n > 0 ? "+" : "", n, motivo, nuevo);
    }

    /** Gasta si alcanza. true = pagó. */
    public static boolean pagar(ServerPlayer p, int n) {
        if (de(p) < n) {
            return false;
        }
        sumar(p, -n, "compra");
        return true;
    }
}
