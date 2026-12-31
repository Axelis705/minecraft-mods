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

/** Un premio como lo manda el servidor ("objeto|cantidad|nombre|rareza|porcentaje"), listo para dibujarse. */
record IconoPremio(ItemStack cosa, boolean moneda, int cantidad, String nombre, String rareza, String porcentaje) {
    private static final Map<String, Integer> COLORES = Map.of("comun", 0xFFD5DAE3, "raro", 0xFF4FA3FF, "epico", 0xFFB05CFF, "legendario", 0xFFFFC02E);
    private static final Map<String, String> NOMBRES = Map.of("comun", "Común", "raro", "Raro", "epico", "Épico", "legendario", "Legendario");
    private static final Map<String, ItemStack> POKEMON = new HashMap<>();

    static IconoPremio leer(String s) {
        String[] q = s.split("\\|", 5);
        ItemStack c;
        if (q[0].equals("moneda")) {
            c = ItemStack.EMPTY;
        } else if (q[0].startsWith("pokemon:")) {
            c = POKEMON.computeIfAbsent(q[0].substring(8), IconoPremio::pokemon);
        } else {
            c = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(q[0])));
        }
        String n = q[2].isEmpty() ? c.getHoverName().getString() : q[2];
        return new IconoPremio(c, q[0].equals("moneda"), Integer.parseInt(q[1]), n, q[3], q[4]);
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
