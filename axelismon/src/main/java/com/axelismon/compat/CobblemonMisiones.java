package com.axelismon.compat;

import com.axelismon.Axelismon;
import com.axelismon.serie.Misiones;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.battles.model.actor.ActorType;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon;
import com.cobblemon.mod.common.pokemon.Pokemon;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;
import java.util.UUID;

/** Avisa a las misiones de lo que pasa en Cobblemon: capturas y batallas ganadas. Solo se carga si Cobblemon está instalado. */
public final class CobblemonMisiones {
    private CobblemonMisiones() {
    }

    public static void registrar() {
        CobblemonEvents.POKEMON_CAPTURED.subscribe(Priority.NORMAL, e -> {
            Misiones.avance(e.getPlayer(), "capturar", palabras(e.getPokemon()), 1);
        });
        CobblemonEvents.BATTLE_VICTORY.subscribe(Priority.NORMAL, e -> {
            if (e.getWasWildCapture() || Axelismon.servidor() == null) {
                return;
            }
            for (BattleActor gana : e.getWinners()) {
                for (UUID id : gana.getPlayerUUIDs()) {
                    ServerPlayer p = Axelismon.servidor().getPlayerList().getPlayer(id);
                    if (p == null) {
                        continue;
                    }
                    for (BattleActor pierde : e.getLosers()) {
                        if (pierde.getType() == ActorType.NPC) {
                            Misiones.avance(p, "entrenador", "", 1);
                        } else if (pierde.getType() == ActorType.WILD) {
                            for (BattlePokemon b : pierde.getPokemonList()) {
                                Misiones.avance(p, "vencer", palabras(b.getEffectedPokemon()), 1);
                            }
                        }
                    }
                }
            }
        });
    }

    /** La especie y sus tipos: "charizard fire flying". */
    public static String palabras(Pokemon p) {
        StringBuilder s = new StringBuilder(p.getSpecies().getResourceIdentifier().getPath());
        p.getTypes().forEach(t -> s.append(' ').append(t.getShowdownId().toLowerCase(Locale.ROOT)));
        return s.toString();
    }
}
