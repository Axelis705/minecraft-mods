package prueba.axelismon;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/** Las cajas de premios en el juego de verdad: se ven, enseñan lo que traen y se abren (fotos). */
final class PruebaCajas {
    private PruebaCajas() {
    }

    private static int ticks;
    private static int abierta = -1;
    private static int cual;
    private static final Set<Integer> FOTOS = Set.of(5, 12, 20, 25, 30, 42, 60, 78, 86, 94, 102, 107, 112);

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

    private static void clic(Minecraft mc, int x) {
        BlockPos p = new BlockPos(x, 100, 0);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(p), Direction.SOUTH, p, false));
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
            if (abierta >= 0) {
                int t = ticks - abierta;
                if (FOTOS.contains(t)) {
                    foto(mc, "caja_" + (char) ('c' + cual) + "_" + (1000 + t));
                }
                if (t == 150) {
                    abierta = -1;
                    cual++;
                    if (cual == 1) {
                        orden(mc, "clear @a", "caja llave @a evento 1", "tp @a 6.5 100 4.2 180 -4", "time set 14500");
                        ticks = 400;
                    } else {
                        System.out.println("[PRUEBA] cajas terminadas");
                        mc.stop();
                    }
                }
                return;
            }
            switch (ticks) {
                case 40 -> orden(mc, "gamerule doDaylightCycle false", "gamerule doMobSpawning false", "time set 5000", "weather clear", "gamemode survival @a",
                        "fill -9 99 -9 9 99 9 minecraft:polished_andesite", "fill -9 100 -9 9 106 -9 minecraft:deepslate_bricks",
                        "execute positioned 0 100 0 run setblock -3 100 0 axelismon:caja_comun[facing=south,zona=1]", "setblock 0 100 0 axelismon:caja_rara[facing=south,zona=4]",
                        "setblock 3 100 0 axelismon:caja_epica[facing=south,zona=7]", "setblock 6 100 0 axelismon:caja_evento[facing=south,zona=0]", "clear @a", "tp @a 2 100 4.8 180 8",
                        "caja llave @a comun 2", "caja llave @a rara 2", "caja llave @a epica 1", "caja llave @a evento 1");
                case 150 -> foto(mc, "caja_a_todas");
                case 155 -> orden(mc, "tp @a -2.5 100 3.2 180 14");
                case 180 -> foto(mc, "caja_a_tienta");
                case 185 -> {
                    mc.player.getInventory().selected = 8;
                }
                case 195 -> clic(mc, -3);
                case 225 -> foto(mc, "caja_b_lista");
                case 230 -> {
                    mc.setScreen(null);
                    orden(mc, "tp @a 3.5 100 3.2 180 8");
                }
                case 240 -> clic(mc, 3);
                case 270 -> foto(mc, "caja_b_lista_epica");
                case 275 -> {
                    if (mc.screen != null) {
                        mc.screen.keyPressed(257, 0, 0);
                    }
                    orden(mc, "tp @a 3.5 100 3.9 180 -4");
                    abierta = ticks;
                }
                case 430 -> {
                    mc.player.getInventory().selected = 0;
                }
                case 440 -> {
                    clic(mc, 6);
                    abierta = ticks;
                }
                default -> {
                }
            }
        });
    }
}
