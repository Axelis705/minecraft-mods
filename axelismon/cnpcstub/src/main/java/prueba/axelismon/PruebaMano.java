package prueba.axelismon;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

import java.util.Set;

/** El juego de verdad: se topa con una cúpula caminando y se prende un portal para ver a la mano (fotos). */
final class PruebaMano {
    private PruebaMano() {
    }

    private static int ticks;
    private static int prendido = -1;
    private static final Set<Integer> FOTOS = Set.of(12, 73, 80, 90, 104, 26, 30, 36, 50, 66, 76, 86, 96, 108, 124, 136, 148, 156, 159, 161, 164, 168, 174, 182, 190, 200, 214, 222, 232, 250);

    private static void orden(Minecraft mc, String c) {
        MinecraftServer s = mc.getSingleplayerServer();
        s.execute(() -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), c));
    }

    static void registrar() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.level == null || mc.player == null || mc.getSingleplayerServer() == null) {
                return;
            }
            ticks++;
            if (prendido >= 0) {
                int t = ticks - prendido;
                if (FOTOS.contains(t)) {
                    foto(mc, "mano_" + (1000 + t));
                }
                if (t == 262) {
                    mc.getSingleplayerServer().execute(() -> {
                        ServerLevel w = mc.getSingleplayerServer().overworld();
                        int o = 0;
                        for (BlockPos p : BlockPos.betweenClosed(-3, w.getMinBuildHeight(), 28, 5, 20, 36)) {
                            if (w.getBlockState(p).is(Blocks.OBSIDIAN) || w.getBlockState(p).is(Blocks.NETHER_PORTAL)) {
                                o++;
                            }
                        }
                        System.out.println("[PRUEBA] bloques del portal que quedaron: " + o);
                    });
                }
                if (t == 275) {
                    System.out.println("[PRUEBA] mano terminada");
                    mc.stop();
                }
                return;
            }
            switch (ticks) {
                case 40 -> {
                    orden(mc, "time set 5000");
                    orden(mc, "gamerule doDaylightCycle false");
                    orden(mc, "gamerule doMobSpawning false");
                    orden(mc, "weather clear");
                    orden(mc, "gamemode survival @a");
                    orden(mc, "serie dia 1");
                    orden(mc, "lugar crear Aviso_de_prueba -30 -64 -60 30 0 -20 0 false");
                    orden(mc, "cupula crear zona2 -80 14 80 170 3 1 -61");
                    orden(mc, "tp @a 0.5 -60 -45 0 -12");
                }
                case 62 -> foto(mc, "cupula_0_lejos");
                case 64 -> orden(mc, "tp @a 0.5 -60 2 0 -8");
                case 72 -> foto(mc, "cupula_1_armando");
                case 82 -> foto(mc, "cupula_2_armando");
                case 120 -> foto(mc, "cupula_3_lista");
                case 122 -> mc.options.keyUp.setDown(true);
                case 135 -> foto(mc, "cupula_4_cerca");
                case 178 -> {
                    foto(mc, "cupula_5_choca");
                    System.out.println("[PRUEBA] caminando contra la cúpula (empieza en z=14): z=" + mc.player.getZ());
                    // en diagonal: debe resbalar por la orilla
                    mc.options.keyRight.setDown(true);
                }
                case 210 -> {
                    System.out.println("[PRUEBA] resbala: x=" + mc.player.getX() + " z=" + mc.player.getZ());
                    mc.options.keyUp.setDown(false);
                    mc.options.keyRight.setDown(false);
                    orden(mc, "tp @a 0.5 -60 60.5 0 10");
                }
                case 225 -> {
                    System.out.println("[PRUEBA] teletransporte adentro: z=" + mc.player.getZ());
                    foto(mc, "cupula_6_regresa");
                    orden(mc, "cupula abrir zona2");
                }
                case 240 -> {
                    orden(mc, "tp @a 1.5 -60 15 0 -6");
                    mc.getSingleplayerServer().execute(() -> {
                        ServerLevel w = mc.getSingleplayerServer().overworld();
                        for (int x = 0; x < 4; x++) {
                            for (int y = 0; y < 5; y++) {
                                if (x == 0 || x == 3 || y == 0 || y == 4) {
                                    w.setBlockAndUpdate(new BlockPos(x, -61 + y, 32), Blocks.OBSIDIAN.defaultBlockState());
                                }
                            }
                        }
                    });
                }
                case 275 -> {
                    foto(mc, "mano_1000");
                    mc.getSingleplayerServer().execute(() -> mc.getSingleplayerServer().overworld()
                            .setBlockAndUpdate(new BlockPos(1, -60, 32), Blocks.FIRE.defaultBlockState()));
                    prendido = ticks;
                }
                default -> {
                }
            }
        });
    }

    private static void foto(Minecraft mc, String n) {
        Screenshot.grab(mc.gameDirectory, n + ".png", mc.getMainRenderTarget(), c -> {
        });
    }
}
