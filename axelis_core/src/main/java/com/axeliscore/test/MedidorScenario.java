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

    private static boolean hayCelular() {
        try {
            Class.forName("com.celular.client.PcMusica", false, MedidorScenario.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /** Hace como que en la PC suena una canción con letra (el Celular la dibuja en el mundo). Por reflexión: aquí no se compila con él. */
    private static boolean letras() {
        try {
            Class<?> pc = Class.forName("com.celular.client.PcMusica"), ah = Class.forName("com.celular.client.PcMusica$Ahora"),
                    le = Class.forName("com.celular.music.Letras"), l = Class.forName("com.celular.music.Letra");
            var c = ah.getDeclaredConstructor();
            c.setAccessible(true);
            Object a = c.newInstance();
            for (Object[] x : new Object[][]{{"app", "Spotify"}, {"title", "Prueba"}, {"artist", "Axelis"}, {"status", 4}, {"dur", 240_000L}, {"has", true},
                    {"base", System.currentTimeMillis()}, {"recibido", System.currentTimeMillis()}}) {
                var f = ah.getDeclaredField((String) x[0]);
                f.setAccessible(true);
                f.set(a, x[1]);
            }
            var prueba = pc.getDeclaredField("prueba");
            prueba.setAccessible(true);
            prueba.set(null, true);
            pc.getField("ahora").set(null, a);
            Object pedido = pc.getMethod("pedido").invoke(null);
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 100; i++) {
                b.append(String.format(java.util.Locale.ROOT, "[%02d:%05.2f]%s%n", (int) (i * 2.4 / 60), i * 2.4 % 60, i % 2 == 0 ? "caminando despacio por el bosque de noche" : "y la luna alumbra todo el valle"));
            }
            var lrc = l.getDeclaredMethod("lrc", String.class);
            lrc.setAccessible(true);
            var res = le.getDeclaredField("RES");
            res.setAccessible(true);
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> m = (java.util.Map<String, Object>) res.get(null);
            synchronized (m) {
                m.put((String) pedido.getClass().getField("clave").get(pedido), lrc.invoke(null, b.toString()));
            }
            var sonando = pc.getMethod("sonando");
            return (Boolean) sonando.invoke(null);
        } catch (ReflectiveOperationException e) {
            com.axeliscore.AxelisCore.LOGGER.warn("MEDIR sin letras", e);
            return false;
        }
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
        // con música de la PC y sus letras saliendo del terreno (Celular)
        if (hayCelular()) {
            t.add("letras", 3000, () -> t.check(letras(), "las letras del Celular suenan"));
            medir(t, "shaders Ultra y letras del Celular");
            t.add("letras caminando", 1000, () -> mc.options.keyUp.setDown(true));
            medir(t, "shaders Ultra y letras, caminando");
            t.add("parar", 1000, () -> mc.options.keyUp.setDown(false));
        }
        t.add("vigía", 12000, () -> com.axeliscore.rendimiento.client.Vigia.medir("prueba"));
        t.add("terreno nuevo", 3000, () -> t.cmd("execute as @p at @s run tp @s ~6000 140 ~6000 0 25"));
        medir(t, "shaders Ultra, terreno nuevo cargando");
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
