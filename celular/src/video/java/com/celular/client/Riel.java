package com.celular.client;

import com.axeliscore.video.client.Grabadora;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Un paseo sin tropiezos: busca por dónde pasar (sin troncos ni hoyos ni paredes), suaviza el camino y las subidas, y lleva a quien
 * graba por ahí a paso parejo, como si caminara con mucha calma.
 */
final class Riel implements Grabadora.Camara {
    private static final int ANCHO = 14;
    private final double[] px, py, pz;
    private final double paso, corre;
    private final float desdeSeg;

    /** En el hilo del servidor. {@code corre}: desde qué segundo va más rápido. */
    Riel(double x, double z, double yaw, int largo, double corre, float desdeSeg) {
        ServerLevel l = TomasCelular.nivel();
        double a = Math.toRadians(yaw), fx = -Math.sin(a), fz = Math.cos(a), lx = fz, lz = -fx;
        int n = largo, m = 2 * ANCHO + 1;
        double[][] h = new double[n][m], c = new double[n][m];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < m; j++) {
                int bx = Mth.floor(x + fx * i + lx * (j - ANCHO)), bz = Mth.floor(z + fz * i + lz * (j - ANCHO));
                int s = TomasCelular.suelo(bx, bz);
                h[i][j] = s;
                double q = l.getFluidState(new BlockPos(bx, s - 1, bz)).isEmpty() ? 0 : 30;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        for (int u = 1; u <= 3; u++) {
                            BlockPos b = new BlockPos(bx + dx, s + u, bz + dz);
                            if (!l.getBlockState(b).getCollisionShape(l, b).isEmpty()) {
                                q += u == 1 ? 3 : 400;
                            }
                        }
                    }
                }
                c[i][j] = q;
            }
        }
        // el camino más barato (como en un mapa): pocas subidas, sin choques y sin zigzaguear
        double[][] v = new double[n][m];
        int[][] de = new int[n][m];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < m; j++) {
                double mejor = i == 0 ? (Math.abs(j - ANCHO) <= 9 ? 0 : 1e6) : 1e12;
                for (int k = -1; i > 0 && k <= 1; k++) {
                    int o = j + k;
                    if (o < 0 || o >= m) {
                        continue;
                    }
                    double d = Math.abs(h[i][j] - h[i - 1][o]), w = v[i - 1][o] + Math.abs(k) * 1.6 + d * 2.5 + (d > 1 ? 25 * d : 0);
                    if (w < mejor) {
                        mejor = w;
                        de[i][j] = o;
                    }
                }
                v[i][j] = mejor + c[i][j] + Math.abs(j - ANCHO) * 0.05;
            }
        }
        int j = 0;
        for (int k = 0; k < m; k++) {
            j = v[n - 1][k] < v[n - 1][j] ? k : j;
        }
        double[] lado = new double[n], alto = new double[n];
        for (int i = n - 1; i >= 0; i--) {
            lado[i] = j - ANCHO;
            alto[i] = h[i][j];
            j = de[i][j];
        }
        lado = suave(lado, 3);
        double[] al = suave(alto, 3);
        for (int i = 0; i < n; i++) {
            // nunca más abajo que el suelo
            for (int k = -1; k <= 1; k++) {
                al[i] = Math.max(al[i], alto[Mth.clamp(i + k, 0, n - 1)] - 0.35);
            }
        }
        al = suave(al, 1.5);
        px = new double[n];
        py = new double[n];
        pz = new double[n];
        for (int i = 0; i < n; i++) {
            px[i] = x + fx * i + lx * lado[i];
            pz[i] = z + fz * i + lz * lado[i];
            py[i] = al[i] + 1.66;
        }
        paso = 3.3;
        this.corre = corre;
        this.desdeSeg = desdeSeg;
        // sin pasto alto justo donde pasa la cámara (taparía todo)
        for (int i = 0; i < n; i++) {
            BlockPos o = BlockPos.containing(px[i], py[i] - 1.6, pz[i]);
            // y si al suavizar el camino quedó una hoja o una rama donde va la cabeza, se quita
            for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(px[i] - 0.7, py[i] - 0.6, pz[i] - 0.7), BlockPos.containing(px[i] + 0.7, py[i] + 0.7, pz[i] + 0.7))) {
                var q = l.getBlockState(b);
                if (q.is(net.minecraft.tags.BlockTags.LEAVES) || q.is(net.minecraft.tags.BlockTags.LOGS)) {
                    l.setBlock(b, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            }
            for (BlockPos b : BlockPos.betweenClosed(o.offset(-1, -2, -1), o.offset(1, 3, 1))) {
                var q = l.getBlockState(b);
                if (q.is(net.minecraft.world.level.block.Blocks.GRASS) || q.is(net.minecraft.world.level.block.Blocks.TALL_GRASS)) {
                    l.setBlock(b, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            }
        }
        com.celular.Celular.LOGGER.info("RIEL costo={} largo={}", (int) v[n - 1][0], n);
    }

    private static double[] suave(double[] a, double sigma) {
        double[] b = new double[a.length];
        int r = (int) Math.ceil(sigma * 3);
        for (int i = 0; i < a.length; i++) {
            double s = 0, w = 0;
            for (int k = -r; k <= r; k++) {
                double g = Math.exp(-k * k / (2 * sigma * sigma));
                s += g * a[Mth.clamp(i + k, 0, a.length - 1)];
                w += g;
            }
            b[i] = s / w;
        }
        return b;
    }

    private Vec3 punto(double d) {
        double q = Mth.clamp(d, 0, px.length - 1.001);
        int i = (int) q;
        double k = q - i;
        return new Vec3(Mth.lerp(k, px[i], px[i + 1]), Mth.lerp(k, py[i], py[i + 1]), Mth.lerp(k, pz[i], pz[i + 1]));
    }

    /** Cuántos bloques lleva a los {@code s} segundos (arranca suave y, si toca, acelera suave). */
    private double lleva(double s) {
        double t = Math.max(0, s - desdeSeg), d = paso * (t < 1.2 ? t * t / 2.4 : t - 0.6), r = Math.max(0, s - corre);
        return d + 2.2 * (r < 1.2 ? r * r / 2.4 : r - 0.6);
    }

    /** (En el servidor) Los animales que van a estorbar se quitan desde lejos, antes de llegar. */
    void despejar(double s) {
        ServerLevel l = TomasCelular.nivel();
        double d = lleva(s);
        for (int i = (int) d + (s < 0.3 ? 0 : 16); i < Math.min(px.length, d + 60); i += 3) {
            Vec3 p = new Vec3(px[i], py[i], pz[i]);
            for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(p, p).inflate(4.5, 4, 4.5))) {
                e.discard();
            }
        }
    }

    @Override
    public Grabadora.Vista en(float s) {
        double d = lleva(s), anda = Math.min(1, Math.max(0, s - desdeSeg) / 1.2);
        Vec3 p = punto(d).add(0, 0.035 * anda * Math.sin(d * 2.6), 0);
        // mira hacia donde va el camino, un poco adelante, volteando apenas a los lados
        Vec3 q = punto(d + 9), b = punto(d + 14), f = q.scale(0.6).add(b.scale(0.4)).subtract(p);
        double yaw = Math.atan2(-f.x, f.z) + Math.toRadians(3.5 * Math.sin(s * 0.45));
        double alt = Mth.clamp(Math.atan2(f.y * 0.5, Math.hypot(f.x, f.z)), -0.25, 0.25) + Math.toRadians(1.5 * Math.sin(s * 0.33) - 1);
        return new Grabadora.Vista(p, p.add(-Math.sin(yaw) * Math.cos(alt) * 10, Math.sin(alt) * 10, Math.cos(yaw) * Math.cos(alt) * 10));
    }
}
