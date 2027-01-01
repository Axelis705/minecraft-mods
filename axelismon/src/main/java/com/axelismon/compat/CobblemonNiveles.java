package com.axelismon.compat;

import com.axelismon.Axelismon;
import com.axelismon.Config;
import com.axelismon.serie.Serie;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.pokemon.evolution.Evolution;
import com.cobblemon.mod.common.api.pokemon.evolution.PreEvolution;
import com.cobblemon.mod.common.api.pokemon.requirement.Requirement;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import com.cobblemon.mod.common.pokemon.requirements.LevelRequirement;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/** Pone el nivel de los Pokémon salvajes al aparecer: del 1 al máximo del día. Solo se carga si Cobblemon está instalado. */
public final class CobblemonNiveles {
    private CobblemonNiveles() {
    }

    public static void registrar() {
        // al final (LOWEST), para que ningún otro mod de niveles lo vuelva a cambiar
        CobblemonEvents.POKEMON_ENTITY_SPAWN.subscribe(Priority.LOWEST, e -> {
            int max = Serie.maximoSalvaje();
            if (max > 0 && !ajustar(e.getEntity(), max)) {
                e.cancel();
            }
        });
        CobblemonEvents.STARTER_CHOSEN.subscribe(Priority.LOWEST, e -> {
            inicial(e.getPokemon());
            com.axelismon.serie.Lideres.primerasPokeBalls(e.getPlayer());
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            if (Config.actual.curarSoloEnMaquinas) {
                // Cobblemon los cura poco a poco y revive a los debilitados a los 5 minutos: aquí hay que ir a una máquina (no se guarda en su archivo)
                var c = com.cobblemon.mod.common.Cobblemon.INSTANCE.getConfig();
                c.setHealPercent(0);
                c.setFaintAwakenHealthPercent(0);
            }
        });
        Axelismon.LOG.info("[Axelismon] Conectado con Cobblemon: los niveles salvajes siguen el día de la serie");
    }

    /** El inicial empieza en el nivel de la config. */
    public static void inicial(Pokemon p) {
        int n = Config.actual.nivelInicial;
        if (n > 0 && n <= 100 && p.getLevel() != n) {
            p.setLevel(n);
            p.initializeMoveset(true);
            p.heal();
        }
    }

    /** Cura al equipo; false si está en batalla. */
    public static boolean curar(net.minecraft.server.level.ServerPlayer p) {
        if (com.cobblemon.mod.common.battles.BattleRegistry.getBattleByParticipatingPlayer(p) != null) {
            return false;
        }
        com.cobblemon.mod.common.Cobblemon.INSTANCE.getStorage().getParty(p).heal();
        return true;
    }

    /** Devuelve false si ese Pokémon no debe salir hoy (un evolucionado o legendario que no cabe en el nivel del día). */
    public static boolean ajustar(PokemonEntity entidad, int max) {
        Pokemon p = entidad.getPokemon();
        if (CobblemonNuevos.SIN_DIBUJO.contains(p.getSpecies().getResourceIdentifier().getPath())
                || (p.isLegendary() || CobblemonNuevos.especial(p.getSpecies())) && max < Config.actual.legendariosDesde) {
            return false;
        }
        int min = nivelDeEvolucion(p.getSpecies(), 0);
        if (min > max) {
            return false;
        }
        int nivel = sortear(min, max, ThreadLocalRandom.current());
        if (nivel != p.getLevel()) {
            p.setLevel(nivel);
            p.initializeMoveset(true);
        }
        p.heal();
        entidad.setHealth(entidad.getMaxHealth());
        return true;
    }

    /**
     * Lo normal es que salgan de nivel bajo: cada nivel es menos probable que el anterior, y el máximo del día es raro. Con máximo 5: 40 %, 28 %, 18 %,
     * 10 % y 4 %.
     */
    public static int sortear(int min, int max, java.util.Random azar) {
        if (min >= max) {
            return max;
        }
        double fuerza = Config.actual.nivelesBajosMasComunes;
        double total = 0;
        for (int n = min; n <= max; n++) {
            total += Math.pow(max - n + 1, fuerza);
        }
        double q = azar.nextDouble() * total;
        for (int n = min; n < max; n++) {
            q -= Math.pow(max - n + 1, fuerza);
            if (q < 0) {
                return n;
            }
        }
        return max;
    }

    /** El nivel más bajo en que puede existir una especie: 1 si es la primera de su familia; si no, el nivel al que evoluciona. */
    public static int nivelDeEvolucion(Species s, int vuelta) {
        PreEvolution pre = s.getPreEvolution();
        if (pre == null || vuelta > 3) {
            return 1;
        }
        int antes = nivelDeEvolucion(pre.getSpecies(), vuelta + 1);
        String nombre = s.getName().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        for (Evolution ev : pre.getSpecies().getEvolutions()) {
            String r = ev.getResult().getSpecies();
            if (r == null || !r.toLowerCase(Locale.ROOT).replaceAll("^.*:", "").replaceAll("[^a-z0-9]", "").equals(nombre)) {
                continue;
            }
            for (Requirement q : ev.getRequirements()) {
                if (q instanceof LevelRequirement l && l.getMinLevel() > 1) {
                    return Math.max(antes, l.getMinLevel());
                }
            }
        }
        // evoluciona con piedra, amistad o intercambio: un nivel razonable
        return Math.max(20, antes + 10);
    }
}
