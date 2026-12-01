package com.axeliscocktails.bebida;

import com.axeliscocktails.item.BebidaItem;
import com.axeliscocktails.item.IngredienteItem;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.plat.Plat;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Las claves de los ingredientes de las recetas y su objeto. Un licor en botella cuenta como una medida (no se gasta la botella entera);
 * los refrescos y mezcladores en botellita se gastan enteros (queda el frasco). Las cosas de Minecraft: azúcar, huevo, bayas dulces,
 * manzana y bayas luminosas.
 */
public final class Ingredientes {
    private Ingredientes() {
    }

    /** La clave de receta de lo que se tiene en la mano (o null si no sirve en la barra). */
    public static String clave(ItemStack st) {
        if (st.isEmpty()) {
            return null;
        }
        if (st.getItem() instanceof BebidaItem b) {
            return b.licor.tipo == Licor.Tipo.LICOR || b.licor.tipo == Licor.Tipo.MEZCLADOR ? b.licor.id : null;
        }
        if (st.getItem() instanceof IngredienteItem) {
            String id = Plat.itemId(st.getItem());
            String k = id.substring(id.indexOf(':') + 1);
            return switch (k) {
                case "limon", "naranja", "pina", "menta", "hielo", "sal", "chile", "granos_cafe" -> k;
                default -> null;
            };
        }
        if (st.is(Items.SUGAR)) {
            return "azucar";
        }
        if (st.is(Items.EGG)) {
            return "huevo";
        }
        if (st.is(Items.SWEET_BERRIES)) {
            return "bayas";
        }
        if (st.is(Items.APPLE)) {
            return "manzana";
        }
        if (st.is(Items.GLOW_BERRIES)) {
            return "bayas_luminosas";
        }
        return null;
    }

    /** Un objeto que representa la clave (para dibujarla). */
    public static ItemStack muestra(String clave) {
        return switch (clave) {
            case "azucar" -> new ItemStack(Items.SUGAR);
            case "huevo" -> new ItemStack(Items.EGG);
            case "bayas" -> new ItemStack(Items.SWEET_BERRIES);
            case "manzana" -> new ItemStack(Items.APPLE);
            case "bayas_luminosas" -> new ItemStack(Items.GLOW_BERRIES);
            default -> {
                Licor l = Licor.porId(clave);
                yield l != null ? ModRegistry.stack(l.itemId()) : ModRegistry.stack(clave);
            }
        };
    }

    public static Component nombre(String clave) {
        return muestra(clave).getHoverName();
    }

    /** ¿Es un licor (se sirve por medidas de la botella)? */
    public static boolean esLicor(String clave) {
        Licor l = Licor.porId(clave);
        return l != null && l.tipo == Licor.Tipo.LICOR;
    }
}
