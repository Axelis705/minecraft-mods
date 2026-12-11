package com.navidad.client;

import com.axeliscore.test.ClientTest;
import com.navidad.Navidad;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.common.crafting.IShapedRecipe;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.function.Consumer;

/**
 * Fotos de las recetas para la página del mod (escenario {@code navidad_recetas}): abre una mesa de trabajo de verdad, acomoda cada
 * receta en la rejilla (el resultado lo calcula el juego) y le toma una foto; al final, el cortapiedras con la caja de adornos.
 */
final class PruebaRecetas {
    /** Las recetas de mesa de trabajo (su archivo, sin .json). */
    private static final String[] RECETAS = {
            "arbol_baston", "arbol_campanita", "arbol_cascanueces", "arbol_copo", "arbol_esfera_azul", "arbol_esfera_dorada", "arbol_esfera_roja", 
            "arbol_estrella", "arbol_galleta", "arbol_guirnalda", "arbol_lanzanieves", "arbol_libro_navidad", "arbol_luces", "arbol_mono", "arbol_pina", 
            "arbol_pino_navidad", "arbol_tanque_nieve", "baston_caramelo", "bengala", "bufanda", "bunuelo", "buzon_santa", "caja_adornos", "caja_musica", 
            "caja_regalo", "calendario_adviento", "campanita_santa", "champurrado", "chocolate_caliente", "cuernos_reno", "dulce", "farol_nochebuena", 
            "galleta_jengibre", "gorro_duende", "gorro_santa", "orejeras", "palo_pinata", "patines", "pavo_navideno", "pinata", "ponche", "ponche_manzana", 
            "rosca_reyes", "sueter_copos", "sueter_pinos", "sueter_reno", "tamal", "traje_santa", "trineo_madera", "uvas", "venda", 
    };
    private static final BlockPos MESA = new BlockPos(0, -60, 3), CORTA = new BlockPos(2, -60, 3);

    private PruebaRecetas() {
    }

    /** Hace algo en el servidor con el jugador (las ventanas viven ahí). */
    private static void servidor(Consumer<ServerPlayer> que) {
        var sv = Minecraft.getInstance().getSingleplayerServer();
        sv.execute(() -> {
            if (!sv.getPlayerList().getPlayers().isEmpty()) {
                que.accept(sv.getPlayerList().getPlayers().get(0));
            }
        });
    }

    private static void abrir(BlockPos pos) {
        servidor(p -> p.openMenu(p.level().getBlockState(pos).getMenuProvider(p.level(), pos)));
    }

    /** Vacía la rejilla y acomoda la receta (con forma: en su sitio; sin forma: una tras otra). */
    private static void poner(String nombre) {
        servidor(p -> {
            AbstractContainerMenu m = p.containerMenu;
            if (!(m instanceof CraftingMenu)) {
                return;
            }
            for (int i = 1; i <= 9; i++) {
                m.getSlot(i).set(ItemStack.EMPTY);
            }
            Recipe<?> r = p.server.getRecipeManager().byKey(new ResourceLocation(Navidad.MODID, nombre)).orElse(null);
            if (r == null) {
                return;
            }
            var cosas = r.getIngredients();
            int ancho = r instanceof IShapedRecipe<?> f ? f.getRecipeWidth() : 3;
            for (int i = 0; i < cosas.size(); i++) {
                Ingredient ing = cosas.get(i);
                ItemStack[] vale = ing.getItems();
                if (vale.length > 0) {
                    m.getSlot(1 + i % ancho + (i / ancho) * 3).set(vale[0].copyWithCount(1));
                }
            }
            m.broadcastChanges();
        });
    }

    static void registrar() {
        ClientTest.scenario(Navidad.MODID + "_recetas", t -> {
            t.add("preparar", 2500, () -> {
                com.navidad.Fiestas.automatico = false;
                t.cmd("gamemode creative @a");
                t.cmd("clear @a");
                t.cmd("time set 6000");
                t.cmd("weather clear");
                t.cmd("gamerule doDaylightCycle false");
                t.cmd("gamerule doMobSpawning false");
                t.cmd("gamerule doWeatherCycle false");
                t.cmd("kill @e[type=!player]");
                t.cmd("setblock 0 -60 3 minecraft:crafting_table");
                t.cmd("setblock 2 -60 3 minecraft:stonecutter");
                t.lookFrom(0.5, -60, 0.5, 0.5, -59, 3.5);
            });
            t.add("abrir mesa", 1200, () -> abrir(MESA));
            t.add("mesa abierta?", 200, () -> t.check(Minecraft.getInstance().player.containerMenu instanceof CraftingMenu, "se abrió la mesa de trabajo"));
            for (String nombre : RECETAS) {
                t.photo("receta_" + nombre, 500, () -> poner(nombre));
                t.add("sale " + nombre, 50, () -> t.check(Minecraft.getInstance().player.containerMenu instanceof CraftingMenu m && !m.getSlot(0).getItem().isEmpty(),
                        "la receta " + nombre + " da su resultado"));
            }
            t.add("vaciar", 400, () -> servidor(p -> {
                if (p.containerMenu instanceof CraftingMenu m) {
                    for (int i = 1; i <= 9; i++) {
                        m.getSlot(i).set(ItemStack.EMPTY);
                    }
                }
                p.closeContainer();
            }));
            // el cortapiedras con la caja de adornos: de ahí salen los bloques de decoración
            t.add("abrir cortapiedras", 1000, () -> abrir(CORTA));
            t.photo("receta_cortapiedras", 800, () -> servidor(p -> {
                if (p.containerMenu instanceof StonecutterMenu m) {
                    m.getSlot(0).set(new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(Navidad.MODID, "caja_adornos")), 16));
                    m.broadcastChanges();
                }
            }));
            t.add("cerrar", 400, () -> servidor(p -> {
                if (p.containerMenu instanceof StonecutterMenu m) {
                    m.getSlot(0).set(ItemStack.EMPTY);
                }
                p.closeContainer();
                p.getInventory().clearContent();
            }));
        });
    }
}
