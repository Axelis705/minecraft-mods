package prueba.axelismon;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ChunkPos;

/** Una torre en un mundo normal, su vigía, y el mapa que se abre al vencerlo (fotos). */
final class PruebaMapa {
    private PruebaMapa() {
    }

    private static int ticks;
    private static int abrio;

    private static void orden(Minecraft mc, String... c) {
        MinecraftServer s = mc.getSingleplayerServer();
        s.execute(() -> {
            for (String x : c) {
                s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), x);
            }
        });
    }

    private static void foto(Minecraft mc, String n) {
        Screenshot.grab(mc.gameDirectory, n + ".png", mc.getMainRenderTarget(), c -> System.out.println("[PRUEBA] foto " + n));
    }

    /** Lo que ve un jugador normal (en un mundo de uno, el dueño nunca tiene límite). */
    private static void jugador() {
        try {
            Class<?> c = Class.forName("com.axelismon.TiempoPayload");
            var f = Class.forName("com.axelismon.client.RelojCliente").getDeclaredField("dato");
            f.setAccessible(true);
            f.set(null, c.getConstructors()[0].newInstance(4260, 18000, false, "mañana a las 12:00 p. m."));
        } catch (ReflectiveOperationException e) {
            System.out.println("[PRUEBA] FALLA: " + e);
        }
    }

    static void registrar() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            mc.getToasts().clear();
            if (mc.level == null) {
                if (mc.getOverlay() == null && mc.screen != null && mc.screen.getClass().getSimpleName().equals("PantallaInicio") && ++ticks == 40) {
                    ticks = 0;
                    mc.createWorldOpenFlows().openWorld("prueba", () -> System.out.println("[PRUEBA] FALLA: no abrió el mundo"));
                }
                return;
            }
            if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) {
                return;
            }
            ticks++;
            if (ticks == 20) {
                orden(mc, "gamerule doDaylightCycle false", "gamerule doMobSpawning false", "time set 3000", "weather clear", "function axelismon:meridian", "serie iniciar", "gamemode spectator @a",
                        "forceload add 170 970 390 1190", "tp @a 317 150 1108 125 25");
            }
            if (ticks == 700) {
                MinecraftServer s = mc.getSingleplayerServer();
                s.execute(() -> {
                    try {
                        var f = Class.forName("com.axelismon.serie.Torres").getDeclaredField("DISENO");
                        f.setAccessible(true);
                        var m = f.get(null).getClass().getDeclaredMethod("poner", net.minecraft.server.level.ServerLevel.class, ChunkPos.class, boolean.class);
                        m.setAccessible(true);
                        int n = 0;
                        for (int x = 15; x <= 19; x++) {
                            for (int z = 65; z <= 69; z++) {
                                n += (int) m.invoke(f.get(null), s.overworld(), new ChunkPos(x, z), true);
                            }
                        }
                        System.out.println("[PRUEBA] torre " + n);
                    } catch (ReflectiveOperationException e) {
                        System.out.println("[PRUEBA] FALLA: " + e);
                    }
                });
                mc.options.hideGui = true;
                orden(mc, "tp @a 305 106 1106 133 18");
            }
            if (ticks == 780) {
                foto(mc, "torre_a");
                orden(mc, "gamemode creative @a", "tp @a 282.5 101 1080.5 110 4");
            }
            if (ticks == 830) {
                foto(mc, "torre_b_arriba");
                orden(mc, "save-all flush");
                for (var e : mc.level.entitiesForRendering()) {
                    if (e.getName().getString().equals("Nico")) {
                        mc.gameMode.interact(mc.player, e, InteractionHand.MAIN_HAND);
                    }
                }
            }
            if (ticks == 870) {
                foto(mc, "torre_c_platica");
                mc.setScreen(null);
                mc.options.hideGui = false;
            }
            if (ticks == 880) {
                orden(mc, "mapa dar @p 1");
            }
            if (abrio == 0 && ticks > 880 && mc.screen != null && mc.screen.getClass().getSimpleName().equals("PantallaMapa")) {
                abrio = ticks;
                System.out.println("[PRUEBA] el mapa se abrió solo a los " + (ticks - 880) + " ticks");
            }
            if (abrio > 0) {
                int t = ticks - abrio;
                for (int q : new int[]{8, 32, 50, 70, 110}) {
                    if (t == q) {
                        foto(mc, "mapa_" + (1000 + q));
                    }
                }
                if (t >= 115 && t < 122) {
                    mc.screen.mouseScrolled(mc.screen.width / 2.0, mc.screen.height / 2.0, 0, 1);
                }
                if (t == 145) {
                    foto(mc, "mapa_1145_cerca");
                }
                if (t >= 150 && t < 170) {
                    mc.screen.mouseScrolled(mc.screen.width / 2.0, mc.screen.height / 2.0, 0, -1);
                }
                if (t == 200) {
                    foto(mc, "mapa_1200_lejos");
                    mc.setScreen(null);
                    mc.options.hideGui = false;
                    orden(mc, "gamemode creative @a", "tp @a 1470 90 0 -90 5");
                }
                if (t == 205) {
                    mc.player.getAbilities().flying = true;
                }
                if (t == 420) {
                    foto(mc, "nubes_a");
                    orden(mc, "tp @a 1490 78 20 -70 3");
                }
                if (t > 440 && t < 500) {
                    mc.options.keyUp.setDown(true);
                }
                if (t == 500) {
                    mc.options.keyUp.setDown(false);
                    foto(mc, "nubes_b_pared");
                    System.out.println("[PRUEBA] " + (mc.player.getX() > 1513.5 ? "FALLA: cruzó " : "se detuvo en ") + mc.player.getX());
                    orden(mc, "tp @a 1300 120 200 -90 8");
                }
                if (t == 640) {
                    foto(mc, "nubes_c_lejos");
                    orden(mc, "time set 13000", "tp @a 1400 75 1300 -45 2");
                }
                if (t == 800) {
                    foto(mc, "nubes_d_esquina");
                    orden(mc, "time set 3000", "gamemode spectator @a", "tp @a 1650 130 0 -90 25");
                }
                if (t == 1000) {
                    foto(mc, "nubes_e_mar_de_afuera");
                    orden(mc, "gamemode creative @a");
                }
                if (t == 1010) {
                    mc.setScreen(new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(mc.player, mc.level.enabledFeatures(), false));
                }
                if (t == 1020) {
                    foto(mc, "reloj_creativo");
                    mc.setScreen(null);
                    orden(mc, "gamemode survival @a");
                }
                if (t == 1030) {
                    mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
                }
                if (t == 1050) {
                    foto(mc, "reloj_inventario");
                    jugador();
                }
                if (t == 1054) {
                    foto(mc, "reloj_jugador");
                    System.out.println("[PRUEBA] mapa terminado");
                    mc.stop();
                }
            }
            if (abrio == 0 && ticks == 1900) {
                System.out.println("[PRUEBA] FALLA: el mapa no se abrió");
                foto(mc, "mapa_falla");
                mc.stop();
            }
        });
    }
}
