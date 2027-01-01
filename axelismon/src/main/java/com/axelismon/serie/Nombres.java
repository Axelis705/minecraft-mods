package com.axelismon.serie;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Nombres en español desde el servidor (un servidor dedicado solo sabe inglés): se leen de los idiomas que trae cada mod. */
final class Nombres {
    private Nombres() {
    }

    private static final Map<String, Map<String, String>> LEIDOS = new HashMap<>();

    private static Map<String, String> de(String mod) {
        return LEIDOS.computeIfAbsent(mod, k -> {
            Map<String, String> m = new HashMap<>();
            for (String l : new String[]{"es_es", "es_mx"}) {
                Path p = FabricLoader.getInstance().getModContainer(mod).flatMap(c -> c.findPath("assets/" + mod + "/lang/" + l + ".json")).orElse(null);
                if (p == null) {
                    continue;
                }
                try (Reader r = Files.newBufferedReader(p)) {
                    new Gson().fromJson(r, JsonObject.class).entrySet().forEach(e -> m.put(e.getKey(), e.getValue().getAsString()));
                } catch (Exception e) {
                    com.axelismon.Axelismon.LOG.warn("[Axelismon] No se pudo leer el idioma {} de {}: {}", l, mod, e.toString());
                }
            }
            return m;
        });
    }

    static String objeto(String id) {
        ResourceLocation n = ResourceLocation.parse(id);
        Item i = BuiltInRegistries.ITEM.get(n);
        String s = de(n.getNamespace()).get(i.getDescriptionId());
        return s != null ? s : i.getDefaultInstance().getHoverName().getString();
    }

    /** "eevee level=5" → Eevee. */
    static String pokemon(String que) {
        String e = que.split(" ")[0];
        e = e.substring(e.indexOf(':') + 1);
        String s = de("cobblemon").getOrDefault("cobblemon.species." + e + ".name", Character.toUpperCase(e.charAt(0)) + e.substring(1));
        return que.contains("shiny=yes") ? s + " brillante" : s;
    }
}
