package com.axeliscore.data;

import com.axeliscore.AxelisCore;
import com.axeliscore.plat.Plat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Dar logros (los de la pantalla de progreso de Minecraft) desde el código, igual en todas las versiones. Se escriben en
 * {@code data/mod/advancements/nombre.json} con un criterio que el juego nunca cumple solo:
 * <pre>
 *     "criteria": {"hecho": {"trigger": "minecraft:impossible"}}
 *
 *     Logros.dar(jugador, Ids.rl("mimod", "campana"));
 *     Logros.dar(jugador, Ids.rl("mimod", "variantes"), "brasa");     // uno de varios criterios
 * </pre>
 * El icono y el fondo se escriben como en 1.20.1; las demás versiones se convierten al armar el mod.
 */
public final class Logros {
    private Logros() {
    }

    /** Le da un logro entero (su criterio "hecho"). true si lo acaba de ganar. */
    public static boolean dar(ServerPlayer p, ResourceLocation id) {
        return dar(p, id, "hecho");
    }

    /** Le cumple un criterio de un logro. true si apenas lo cumplió. */
    public static boolean dar(ServerPlayer p, ResourceLocation id, String criterio) {
        if (p == null || p.connection == null || Plat.server(p) == null) {
            return false;                       // los jugadores de mentira de las pruebas no tienen logros
        }
        //#if MC >= 1.20.2
        //$$ var a = Plat.server(p).getAdvancements().get(id);
        //#else
        var a = Plat.server(p).getAdvancements().getAdvancement(id);
        //#endif
        if (a == null) {
            AxelisCore.LOGGER.warn("Axelis Core: no existe el logro {}", id);
            return false;
        }
        return p.getAdvancements().award(a, criterio);
    }

    /** ¿Ya lo tiene completo? */
    public static boolean tiene(ServerPlayer p, ResourceLocation id) {
        if (p == null || Plat.server(p) == null) {
            return false;
        }
        //#if MC >= 1.20.2
        //$$ var a = Plat.server(p).getAdvancements().get(id);
        //#else
        var a = Plat.server(p).getAdvancements().getAdvancement(id);
        //#endif
        return a != null && p.getAdvancements().getOrStartProgress(a).isDone();
    }
}
