//#if MC < 1.20.5
package com.spiritlings.client;

import com.axeliscore.plat.Plat;
import com.axeliscore.plat.client.Screens;
import com.axeliscore.test.ClientTest;
import com.spiritlings.Spiritlings;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * (Solo para fotos, 1.20.1) Escenario {@code spiritlings_recetas}: abre una mesa de trabajo de verdad y pone cada receta en la
 * cuadrícula (las de Spiritlings y las del Core), con una foto de cada una. Sirve para tener las recetas en imágenes sacadas del juego.
 */
final class Recetas {
    private Recetas() {
    }

    /** nombre de la foto, y las 9 casillas de la cuadrícula (de izquierda a derecha y de arriba abajo; "" = vacía). */
    private static final String[][] TODAS = {
            {"0_maceta_de_espiritu", "minecraft:amethyst_shard", "", "minecraft:amethyst_shard", "", "minecraft:flower_pot", "", "", "minecraft:brick", ""},
            {"1_semilla_de_espiritu", "", "minecraft:amethyst_shard", "", "minecraft:glowstone_dust", "minecraft:wheat_seeds", "minecraft:glowstone_dust",
                    "", "minecraft:amethyst_shard", ""},
            {"2_golosina", "minecraft:sugar", "minecraft:sweet_berries", "minecraft:wheat", "", "", "", "", "", ""},
            {"3_farol_de_espiritus", "", "minecraft:amethyst_shard", "", "minecraft:amethyst_shard", "minecraft:lantern", "minecraft:amethyst_shard",
                    "", "minecraft:smooth_stone_slab", ""},
            {"4_placa_de_hierro", "minecraft:iron_ingot", "", "minecraft:iron_ingot", "", "minecraft:oak_planks", "", "minecraft:iron_ingot", "",
                    "minecraft:iron_ingot"},
            {"5_placa_de_oro", "minecraft:gold_ingot", "", "minecraft:gold_ingot", "", "minecraft:oak_planks", "", "minecraft:gold_ingot", "",
                    "minecraft:gold_ingot"},
            {"6_placa_de_diamante", "minecraft:diamond", "", "minecraft:diamond", "", "minecraft:oak_planks", "", "minecraft:diamond", "",
                    "minecraft:diamond"},
            {"7_placa_de_netherita", "axelis_core:placa_diamante", "minecraft:netherite_ingot", "", "", "", "", "", "", ""},
            {"8_cofres_de_troncos", "minecraft:oak_log", "minecraft:oak_log", "minecraft:oak_log", "minecraft:oak_log", "", "minecraft:oak_log",
                    "minecraft:oak_log", "minecraft:oak_log", "minecraft:oak_log"},
    };

    static void registrar() {
        ClientTest.scenario(Spiritlings.MODID + "_recetas", t -> {
            t.add("preparar", 2000, () -> {
                t.cmd("time set 6000");
                t.cmd("gamemode creative @a");
                t.cmd("clear @a");
                t.cmd("setblock 0 -60 2 minecraft:crafting_table");
                t.cmd("tp @a 0.5 -60 0.5 0 30");
                t.hud(true);
            });
            t.add("abrir la mesa", 1200, () -> {
                Minecraft mc = Minecraft.getInstance();
                BlockPos mesa = new BlockPos(0, -60, 2);
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(mesa), Direction.UP, mesa, false));
            });
            for (String[] r : TODAS) {
                t.add("poner " + r[0], 900, () -> poner(r));
                t.photo("receta_" + r[0], 300, () -> t.check(lista(), "la receta de " + r[0] + " da su resultado"));
            }
            t.add("fin", 500, () -> {
                poner(new String[] {"", "", "", "", "", "", "", "", "", ""});
                Screens.close();
                t.cmd("clear @a");
                t.cmd("setblock 0 -60 2 minecraft:air");
            });
        });
    }

    /** (En el servidor) Pone esas nueve cosas en la cuadrícula de la mesa que el jugador tiene abierta. */
    private static void poner(String[] r) {
        var servidor = Minecraft.getInstance().getSingleplayerServer();
        if (servidor == null) {
            return;
        }
        servidor.execute(() -> {
            if (servidor.getPlayerList().getPlayers().isEmpty()) {
                return;
            }
            var p = servidor.getPlayerList().getPlayers().get(0);
            if (p.containerMenu instanceof CraftingMenu mesa) {
                for (int i = 0; i < 9; i++) {
                    String id = r[i + 1];
                    mesa.getSlot(1 + i).set(id.isEmpty() ? ItemStack.EMPTY : new ItemStack(Plat.item(id)));
                }
                mesa.broadcastChanges();
            }
        });
    }

    /** ¿La mesa abierta ya enseña un resultado? */
    private static boolean lista() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.containerMenu instanceof CraftingMenu mesa && !mesa.getSlot(0).getItem().isEmpty();
    }
}
//#endif
