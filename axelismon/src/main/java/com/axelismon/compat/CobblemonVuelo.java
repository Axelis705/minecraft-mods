package com.axelismon.compat;

import com.axelismon.Aviso;
import com.axelismon.serie.Vuelos;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.riding.RidingStyle;
import kotlin.Unit;

/** Montarse en un Pokémon que solo vuela pide el permiso. Los que corren o nadan se montan siempre; para despegar decide DespegueMixin. */
public final class CobblemonVuelo {
    private CobblemonVuelo() {
    }

    public static void registrar() {
        CobblemonEvents.RIDE_EVENT_PRE.subscribe(Priority.HIGH, e -> {
            var estilos = e.getPokemon().getRideProp().getBehaviours().keySet();
            if (estilos.contains(RidingStyle.AIR) && !Vuelos.puedeVolar(e.getPlayer())) {
                if (estilos.size() == 1) {
                    e.cancel();
                }
                Aviso.no(e.getPlayer(), "vuelo", estilos.size() == 1 ? "Necesitas permiso de vuelo" : "Sin permiso para volar",
                        estilos.size() == 1 ? "Se compra en cualquier parada de vuelo" : "Puedes montarlo, pero no despegar");
            }
            return Unit.INSTANCE;
        });
    }
}
