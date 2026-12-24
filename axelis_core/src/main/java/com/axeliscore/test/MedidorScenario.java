package com.axeliscore.test;

import com.axeliscore.client.ModoPantalla;
import com.axeliscore.rendimiento.Rendimiento;
import com.axeliscore.rendimiento.client.Medidor;
import com.axeliscore.rendimiento.client.MostrarFps;
import com.axeliscore.rendimiento.client.RendimientoCliente;
import com.axeliscore.shaders.client.ShadersCore;
import net.minecraft.client.Minecraft;

/**
 * ¿Qué mod gasta más? Con todos los mods de un jugador en un mundo normal (con aldea y animales), mide con {@link Medidor} cuánto de cada
 * cuadro se lleva cada uno: quieto, caminando de noche con una antorcha y con cada calidad de shaders. La ventana va chiquita para que en la
 * máquina de pruebas (sin tarjeta de video) mande el procesador.
 */
final class MedidorScenario {
    private static boolean listo;

    private MedidorScenario() {
    }

    private static void medir(ClientTest.Script t, String que) {
        t.add("medir " + que, 300, () -> {
            t.log("MEDIR " + que);
            listo = false;
            Medidor.medir(12, () -> listo = true);
        });
        t.waitFor("medido " + que, 60000, () -> listo);
    }

    static void mods(ClientTest.Script t) {
        Minecraft mc = Minecraft.getInstance();
        t.add("recargar", 6000, () -> t.cmd("reload"));
        t.add("preparar", 45000, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("time set 6000");
            t.cmd("weather clear");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doWeatherCycle false");
            t.cmd("execute as @p at @s run place structure minecraft:village_plains ~ ~ ~");
            for (String q : new String[]{"cow", "sheep", "chicken", "pig", "wolf", "cat"}) {
                for (int i = 0; i < 5; i++) {
                    t.cmd("execute as @p at @s run summon minecraft:" + q + " ~" + (i * 3 - 6) + " ~4 ~" + (6 + i));
                }
            }
            t.cmd("execute as @p at @s run tp @s ~ ~9 ~ 0 18");
            mc.player.getAbilities().flying = true;
            mc.options.framerateLimit().set(260);
            mc.options.renderDistance().set(12);
            //#if MC < 26.1
            mc.options.enableVsync().set(false);
            //#endif
            ShadersCore.prender(false);
            MostrarFps.prender(true);
            t.hud(true);
        });
        t.photo("0_pantalla", 1000, () -> {
        });
        t.add("chiquita", 2500, () -> {
            com.axeliscore.plat.client.Screens.close();         // (el Calendario pregunta el cumpleaños al entrar)
            ModoPantalla.tamano(480, 270);
        });
        medir(t, "quieto en la aldea");
        t.add("sin tapadas", 1500, () -> RendimientoCliente.cambio(Rendimiento.TAPADAS, false));
        medir(t, "quieto, sin quitar lo tapado");
        t.add("con tapadas", 1500, () -> RendimientoCliente.cambio(Rendimiento.TAPADAS, true));
        t.add("noche", 4000, () -> {
            t.cmd("time set 18000");
            t.cmd("item replace entity @a weapon.mainhand with minecraft:torch");
        });
        medir(t, "noche con antorcha, quieto");
        t.add("caminar", 1000, () -> mc.options.keyUp.setDown(true));
        medir(t, "noche con antorcha, caminando");
        t.add("parar", 8000, () -> {
            mc.options.keyUp.setDown(false);
            t.cmd("time set 6000");
        });
        for (int q = 0; q < ShadersCore.CALIDADES.length; q++) {
            int c = q;
            t.add("shaders " + q, 3000, () -> {
                ShadersCore.calidad(c);
                ShadersCore.prender(true);
            });
            medir(t, "shaders " + ShadersCore.CALIDADES[q]);
        }
        t.add("grande", 2500, () -> {
            ShadersCore.prender(false);
            ModoPantalla.tamano(1280, 720);
        });
        t.photo("1_general", 1500, () -> {
            com.axeliscore.ui.AjustesScreen.pestana = 0;
            com.axeliscore.ui.ScreenRegistry.open(com.axeliscore.ui.AjustesScreen.ID);
        });
        t.photo("2_rendimiento", 1500, () -> {
            com.axeliscore.ui.AjustesScreen.pestana = 2;
            com.axeliscore.ui.ScreenRegistry.open(com.axeliscore.ui.AjustesScreen.ID);
        });
        t.photo("3_medidor", 1500, () -> com.axeliscore.ui.ScreenRegistry.open(com.axeliscore.ui.MedidorScreen.ID));
        t.add("cerrar", 500, () -> {
            com.axeliscore.ui.AjustesScreen.pestana = 0;
            com.axeliscore.plat.client.Screens.close();
            t.check(Medidor.resultado != null && !Medidor.resultado.isEmpty(), "el medidor dio un resultado");
            t.check(MostrarFps.prendido(), "los FPS quedan a la vista");
        });
    }
}
