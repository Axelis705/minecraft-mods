package prueba.axelismon;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/** Busca lugares bonitos en un mundo normal (un claro plano delante y árboles o montañas al fondo) y les toma foto. */
final class Paisajes {
    private Paisajes() {
    }

    record Toma(BlockPos p, float yaw, double nota, String nombre) {
    }

    private static final List<Toma> TOMAS = new ArrayList<>();
    private static volatile boolean listo;
    private static boolean buscando;
    private static int i = -1;
    private static int espera;

    static void registrar() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.level == null || mc.player == null || mc.getSingleplayerServer() == null) {
                return;
            }
            mc.options.hideGui = true;
            if (!buscando) {
                buscando = true;
                mc.getSingleplayerServer().execute(() -> {
                    try {
                        buscar(mc);
                    } catch (Throwable e) {
                        e.printStackTrace();
                    }
                    listo = true;
                });
                return;
            }
            if (!listo) {
                return;
            }
            if (espera > 0) {
                espera--;
                if (espera == 0) {
                    String n = String.format("p%02d_%s.png", i, TOMAS.get(i).nombre());
                    Screenshot.grab(mc.gameDirectory, n, mc.getMainRenderTarget(), c -> System.out.println("[PRUEBA] foto " + n));
                }
                return;
            }
            i++;
            if (i >= TOMAS.size()) {
                System.out.println("[PRUEBA] paisajes terminado");
                mc.stop();
                return;
            }
            Toma t = TOMAS.get(i);
            System.out.println("[PRUEBA] toma " + i + ": " + t);
            mc.getSingleplayerServer().execute(() -> {
                ServerPlayer sp = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                sp.setGameMode(GameType.SPECTATOR);
                sp.teleportTo(sp.serverLevel(), t.p().getX() + 0.5, t.p().getY() + 0.35, t.p().getZ() + 0.5, t.yaw(), 5f);
            });
            espera = 340;
        });
    }

    private static void buscar(Minecraft mc) {
        ServerLevel w = mc.getSingleplayerServer().overworld();
        w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, w.getServer());
        w.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, w.getServer());
        w.setDayTime(1800);
        w.setWeatherParameters(999999, 0, false, false);
        List<ResourceKey<Biome>> biomas = List.of(Biomes.CHERRY_GROVE, Biomes.FLOWER_FOREST, Biomes.MEADOW, Biomes.BIRCH_FOREST, Biomes.FOREST, Biomes.PLAINS);
        int[][] origenes = {{0, 0}, {5000, 2000}, {-4500, 5500}};
        for (ResourceKey<Biome> b : biomas) {
            int van = 0;
            for (int[] o : origenes) {
                if (van >= (b == Biomes.CHERRY_GROVE ? 3 : 2)) {
                    break;
                }
                var r = w.findClosestBiome3d(h -> h.is(b), new BlockPos(o[0], 80, o[1]), 6400, 32, 64);
                if (r == null) {
                    continue;
                }
                Toma t = mejor(w, r.getFirst(), b);
                if (t != null) {
                    TOMAS.add(t);
                    van++;
                }
            }
        }
        System.out.println("[PRUEBA] tomas: " + TOMAS.size());
    }

    private static Toma mejor(ServerLevel w, BlockPos c, ResourceKey<Biome> b) {
        int R = 40;
        int borde = R + 56;
        for (int x = (c.getX() - borde) >> 4; x <= (c.getX() + borde) >> 4; x++) {
            for (int z = (c.getZ() - borde) >> 4; z <= (c.getZ() + borde) >> 4; z++) {
                w.getChunk(x, z);
            }
        }
        Toma m = null;
        for (int x = c.getX() - R; x <= c.getX() + R; x += 4) {
            for (int z = c.getZ() - R; z <= c.getZ() + R; z += 4) {
                int y = w.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                if (y <= w.getSeaLevel() || !w.getBiome(new BlockPos(x, y, z)).is(b)) {
                    continue;
                }
                for (int a = 0; a < 16; a++) {
                    double yaw = a * 22.5;
                    double fx = -Math.sin(Math.toRadians(yaw));
                    double fz = Math.cos(Math.toRadians(yaw));
                    double nota = 0;
                    boolean sirve = true;
                    for (int d = 1; d <= 11 && sirve; d++) {
                        for (double l = -1; l <= 1; l += 0.25) {
                            int px = (int) Math.floor(x + fx * d - fz * l * d);
                            int pz = (int) Math.floor(z + fz * d + fx * l * d);
                            int h = w.getHeight(Heightmap.Types.MOTION_BLOCKING, px, pz);
                            int dif = Math.abs(h - y);
                            if (dif > 2) {
                                sirve = false;
                                break;
                            }
                            nota -= dif * 0.35;
                        }
                    }
                    if (!sirve) {
                        continue;
                    }
                    for (int d = 15; d <= 55; d += 2) {
                        for (double l = -0.9; l <= 0.9; l += 0.15) {
                            int px = (int) Math.floor(x + fx * d - fz * l * d);
                            int pz = (int) Math.floor(z + fz * d + fx * l * d);
                            int hojas = w.getHeight(Heightmap.Types.MOTION_BLOCKING, px, pz);
                            int suelo = w.getHeight(Heightmap.Types.OCEAN_FLOOR, px, pz);
                            boolean arbol = hojas - w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz) > 1;
                            nota += arbol && Math.abs(l) > 0.25 ? 0.16 : 0;
                            nota += hojas < y - 1 ? 0.05 : 0;
                            nota += suelo < w.getSeaLevel() - 1 ? 0.12 : 0;
                            nota -= d < 30 && hojas > y + 12 ? 0.12 : 0;
                        }
                    }
                    if (m == null || nota > m.nota()) {
                        m = new Toma(new BlockPos(x, y, z), (float) yaw, nota, b.location().getPath());
                    }
                }
            }
        }
        return m;
    }
}
