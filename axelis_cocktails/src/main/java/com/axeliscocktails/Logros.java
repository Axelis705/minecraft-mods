package com.axeliscocktails;

import com.axeliscore.data.PlayerStore;
import com.axeliscore.plat.Nbt;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Lo que cada jugador ya probó y preparó (para las palomitas del recetario) y sus récords: cócteles hechos, mejor show de flair y
 * brindis. Se guarda con el jugador y le llega a su cliente.
 */
public final class Logros {
    private Logros() {
    }

    private static CompoundTag datos(ServerPlayer p) {
        return PlayerStore.of(p, Cocktails.MODID);
    }

    private static boolean agregar(ServerPlayer p, String lista, String id) {
        CompoundTag d = datos(p);
        CompoundTag l = Nbt.c(d, lista);
        if (Nbt.b(l, id)) {
            return false;
        }
        l.putBoolean(id, true);
        d.put(lista, l);
        PlayerStore.save(p, Cocktails.MODID);
        return true;
    }

    /** Lo probó. */
    public static void tomo(ServerPlayer p, String id) {
        agregar(p, "probados", id);
    }

    /** Lo preparó (un cóctel): la primera vez se avisa. */
    public static void preparo(ServerPlayer p, String id) {
        if (agregar(p, "preparados", id) && !id.equals(com.axeliscocktails.bebida.Tragos.RARA)) {
            com.axeliscore.fx.Fx.toast(p, com.axeliscocktails.registry.ModRegistry.stack(id), Component.translatable("axelis_cocktails.logro.nuevo"),
                    Component.translatable("item.axelis_cocktails." + id), 0xE8B84A);
        }
    }

    /** Algo que se cuenta (brindis, shows...). */
    public static void evento(ServerPlayer p, String clave) {
        CompoundTag d = datos(p);
        d.putInt("n_" + clave, Nbt.i(d, "n_" + clave) + 1);
        PlayerStore.save(p, Cocktails.MODID);
    }

    /** Récord del mejor show de flair. */
    public static void flair(ServerPlayer p, int puntos) {
        CompoundTag d = datos(p);
        if (puntos > Nbt.i(d, "flair_record")) {
            d.putInt("flair_record", puntos);
            PlayerStore.save(p, Cocktails.MODID);
        }
    }
}
