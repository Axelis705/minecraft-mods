package prueba.axelismon;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** El viaje rápido entero, con fotos: reclamar, elegir en el mapa, despegar, las nubes y aterrizar en otra ciudad. */
final class PruebaViaje {
    private PruebaViaje() {
    }

    private static int ticks;
    private static int vuela;
    private static int[][] p = new int[19][];
    private static BlockPos[] poste = new BlockPos[19];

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

    private static void leer() {
        try {
            for (int i = 1; i <= 18; i++) {
                Object q = Class.forName("com.axelismon.Paradas").getMethod("de", int.class).invoke(null, i);
                int[] l = (int[]) q.getClass().getField("poste").get(q);
                poste[i] = new BlockPos(l[0], l[1], l[2]);
                p[i] = new int[]{q.getClass().getField("x").getInt(q), q.getClass().getField("y").getInt(q), q.getClass().getField("z").getInt(q)};
            }
        } catch (ReflectiveOperationException e) {
            System.out.println("[PRUEBA] FALLA: " + e);
        }
    }

    /** Un campamento o una ruina con su terreno, y los entrenadores que estén ahí. */
    private static int[] lugar(int cual) {
        try {
            Object l = ((java.util.List<?>) Class.forName("com.axelismon.serie.Lugares").getMethod("todos").invoke(null)).get(cual);
            return new int[]{l.getClass().getField("x").getInt(l), l.getClass().getField("y").getInt(l), l.getClass().getField("z").getInt(l)};
        } catch (ReflectiveOperationException e) {
            System.out.println("[PRUEBA] FALLA: " + e);
            return new int[3];
        }
    }

    private static net.minecraft.network.protocol.common.custom.CustomPacketPayload permisos() {
        try {
            return (net.minecraft.network.protocol.common.custom.CustomPacketPayload) Class.forName("com.axelismon.RespuestaPayload").getConstructor(String.class, String.class).newInstance("lupe", "permisos");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void poner(Minecraft mc, int zona) {
        poner(mc, "Vuelos", p[zona]);
    }

    private static void poner(Minecraft mc, String clase, int[] p) {
        MinecraftServer s = mc.getSingleplayerServer();
        s.execute(() -> {
            try {
                var f = Class.forName("com.axelismon.serie." + clase).getDeclaredField("DISENO");
                f.setAccessible(true);
                var m = f.get(null).getClass().getDeclaredMethod("poner", net.minecraft.server.level.ServerLevel.class, ChunkPos.class, boolean.class);
                m.setAccessible(true);
                // una plancha de pasto debajo, para que no quede flotando en este mundo de prueba
                for (BlockPos b : BlockPos.betweenClosed(p[0] - 20, p[1] - 2, p[2] - 20, p[0] + 20, p[1] + 14, p[2] + 20)) {
                    s.overworld().setBlock(b, (b.getY() < p[1] ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), 2);
                }
                int n = 0;
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        n += (int) m.invoke(f.get(null), s.overworld(), new ChunkPos((p[0] >> 4) + x, (p[2] >> 4) + z), true);
                    }
                }
                System.out.println("[PRUEBA] " + clase + ": " + n);
            } catch (ReflectiveOperationException e) {
                System.out.println("[PRUEBA] FALLA: " + e);
            }
        });
    }

    private static void clic(Minecraft mc, int zona) {
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(poste[zona]), Direction.SOUTH, poste[zona], false));
    }

    private static void abrirMapa(Minecraft mc) {
        try {
            var c = Class.forName("com.axelismon.client.PantallaMapa").getDeclaredConstructor();
            c.setAccessible(true);
            mc.setScreen((net.minecraft.client.gui.screens.Screen) c.newInstance());
        } catch (ReflectiveOperationException e) {
            System.out.println("[PRUEBA] FALLA: " + e);
        }
    }

    /** La canasta sola en la parada 2, con el Pokémon de cada ciudad, para ver que a todos les quede. */
    private static void canasta(Minecraft mc, int zona) {
        MinecraftServer s = mc.getSingleplayerServer();
        s.execute(() -> {
            try {
                Object q = Class.forName("com.axelismon.Paradas").getMethod("de", int.class).invoke(null, zona);
                Object v = Class.forName("com.axelismon.Vuelo").getMethod("crear", net.minecraft.world.level.Level.class, int.class, int.class, String.class)
                        .invoke(null, s.overworld(), 2, 2, (String) q.getClass().getField("pokemon").get(q));
                s.overworld().addFreshEntity((net.minecraft.world.entity.Entity) v);
            } catch (ReflectiveOperationException e) {
                System.out.println("[PRUEBA] FALLA: " + e);
            }
        });
    }

    static void registrar() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            mc.getToasts().clear();
            if (mc.level == null) {
                if (mc.getOverlay() == null && mc.screen != null && mc.screen.getClass().getSimpleName().equals("PantallaInicio") && ++ticks == 40) {
                    ticks = 0;
                    leer();
                    mc.createWorldOpenFlows().openWorld("prueba", () -> System.out.println("[PRUEBA] FALLA: no abrió el mundo"));
                }
                return;
            }
            if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) {
                return;
            }
            ticks++;
            if (ticks == 20) {
                orden(mc, "gamerule doDaylightCycle false", "gamerule doMobSpawning false", "time set 3000", "weather clear", "function axelismon:meridian", "serie iniciar", "gamemode creative @a",
                        "monedas fijar @p 25000", "forceload add " + (p[2][0] - 40) + " " + (p[2][2] - 40) + " " + (p[2][0] + 40) + " " + (p[2][2] + 40), "tp @a " + p[1][0] + " " + (p[1][1] + 1) + " " + (p[1][2] + 8));
            }
            if (ticks == 260) {
                poner(mc, 1);
                poner(mc, 2);
                // se ve el poste, el arco y la plataforma
                orden(mc, "tp @a " + (p[1][0] - 7) + " " + (p[1][1] + 3) + " " + (p[1][2] + 7) + " -135 15");
            }
            if (ticks == 330) {
                mc.options.hideGui = true;
                foto(mc, "viaje_a_parada");
            }
            if (ticks == 334) {
                mc.options.hideGui = false;
                orden(mc, "gamemode survival @a", "tp @a " + (p[1][0] + 0.5) + " " + p[1][1] + " " + (p[1][2] + 0.5) + " 90 0", "effect give @a minecraft:resistance infinite 4 true");
            }
            if (ticks == 350) {
                clic(mc, 1);
            }
            if (ticks == 362) {
                foto(mc, "viaje_b_reclamada");
                orden(mc, "vuelo parada @p dar 2", "vuelo parada @p dar 5", "vuelo parada @p dar 11", "vuelo parada @p dar 14", "medalla dar @p 1", "mapa dar @p 1");
            }
            if (ticks > 380 && ticks < 700 && mc.screen != null && ticks % 20 == 0 && vuela == 0 && ticks < 640) {
                mc.setScreen(null); // el mapa que se abre solo
            }
            if (ticks == 700) {
                clic(mc, 1);
            }
            if (ticks == 730) {
                if (mc.screen == null) {
                    System.out.println("[PRUEBA] FALLA: no se abrió la ventana del viaje");
                } else {
                    // la fila de la zona 2
                    int w = mc.screen.width;
                    int h = mc.screen.height;
                    int y = Math.max(4, (h - (42 + 9 * 16 + 30)) / 2);
                    mc.screen.mouseClicked(w - 90, y + 42 + 16 + 6, 0);
                }
            }
            if (ticks == 736) {
                foto(mc, "viaje_c_ventana");
                int w = mc.screen.width;
                int h = mc.screen.height;
                int y = Math.max(4, (h - (42 + 9 * 16 + 30)) / 2);
                mc.screen.mouseClicked(w - 90, y + 42 + 9 * 16 + 4 + 8, 0);
                vuela = ticks;
                mc.options.hideGui = false;
            }
            if (vuela > 0) {
                int t = ticks - vuela;
                for (int q : new int[]{15, 45, 65, 90, 112, 135, 175, 200, 225, 250, 275, 292}) {
                    if (t == q) {
                        foto(mc, "viaje_d_" + (1000 + q));
                        System.out.println("[PRUEBA] " + q + ": va en " + mc.player.getVehicle() + " " + mc.player.position());
                    }
                }
                if (t == 340) {
                    double d = mc.player.position().distanceTo(new Vec3(p[2][0] + 0.5, p[2][1], p[2][2] + 0.5));
                    System.out.println("[PRUEBA] " + (d < 5 && mc.player.getVehicle() == null ? "llegó a la otra parada, a " + d : "FALLA: quedó a " + d + " de la parada, en " + mc.player.getVehicle()));
                    foto(mc, "viaje_e_llegada");
                }
                if (t == 360) {
                    mc.options.hideGui = false;
                    clic(mc, 2);
                }
                if (t == 380) {
                    foto(mc, "viaje_f_de_regreso");
                    // la pestaña de los lugares
                    int h = mc.screen.height;
                    mc.screen.mouseClicked(mc.screen.width - 50, Math.max(4, (h - (42 + 9 * 16 + 30)) / 2) + 22 + 6, 0);
                }
                if (t == 386) {
                    foto(mc, "viaje_f_lugares");
                    orden(mc, "mapa dar @p 2", "mapa dar @p 3", "medalla quitar @p 1");
                }
                if (t > 390 && t < 560 && t % 20 == 0) {
                    mc.setScreen(null);
                }
                if (t == 560) {
                    abrirMapa(mc);
                }
                if (t == 600) {
                    foto(mc, "viaje_g_candados");
                    mc.screen.mouseScrolled(mc.screen.width / 2.0 - 150, mc.screen.height / 2.0, 0, 3);
                }
                if (t == 630) {
                    foto(mc, "viaje_h_candados_cerca");
                    mc.setScreen(null);
                    mc.options.hideGui = true;
                    orden(mc, "gamemode spectator @a", "tp @a " + (p[2][0] + 1) + " " + (p[2][1] + 1) + " " + (p[2][2] + 9) + " 175 -8");
                }
                for (int i = 0; i < 9; i++) {
                    if (t == 660 + i * 150) {
                        canasta(mc, i + 1);
                    }
                    if (t == 660 + i * 150 + 26) {
                        foto(mc, "viaje_i_" + (i + 1));
                    }
                }
                // las paradas de frente y desde arriba, para ver que estén parejas
                int u = t - 660 - 9 * 150;
                int[] cual = {5, 11, 4};
                for (int i = 0; i < cual.length; i++) {
                    int[] c = p[cual[i]];
                    if (u == i * 260) {
                        orden(mc, "kill @e[type=axelismon:vuelo]", "tp @a " + (c[0] + 0.5) + " " + (c[1] + 16) + " " + (c[2] + 0.5) + " 0 90");
                    }
                    if (u == i * 260 + 130) {
                        poner(mc, cual[i]);
                    }
                    if (u == i * 260 + 190) {
                        foto(mc, "viaje_j_arriba_" + cual[i]);
                        double fx = (c[0] - poste[cual[i]].getX()) * 2.2;
                        double fz = (c[2] - poste[cual[i]].getZ()) * 2.2;
                        orden(mc, "tp @a " + (c[0] + 0.5 + fx) + " " + (c[1] + 2) + " " + (c[2] + 0.5 + fz) + " facing " + (c[0] + 0.5) + " " + (c[1] + 1.5) + " " + (c[2] + 0.5));
                    }
                    if (u == i * 260 + 230) {
                        foto(mc, "viaje_k_frente_" + cual[i]);
                    }
                }
                int[] lug = {0, 1, 9, 26};
                for (int i = 0; i < lug.length; i++) {
                    int e = 3 * 260 + i * 260;
                    int[] c = lugar(lug[i]);
                    if (u == e) {
                        orden(mc, "tp @a " + (c[0] + 0.5) + " " + (c[1] + 14) + " " + (c[2] + 0.5) + " 0 90");
                    }
                    if (u == e + 130) {
                        poner(mc, "Lugares", c);
                    }
                    if (u == e + 140) {
                        orden(mc, "tp @a " + (c[0] + (i < 2 ? 17.5 : i == 3 ? 15.5 : 11.5)) + " " + (c[1] + (i < 2 ? 7 : i == 3 ? 8 : 5)) + " " + (c[2] + (i < 2 ? 14.5 : i == 3 ? 24.5 : 9.5)) + " facing " + (c[0] + 0.5) + " " + (c[1] + (i == 3 ? 7 : 1)) + " " + (c[2] + 0.5));
                    }
                    if (u == e + 230) {
                        foto(mc, "viaje_l_lugar_" + lug[i]);
                    }
                }
                // adentro del ayuntamiento: doña Lupe y su ventanilla
                int v = u - 7 * 260;
                int[] ay = lugar(26);
                if (v == 0) {
                    orden(mc, "gamemode survival @a", "monedas fijar @p 12000", "vuelo parada @p quitar", "tp @a " + (ay[0] + 0.5) + " " + ay[1] + " " + (ay[2] - 0.6) + " 180 4");
                }
                if (v == 50) {
                    foto(mc, "viaje_m_lupe");
                    for (var e : mc.level.entitiesForRendering()) {
                        if (e.getName().getString().equals("Doña Lupe")) {
                            mc.gameMode.interact(mc.player, e, InteractionHand.MAIN_HAND);
                        }
                    }
                }
                if (v == 90) {
                    foto(mc, "viaje_n_platica");
                    System.out.println("[PRUEBA] " + (mc.screen == null ? "FALLA: doña Lupe no habló" : "doña Lupe habla: " + mc.screen.getClass().getSimpleName()));
                    mc.setScreen(null);
                    net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(permisos());
                }
                if (v == 120) {
                    foto(mc, "viaje_o_ventanilla");
                    if (mc.screen == null || !mc.screen.getClass().getSimpleName().equals("PantallaPermisos")) {
                        System.out.println("[PRUEBA] FALLA: no se abrió la ventanilla");
                    } else {
                        // dos clics al de tierra
                        int w = mc.screen.width;
                        int y = (mc.screen.height - 189) / 2 + 38 + 18;
                        mc.screen.mouseClicked(w / 2.0 + 95, y, 0);
                        mc.screen.mouseClicked(w / 2.0 + 95, y, 0);
                    }
                }
                if (v == 145) {
                    foto(mc, "viaje_p_comprado");
                    try {
                        Object d = Class.forName("com.axelismon.serie.Datos").getMethod("jugador", java.util.UUID.class).invoke(null, mc.player.getUUID());
                        System.out.println("[PRUEBA] " + (d.getClass().getField("permisoTierra").getBoolean(d) ? "compró el permiso de tierra" : "FALLA: no compró el permiso"));
                    } catch (ReflectiveOperationException e) {
                        System.out.println("[PRUEBA] FALLA: " + e);
                    }
                }
                if (v > 160) {
                    PruebaEquipo.tick(mc, v - 160, lugar(9));
                }
                if (v == 160 + 500) {
                    System.out.println("[PRUEBA] viaje terminado");
                    mc.stop();
                }
            }
        });
    }
}
