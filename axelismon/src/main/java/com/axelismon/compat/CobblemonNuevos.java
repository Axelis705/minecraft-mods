package com.axelismon.compat;

import com.axelismon.Axelismon;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.pokemon.Species;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Los Pokémon que agregan otros mods entran solos a las cajas: todo el que no venía en Cobblemon (especies_base.txt) se acomoda según qué tan fuerte y
 * qué tan especial es. Así no hay que tocar las listas cada vez que se ponga un mod de Pokémon.
 */
public final class CobblemonNuevos {
    private CobblemonNuevos() {
    }

    private static final Set<String> ESPECIALES = Set.of("legendary", "mythical", "ultra_beast", "paradox", "restricted");
    /** Los que sus mods agregan sin modelo o sin textura: ni en las cajas ni salvajes. */
    static final Set<String> SIN_DIBUJO = Set.of("fungalith", "coppler", "venobrine", "kotora");
    private static Map<String, List<String>> grupos;

    /** Legendarios, míticos, ultraentes y paradojas, también los de otros mods. */
    static boolean especial(Species s) {
        return s.getLabels().stream().anyMatch(ESPECIALES::contains);
    }

    public static void olvidar() {
        grupos = null;
    }

    /** Los nuevos de ese grupo ("pokemon_comun"...), escritos como en cajas.json. */
    public static List<String> de(String grupo) {
        if (grupos == null) {
            Set<String> base = new HashSet<>();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(CobblemonNuevos.class.getResourceAsStream("/data/axelismon/especies_base.txt"), StandardCharsets.UTF_8))) {
                r.lines().forEach(base::add);
                grupos = acomodar(base);
            } catch (Exception e) {
                Axelismon.LOG.error("[Axelismon] No se pudieron acomodar los Pokémon nuevos", e);
                grupos = Map.of();
            }
            int n = grupos.values().stream().mapToInt(List::size).sum();
            if (n > 0) {
                Axelismon.LOG.info("[Axelismon] Pokémon de otros mods en las cajas: {}", grupos);
            }
        }
        return grupos.getOrDefault(grupo, List.of());
    }

    /** Qué tan seguido sale un legendario: los más fuertes, menos (80 puntos más de estadísticas = 4 veces más difícil). */
    public static double suerte(String especie) {
        Species s = PokemonSpecies.INSTANCE.getByIdentifier(especie.contains(":") ? net.minecraft.resources.ResourceLocation.parse(especie)
                : net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("cobblemon", especie));
        return s == null ? 1 : Math.clamp(Math.pow(2, (580 - fuerza(s)) / 40.0), 0.08, 1.4);
    }

    private static int fuerza(Species s) {
        return s.getBaseStats().values().stream().mapToInt(Integer::intValue).sum();
    }

    public static Map<String, List<String>> acomodar(Set<String> base) {
        Map<String, List<String>> m = new HashMap<>();
        for (Species s : PokemonSpecies.INSTANCE.getImplemented()) {
            var id = s.getResourceIdentifier();
            if (id.getNamespace().equals("cobblemon") && base.contains(id.getPath())) {
                continue;
            }
            if (SIN_DIBUJO.contains(id.getPath())) {
                continue;
            }
            int fuerza = fuerza(s);
            List<String> van = new ArrayList<>();
            if (especial(s)) {
                van.add("pokemon_legendaria");
            } else if (s.getPreEvolution() == null && fuerza < 350) {
                van.add("pokemon_comun");
            } else if (s.getPreEvolution() == null) {
                van.add("pokemon_rara");
            } else if (fuerza >= 480) {
                van.add("pokemon_epica");
                van.add("pokemon_evento");
            } else {
                van.add("pokemon_epica");
            }
            String n = "pokemon:" + (id.getNamespace().equals("cobblemon") ? id.getPath() : id.toString());
            van.forEach(g -> m.computeIfAbsent(g, k -> new ArrayList<>()).add(n));
        }
        m.values().forEach(java.util.Collections::sort);
        return m;
    }
}
