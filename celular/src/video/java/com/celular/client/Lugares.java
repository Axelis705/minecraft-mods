package com.celular.client;

import com.axeliscore.test.ClientTest;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Busca en el mundo dónde se ven bien las letras: piedra pareja enfrente, un árbol solo, agua, lava y un claro de pasto. Fotos de los mejores. */
final class Lugares {
    private static final String[] QUE = {"piedra", "arbol", "agua", "lava", "claro"};

    private record Sitio(double nota, int x, int y, int z, int yaw) {
    }

    private Lugares() {
    }

    private static boolean piedra(BlockState b) {
        return b.is(BlockTags.BASE_STONE_OVERWORLD);
    }

    /** Qué tan bueno es pararse en (x, z) mirando hacia d. */
    private static double[] nota(ServerLevel l, int x, int y, int z, Direction d) {
        Direction s = d.getClockWise();
        BlockPos o = new BlockPos(x, y, z);
        double[] n = new double[QUE.length];
        // el camino hasta enfrente: sin nada que tape a la altura de los ojos
        int libre = 0;
        for (int i = 1; i <= 16; i++) {
            BlockPos p = o.relative(d, i);
            if (!l.getBlockState(p.above(1)).getCollisionShape(l, p.above(1)).isEmpty() || !l.getBlockState(p.above(2)).getCollisionShape(l, p.above(2)).isEmpty()) {
                break;
            }
            libre = i;
        }
        if (libre < 5) {
            return n;
        }
        if (libre < 14) {
            int q = 0, lg = 0, lado = 0;
            for (int a = -5; a <= 5; a++) {
                for (int h = 1; h <= 6; h++) {
                    BlockState b = l.getBlockState(o.relative(d, libre + 1).relative(s, a).above(h));
                    q += piedra(b) ? 1 : 0;
                    if (b.is(BlockTags.LOGS)) {
                        lg += a == 0 ? 1 : 0;
                        lado += a == 0 ? 0 : 1;
                    }
                }
            }
            n[0] = q;
            n[1] = lg >= 3 && libre >= 6 ? lg * 4 - lado : 0;
        }
        int w = 0, v = 0, c = 0;
        for (int i = 3; i <= 14; i++) {
            for (int a = -5; a <= 5; a++) {
                BlockPos p = o.relative(d, i).relative(s, a);
                for (int h = -3; h <= -1; h++) {
                    w += l.getFluidState(p.above(h)).is(FluidTags.WATER) && l.getBlockState(p.above(h + 1)).isAir() ? 1 : 0;
                    v += l.getFluidState(p.above(h)).is(FluidTags.LAVA) && l.getBlockState(p.above(h + 1)).isAir() ? 1 : 0;
                }
                c += l.getBlockState(p.below()).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK) && l.getBlockState(p).isAir() ? 1 : 0;
            }
        }
        n[2] = libre > 12 ? w : 0;
        n[3] = v;
        n[4] = libre > 14 ? c : 0;
        return n;
    }

    /** (En el servidor) Un árbol solo, justo enfrente y con el camino libre, cerca de ahí: {x, z, hacia dónde}. */
    static double[] arbol(int cx, int cz, int r) {
        ServerLevel l = TomasCelular.nivel();
        double mejor = 0;
        double[] s = {cx, cz, 270};
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                int y = TomasCelular.suelo(x, z);
                if (l.getBlockState(new BlockPos(x, y - 1, z)).is(BlockTags.LOGS)) {
                    continue;
                }
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    double n = nota(l, x, y, z, d)[1];
                    // a unos 9 bloques se ve completo
                    int lejos = 1;
                    while (lejos < 16 && !l.getBlockState(new BlockPos(x, y, z).relative(d, lejos).above(2)).is(BlockTags.LOGS)) {
                        lejos++;
                    }
                    n = n <= 0 ? 0 : n - Math.abs(lejos - 9) * 1.5 - Math.abs(l.getBlockState(new BlockPos(x, y, z).relative(d, lejos)).is(BlockTags.LOGS) ? 0 : 6);
                    if (n > mejor) {
                        mejor = n;
                        s = new double[]{x, z, d.toYRot()};
                    }
                }
            }
        }
        return s;
    }

    static void escenario(ClientTest.Script t) {
        List<List<Sitio>> top = new ArrayList<>();
        boolean[] listo = {false};
        t.add("reglas", 1000, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("time set 2500");
            t.cmd("weather clear 999999");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule sendCommandFeedback false");
            Minecraft.getInstance().options.hideGui = true;
        });
        t.add("buscar", 500, () -> Minecraft.getInstance().getSingleplayerServer().execute(() -> {
            ServerLevel l = TomasCelular.nivel();
            for (int i = 0; i < QUE.length; i++) {
                top.add(new ArrayList<>());
            }
            try {
                for (int[] c : new int[][]{{540, -230, 150}, {-496, 576, 70}}) {
                    for (int x = c[0] - c[2]; x <= c[0] + c[2]; x += 3) {
                        for (int z = c[1] - c[2]; z <= c[1] + c[2]; z += 3) {
                            int y = TomasCelular.suelo(x, z);
                            BlockState b = l.getBlockState(new BlockPos(x, y - 1, z));
                            if (!l.getFluidState(new BlockPos(x, y - 1, z)).isEmpty() || b.is(BlockTags.LOGS) || !l.canSeeSky(new BlockPos(x, y + 1, z))) {
                                continue;
                            }
                            for (Direction d : Direction.Plane.HORIZONTAL) {
                                double[] n = nota(l, x, y, z, d);
                                for (int i = 0; i < n.length; i++) {
                                    if (n[i] > 0) {
                                        top.get(i).add(new Sitio(n[i], x, y, z, (int) d.toYRot()));
                                    }
                                }
                            }
                        }
                    }
                }
                for (int i = 0; i < QUE.length; i++) {
                    List<Sitio> s = top.get(i), elegidos = new ArrayList<>();
                    s.sort((a, b) -> Double.compare(b.nota, a.nota));
                    for (Sitio q : s) {
                        if (elegidos.size() < 4 && elegidos.stream().allMatch(e -> Math.hypot(e.x - q.x, e.z - q.z) > 22)) {
                            elegidos.add(q);
                        }
                    }
                    top.set(i, elegidos);
                }
            } catch (Throwable ex) {
                t.log("LUGAR error " + ex);
            }
            listo[0] = true;
        }));
        t.waitFor("lugares", 25 * 60 * 1000L, () -> listo[0]);
        for (int i = 0; i < QUE.length; i++) {
            for (int k = 0; k < 4; k++) {
                int a = i, b = k;
                t.add("ir", 9000, () -> {
                    if (b < top.get(a).size()) {
                        Sitio s = top.get(a).get(b);
                        t.log(String.format(Locale.ROOT, "LUGAR %s_%d nota=%.0f %d %d %d yaw=%d", QUE[a], b, s.nota, s.x, s.y, s.z, s.yaw));
                        t.cmd("tp @a " + (s.x + 0.5) + " " + s.y + " " + (s.z + 0.5) + " " + s.yaw + " 2");
                    }
                });
                t.add("foto", 700, () -> {
                    if (b < top.get(a).size()) {
                        t.shot("lugar_" + QUE[a] + "_" + b);
                    }
                });
            }
        }
        // los fondos para las apps, a la altura de los ojos
        for (int[] q : new int[][]{{576, -224}, {560, -240}, {590, -215}, {-496, 576}, {-484, 588}}) {
            for (int g = 0; g < 4; g++) {
                int yaw = g * 90 + 45 * (q[0] % 2);
                t.add("fondo", g == 0 ? 9000 : 1500, () -> Minecraft.getInstance().getSingleplayerServer().execute(() -> {
                    int y = TomasCelular.suelo(q[0], q[1]);
                    t.cmd("tp @a " + (q[0] + 0.5) + " " + y + " " + (q[1] + 0.5) + " " + yaw + " 2");
                }));
                t.add("foto", 500, () -> t.shot("fondo_" + q[0] + "_" + q[1] + "_" + yaw));
            }
        }
    }
}
