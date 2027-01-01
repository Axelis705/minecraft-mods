package com.axelismon.client;

import com.axelismon.Axelismon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.item.PokemonItem;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;

/** Un premio como lo manda el servidor ("objeto|cantidad|nombre|rareza|porcentaje|grupo"), listo para dibujarse. */
record IconoPremio(ItemStack cosa, boolean moneda, int cantidad, String nombre, String rareza, String porcentaje,
                   java.util.List<IconoPremio> grupo) {
    private static final Map<String, Integer> COLORES = Map.of("comun", 0xFFD5DAE3, "raro", 0xFF4FA3FF, "epico", 0xFFB05CFF, "legendario", 0xFFFFC02E);
    private static final Map<String, String> NOMBRES = Map.of("comun", "Común", "raro", "Raro", "epico", "Épico", "legendario", "Legendario");
    private static final Map<String, ItemStack> POKEMON = new HashMap<>();

    static IconoPremio leer(String s) {
        String[] q = s.split("\\|", 6);
        java.util.List<IconoPremio> l = new java.util.ArrayList<>();
        if (q.length > 5 && !q[5].isEmpty()) {
            for (String k : q[5].split(",")) {
                int c = k.lastIndexOf('~');
                l.add(leer((c < 0 ? k : k.substring(0, c)) + "|" + q[1] + "||" + q[3] + "|" + (c < 0 ? "" : k.substring(c + 1))));
            }
        }
        ItemStack c;
        if (q[0].equals("moneda") || q[0].equals("grupo")) {
            c = ItemStack.EMPTY;
        } else if (q[0].startsWith("pokemon:")) {
            c = POKEMON.computeIfAbsent(q[0].substring(8), IconoPremio::pokemon);
        } else {
            c = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(q[0])));
        }
        String n = q[2].isEmpty() ? c.getHoverName().getString() + (q[0].contains("shiny=yes") ? " brillante" : "") : q[2];
        return new IconoPremio(c, q[0].equals("moneda"), Integer.parseInt(q[1]), n, q[3], q[4], l);
    }

    private static ItemStack pokemon(String que) {
        if (FabricLoader.getInstance().isModLoaded("cobblemon")) {
            try {
                return Cobble.modelo(que);
            } catch (Throwable t) {
                Axelismon.LOG.warn("[Axelismon] Sin dibujo para {}: {}", que, t.toString());
            }
        }
        return new ItemStack(Items.EGG);
    }

    private static final class Cobble {
        static ItemStack modelo(String que) {
            return PokemonItem.Companion.from(PokemonProperties.Companion.parse(que).create());
        }
    }

    /** De un grupo, el que toca enseñar en este momento (van pasando); si no, él mismo. */
    IconoPremio ahora() {
        return grupo.isEmpty() ? this : grupo.get((int) (net.minecraft.Util.getMillis() / 650 % grupo.size()));
    }

    int color() {
        return COLORES.getOrDefault(rareza, 0xFFFFFFFF);
    }

    String comoRareza() {
        return NOMBRES.getOrDefault(rareza, rareza);
    }

    String completo() {
        return nombre + (cantidad > 1 && !moneda ? " ×" + cantidad : "");
    }
}
