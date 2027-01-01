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

/** El diseño del centro comercial puesto en un mundo vacío, visto desde varios lados, y la caja legendaria (fotos). */
final class PruebaMercado {
    private PruebaMercado() {
    }

    private static int ticks;
    private static final String[] VISTAS = {"-164 99 540 180 12", "-150 108 530 145 35", "-176 97 512 -100 12", "-215 101 455 135 15", "-113 101 455 -135 15", "-215 101 565 45 15", "-113 101 565 -45 15",
            "-190 100 490 140 18", "-140 100 490 -140 18", "-202 97 557 180 2", "-140 101 530 -40 18", "-110 98 510 90 5", "-191 96 455 180 5", "-164 130 575 180 50"};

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
                orden(mc, "gamerule doDaylightCycle false", "gamerule doMobSpawning false", "gamerule commandModificationBlockLimit 200000", "time set 6000", "weather clear", "gamemode spectator @a",
                        "forceload add -272 402 -57 617", "tp @a -164 110 510");
            }
            if (ticks == 200) {
                orden(mc, "fill -268 91 408 -60 91 612 minecraft:stone", "fill -268 92 408 -60 92 612 minecraft:polished_diorite");
            }
            if (ticks == 230) {
                MinecraftServer s = mc.getSingleplayerServer();
                s.execute(() -> {
                    try {
                        var m = Class.forName("com.axelismon.serie.Mercado").getMethod("poner", net.minecraft.server.level.ServerLevel.class, ChunkPos.class, boolean.class);
                        int n = 0;
                        for (int x = -272 >> 4; x <= -56 >> 4; x++) {
                            for (int z = 402 >> 4; z <= 618 >> 4; z++) {
                                n += (int) m.invoke(null, s.overworld(), new ChunkPos(x, z), true);
                            }
                        }
                        System.out.println("[PRUEBA] bloques puestos " + n);
                    } catch (ReflectiveOperationException e) {
                        System.out.println("[PRUEBA] FALLA: " + e);
                    }
                });
                orden(mc, "setblock -164 94 510 axelismon:caja_legendaria[facing=south]", "setblock -174 94 500 axelismon:caja_comun[facing=east,girada=true]", "setblock -154 94 500 axelismon:caja_rara[facing=south,girada=true]",
                        "setblock -154 94 520 axelismon:caja_epica[facing=west,girada=true]", "setblock -174 94 520 axelismon:caja_evento[facing=north,girada=true]");
                mc.options.hideGui = true;
            }
            int v = (ticks - 400) / 60;
            if (ticks >= 400 && v < VISTAS.length) {
                if (ticks % 60 == 40) {
                    orden(mc, "tp @a " + VISTAS[v]);
                }
                if (ticks % 60 == 39 && v > 0 || ticks % 60 == 39 && ticks > 440) {
                    foto(mc, "mercado_" + (char) ('a' + v - 1));
                }
            }
            int fin = 400 + VISTAS.length * 60;
            if (ticks == fin + 20) {
                foto(mc, "mercado_" + (char) ('a' + VISTAS.length - 1));
                orden(mc, "gamemode survival @a", "clear @a", "tp @a -163.5 94 513.6 180 2", "caja llave @a legendaria 2");
                mc.options.hideGui = false;
            }
            if (ticks == fin + 60) {
                mc.player.getInventory().selected = 8;
                BlockPos p = new BlockPos(-164, 94, 510);
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(p), Direction.SOUTH, p, false));
            }
            if (ticks == fin + 90) {
                foto(mc, "legendaria_a_lista");
                mc.screen.keyPressed(257, 0, 0);
            }
            if (ticks == fin + 125) {
                foto(mc, "legendaria_b_gira");
                mc.pauseGame(false); // en pausa: la caja debe esperar igual que el servidor
            }
            if (ticks == fin + 225) {
                foto(mc, "legendaria_c_pausa");
                mc.setScreen(null);
            }
            if (ticks == fin + 290) {
                foto(mc, "legendaria_d_sale");
            }
            if (ticks == fin + 345) {
                foto(mc, "legendaria_e_fin");
                mc.player.getInventory().selected = 0;
                BlockPos p = new BlockPos(-164, 94, 510);
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(p), Direction.SOUTH, p, false));
            }
            if (ticks == fin + 365) {
                foto(mc, "legendaria_f_otra");
                System.out.println("[PRUEBA] llaves que quedan " + mc.player.getInventory().items.stream().mapToInt(x -> x.getCount()).sum());
                System.out.println("[PRUEBA] mercado terminado");
                mc.stop();
            }
        });
    }
}
