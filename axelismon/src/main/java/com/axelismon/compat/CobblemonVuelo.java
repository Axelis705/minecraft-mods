package com.axelismon.compat;

import com.axelismon.Aviso;
import com.axelismon.serie.Permisos;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.riding.RidingStyle;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import kotlin.Unit;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Montarse en un Pokémon pide su permiso: los que vuelan, el de vuelo; los que corren, el de tierra; los que nadan, el de agua. Uno que corre y nada se
 * monta con cualquiera de los dos, pero solo anda por donde tenga permiso. Lo decide el servidor.
 */
public final class CobblemonVuelo {
    private CobblemonVuelo() {
    }

    /** Uno de agua puede caminar un poco hasta llegar al agua: los segundos que lleva en tierra cada quien. */
    private static final Map<UUID, Integer> EN_TIERRA = new HashMap<>();
    private static final int HASTA_EL_AGUA = 12;

    public static void registrar() {
        CobblemonEvents.RIDE_EVENT_PRE.subscribe(Priority.HIGH, e -> {
            if (!e.getPokemon().getPassengers().isEmpty()) {
                return Unit.INSTANCE; // de pasajero de alguien más: cuenta el permiso del que maneja
            }
            Permisos f = falta(e.getPlayer(), e.getPokemon().getRideProp().getBehaviours().keySet());
            if (f != null) {
                e.cancel();
                Aviso.no(e.getPlayer(), "vuelo", "Necesitas el " + f.nombre.toLowerCase(java.util.Locale.ROOT), "Se compra en el ayuntamiento de Pueblo Raíz");
            }
            return Unit.INSTANCE;
        });
    }

    /** El permiso que le falta para montarse en uno que se mueve de esas maneras, o null si puede. */
    public static Permisos falta(LivingEntity p, Set<RidingStyle> estilos) {
        if (estilos.contains(RidingStyle.AIR)) {
            return Permisos.VUELO.tiene(p) ? null : Permisos.VUELO;
        }
        boolean tierra = estilos.contains(RidingStyle.LAND);
        boolean agua = estilos.contains(RidingStyle.LIQUID);
        if (tierra && Permisos.TIERRA.tiene(p) || agua && Permisos.AGUA.tiene(p) || !tierra && !agua) {
            return null;
        }
        return tierra ? Permisos.TIERRA : Permisos.AGUA;
    }

    /** El permiso que le falta para seguir andando así, o null. "lleva": segundos que lleva por tierra con uno que nada. */
    public static Permisos falta(LivingEntity p, Set<RidingStyle> estilos, RidingStyle va, int lleva) {
        return switch (va) {
            case AIR -> Permisos.VUELO.tiene(p) ? null : Permisos.VUELO;
            case LIQUID -> Permisos.AGUA.tiene(p) ? null : Permisos.AGUA;
            case LAND -> Permisos.TIERRA.tiene(p) || estilos.contains(RidingStyle.AIR) && Permisos.VUELO.tiene(p)
                    || estilos.contains(RidingStyle.LIQUID) && Permisos.AGUA.tiene(p) && lleva <= HASTA_EL_AGUA ? null : Permisos.TIERRA;
        };
    }

    /** Cada segundo: el que entró al agua, salió a tierra o despegó sin permiso, se baja. */
    public static void segundo(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (!(p.getVehicle() instanceof PokemonEntity e) || e.getControllingPassenger() != p || e.getRidingController() == null || e.getRidingController().getContext() == null) {
                EN_TIERRA.remove(p.getUUID());
                continue;
            }
            RidingStyle va = e.getRidingController().getContext().getStyle();
            int lleva = va == RidingStyle.LAND ? EN_TIERRA.merge(p.getUUID(), 1, Integer::sum) : 0;
            if (va != RidingStyle.LAND) {
                EN_TIERRA.remove(p.getUUID());
            }
            Permisos f = falta(p, e.getRideProp().getBehaviours().keySet(), va, lleva);
            if (f != null) {
                p.stopRiding();
                p.fallDistance = 0;
                EN_TIERRA.remove(p.getUUID());
                Aviso.no(p, "vuelo", "Necesitas el " + f.nombre.toLowerCase(java.util.Locale.ROOT), f == Permisos.AGUA ? "Tu Pokémon no puede llevarte por el agua" : "Se compra en el ayuntamiento de Pueblo Raíz");
            }
        }
    }
}
