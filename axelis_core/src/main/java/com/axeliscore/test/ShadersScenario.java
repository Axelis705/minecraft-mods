package com.axeliscore.test;

import com.axeliscore.rendimiento.client.RendimientoCliente;
import com.axeliscore.shaders.client.ShadersCore;
//#if MC < 1.21.2
import com.axeliscore.shaders.client.Sombreado;
//#endif
import net.minecraft.client.Minecraft;

/** Prueba con cliente de los shaders propios (API 26): un pueblito con lago, árboles, una casa y una cueva, a varias horas y con cada estilo. */
final class ShadersScenario {
    private static long cuadros0, t0;

    private ShadersScenario() {
    }

    private static void medir(ClientTest.Script t, String que) {
        t.add("medir " + que, 5000, () -> {
            cuadros0 = RendimientoCliente.cuadros;
            t0 = System.nanoTime();
        });
        t.add("medido " + que, 50, () -> t.log(String.format(java.util.Locale.ROOT, "FPS %s = %.1f", que,
                (RendimientoCliente.cuadros - cuadros0) * 1e9 / (System.nanoTime() - t0))));
    }

    /** La misma foto en cada calidad: cada una se tiene que ver mejor que la anterior. */
    private static void porCalidad(ClientTest.Script t, String foto, int ms, Runnable antes) {
        for (int c = 0; c < ShadersCore.CALIDADES.length; c++) {
            int q = c;
            t.photo(foto + "_" + ShadersCore.CALIDADES[c], q == 0 ? ms + 700 : 900, () -> {
                if (q == 0) {
                    antes.run();
                }
                ShadersCore.calidad(q);
            });
        }
    }

    static void shaders(ClientTest.Script t) {
        if (!ShadersCore.hay()) {
            t.add("sin shaders", 100, () -> t.log("ok: en esta versión del juego no hay shaders propios"));
            return;
        }
        t.add("recargar", 6000, () -> t.cmd("reload"));
        t.add("preparar", 3000, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doWeatherCycle false");
            t.cmd("gamerule randomTickSpeed 0");
            t.cmd("time set 3000");
            t.cmd("weather clear");
            t.cmd("kill @e[type=!player]");
            t.hud(false);
            // un lago con orilla de arena
            t.cmd("fill -14 -64 14 4 -61 30 minecraft:sandstone");
            t.cmd("fill -14 -61 14 4 -61 30 minecraft:sand");
            t.cmd("fill -12 -63 16 2 -61 28 minecraft:water");
            t.cmd("fill -9 -63 19 -5 -63 25 minecraft:gravel");
            t.cmd("setblock -2 -63 21 minecraft:seagrass");
            t.cmd("setblock -3 -63 23 minecraft:brain_coral_block");
            t.cmd("setblock -6 -62 22 minecraft:sea_lantern");
            // una casa con antorchas y ventanas
            t.cmd("fill 9 -60 14 17 -55 22 minecraft:oak_planks hollow");
            t.cmd("fill 9 -60 14 9 -56 14 minecraft:oak_log");
            t.cmd("fill 17 -60 14 17 -56 14 minecraft:oak_log");
            t.cmd("fill 8 -54 13 18 -54 23 minecraft:dark_oak_slab[type=bottom]");
            t.cmd("fill 11 -58 14 12 -57 14 minecraft:glass_pane[east=true,west=true]");
            t.cmd("fill 9 -58 17 9 -57 19 minecraft:glass_pane[north=true,south=true]");
            t.cmd("setblock 15 -60 14 minecraft:oak_door[half=lower,facing=south]");
            t.cmd("setblock 15 -59 14 minecraft:oak_door[half=upper,facing=south]");
            t.cmd("setblock 14 -57 13 minecraft:wall_torch[facing=north]");
            t.cmd("setblock 16 -57 13 minecraft:wall_torch[facing=north]");
            t.cmd("setblock 13 -56 18 minecraft:lantern[hanging=true]");
            t.cmd("setblock 7 -60 12 minecraft:campfire");
            t.cmd("setblock 20 -60 12 minecraft:glowstone");
            t.cmd("fill 20 -61 15 22 -61 18 minecraft:lava");
            t.cmd("setblock 5 -60 13 minecraft:red_stained_glass");
            t.cmd("setblock 5 -59 13 minecraft:blue_stained_glass");
            for (int i = 0; i < 40; i++) {
                int x = -16 + i * 7 % 40, z = 4 + i * 11 % 9;
                t.cmd("setblock " + x + " -60 " + z + " minecraft:" + new String[]{"grass", "short_grass", "poppy", "dandelion", "cornflower", "oxeye_daisy"}[i % 6]);
            }
            for (int i = 0; i < 6; i++) {
                t.cmd("setblock " + (-3 + i * 2) + " -60 12 minecraft:tall_grass[half=lower]");
                t.cmd("setblock " + (-3 + i * 2) + " -59 12 minecraft:tall_grass[half=upper]");
            }
            t.cmd("place feature minecraft:oak -14 -60 11");
            t.cmd("place feature minecraft:birch -17 -60 20");
            t.cmd("place feature minecraft:fancy_oak 5 -60 27");
            t.cmd("place feature minecraft:spruce 21 -60 27");
            t.cmd("place feature minecraft:oak 1 -60 33");
            t.cmd("place feature minecraft:birch -8 -60 33");
            t.cmd("summon minecraft:cow -2 -60 9 {NoAI:1b,Rotation:[150f,0f]}");
            t.cmd("summon minecraft:villager 11 -60 11 {NoAI:1b,Rotation:[190f,0f]}");
            // una cueva
            t.cmd("fill 26 -60 4 36 -54 14 minecraft:stone");
            t.cmd("fill 27 -60 4 35 -56 13 minecraft:air");
            t.cmd("setblock 30 -60 12 minecraft:torch");
            t.lookFrom(2.5, -58, -3.5, 1, -58.5, 20);
        });
        // con nubes, como las tiene cualquiera (la prueba las trae apagadas)
        t.add("nubes", 200, () -> net.minecraft.client.Minecraft.getInstance().options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY));
        t.photo("0_sin_shaders", 2500, () -> {
        });
        medir(t, "sin shaders");
        t.add("prender", 12000, () -> {
            ShadersCore.calidad(ShadersCore.MEDIA);
            ShadersCore.prender(true);
        });
        t.add("van", 100, () -> {
            t.check(ShadersCore.activos(), "los shaders están prendidos y sin fallos");
            //#if MC >= 26.3
            //$$ t.check(com.axeliscore.shaders.client.Mundo26.cuadros > 5, "salen cuadros completos (" + com.axeliscore.shaders.client.Mundo26.cuadros + ")");
            //$$ t.check(ShadersCore.aviso() == null, "sin avisos: " + ShadersCore.aviso());
            //$$ t.log("pedazos en el mapa de sombras: " + com.axeliscore.shaders.client.Mundo26.pedazos + ", programas cambiados: " + com.axeliscore.shaders.client.Mundo26.cambiados);
            //#elif MC >= 26.1
            //$$ t.check(com.axeliscore.shaders.client.Pantalla26.pedidos > 5, "se pide el efecto de pantalla");
            //#else
            t.check(Sombreado.cuadros > 5, "salen cuadros completos (" + Sombreado.cuadros + ")");
            t.log("pedazos en el mapa de sombras: " + Sombreado.pedazos);
            //#endif
        });
        for (int c = 0; c < ShadersCore.CALIDADES.length; c++) {
            int q = c;
            t.add("calidad " + q, 2500, () -> ShadersCore.calidad(q));
            medir(t, "con shaders (" + ShadersCore.CALIDADES[c] + ")");
        }
        porCalidad(t, "1_dia", 100, () -> {
        });
        porCalidad(t, "1_nubes", 1200, () -> t.lookFrom(2.5, -58, -3.5, 4, -48, 20));
        porCalidad(t, "2_casa", 1200, () -> t.lookFrom(13.5, -58.5, 5.5, 13.2, -57.5, 16));
        porCalidad(t, "2_criaturas", 1500, () -> {
            t.cmd("summon minecraft:horse 6 -60 8 {NoAI:1b,Tame:1b,Rotation:[120f,0f],ArmorItem:{id:\"minecraft:diamond_horse_armor\",Count:1b}}");
            t.cmd("summon minecraft:sheep 9 -60 9 {NoAI:1b,Color:14b,Rotation:[200f,0f]}");
            t.cmd("setblock 7 -60 11 minecraft:chest[facing=north]");
            t.lookFrom(7, -58.6, 3.5, 7.5, -59.4, 9);
        });
        porCalidad(t, "3_lago", 1200, () -> t.lookFrom(-5, -58.8, 12, -5, -61, 24));
        t.photo("3_bajo_el_agua", 1500, () -> t.lookFrom(-5, -63, 18, -5, -61.8, 25));
        t.photo("4_cueva", 1200, () -> t.lookFrom(31, -60, 5.5, 30, -59.2, 12));
        porCalidad(t, "4_dentro_casa", 1200, () -> t.lookFrom(15.5, -59, 20.5, 11, -58, 15));
        porCalidad(t, "5_atardecer", 1800, () -> {
            t.cmd("time set 12200");
            t.lookFrom(10, -58, 8.5, -8, -57, 14);
        });
        // mirando al sol entre los árboles
        porCalidad(t, "5_contraluz", 1800, () -> {
            t.cmd("time set 11000");
            t.lookFrom(-7, -59, 13.5, -18, -56.5, 14.5);
        });
        t.photo("5_atardecer_lago", 1200, () -> {
            t.cmd("time set 12200");
            t.lookFrom(6.5, -59.5, 22, -8, -60.5, 22);
        });
        porCalidad(t, "6_noche", 1800, () -> {
            t.cmd("time set 18000");
            t.lookFrom(10, -58, 2.5, 12, -58.5, 16);
        });
        porCalidad(t, "7_lluvia", 6000, () -> {
            t.cmd("time set 6000");
            t.cmd("weather rain");
            t.lookFrom(2.5, -58, -3.5, 1, -58.5, 20);
        });
        t.add("despejar", 5000, () -> t.cmd("weather clear"));
        t.add("ir al nether", 9000, () -> t.cmd("execute in minecraft:the_nether run tp @a 0 61 -4 0 15"));
        t.photo("9_nether", 3500, () -> {
            ShadersCore.calidad(ShadersCore.ULTRA);
            t.cmd("execute in minecraft:the_nether run fill -8 60 -8 12 72 20 minecraft:air");
            t.cmd("execute in minecraft:the_nether run fill -8 59 -8 12 59 20 minecraft:netherrack");
            t.cmd("execute in minecraft:the_nether run fill -6 59 2 6 59 16 minecraft:lava");
            t.cmd("execute in minecraft:the_nether run setblock 6 63 12 minecraft:glowstone");
            t.cmd("execute in minecraft:the_nether run tp @a 0 61 -4 0 15");
        });
        t.photo("9_mano", 5000, () -> {
            t.cmd("execute in minecraft:overworld run tp @a 10 -58 2.5 0 10");
            t.cmd("time set 18000");
            t.cmd("item replace entity @a weapon.mainhand with minecraft:torch");
            t.hud(true);
        });
        t.photo("9_ajustes", 1500, () -> {
            com.axeliscore.ui.AjustesScreen.pestana = 3;
            com.axeliscore.ui.ScreenRegistry.open(com.axeliscore.ui.AjustesScreen.ID);
        });
        t.add("cerrar ajustes", 300, () -> {
            com.axeliscore.ui.AjustesScreen.pestana = 0;
            com.axeliscore.plat.client.Screens.close();
        });
        // recargar los recursos (F3 + T) y los gráficos "fabulosos" no los rompen
        t.add("F3 T", 15000, () -> Minecraft.getInstance().reloadResourcePacks());
        t.photo("9_recargado", 2500, () -> {
            t.cmd("time set 6000");
            t.cmd("clear @a");
            t.hud(false);
            t.check(ShadersCore.activos(), "siguen activos después de recargar los recursos");
        });
        //#if MC < 1.21.2
        t.photo("9_fabulosos", 5000, () -> {
            Minecraft.getInstance().options.graphicsMode().set(net.minecraft.client.GraphicsStatus.FABULOUS);
            Minecraft.getInstance().levelRenderer.allChanged();
            t.lookFrom(-5, -58.8, 12, -5, -61, 24);
        });
        t.add("elegantes", 3000, () -> {
            Minecraft.getInstance().options.graphicsMode().set(net.minecraft.client.GraphicsStatus.FANCY);
            Minecraft.getInstance().levelRenderer.allChanged();
        });
        //#endif
        t.add("apagar", 1500, () -> {
            t.check(ShadersCore.activos(), "llegaron al final sin fallos");
            ShadersCore.prender(false);
            t.cmd("time set 3000");
            t.cmd("clear @a");
            t.hud(false);
            t.lookFrom(2.5, -58, -3.5, 1, -58.5, 20);
        });
        t.photo("9_apagados", 1500, () -> {
        });
    }
}
