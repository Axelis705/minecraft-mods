package com.axelismon;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * Hasta dónde llega la isla: un rectángulo de esquinas muy redondas, con un muro de nubes que no se cruza. El mapa hecho a mano termina un poco
 * después (en 1536); de ahí en adelante el mundo es mar parejo (ver MarMixin), para que nunca se asome el terreno normal del juego.
 */
public final class Orilla {
    private Orilla() {
    }

    private static final double X0 = -1456;
    private static final double Z0 = -1460;
    private static final double X1 = 1530;
    private static final double Z1 = 1446;
    private static final double R = 220;
    /** A cuánto de la orilla se detiene uno: las nubes salen hacia adentro hasta poco antes. */
    public static final double MARGEN = 17;
    private static final int FIN = 96;
    /** El generador del mundo de la isla (null = este mundo no es la isla y no se toca nada). */
    public static volatile Object generador;

    /** ¿Ese pedazo ya no es parte del mapa hecho a mano? */
    public static boolean mar(Object deQuien, ChunkPos c) {
        return generador != null && generador == deQuien && (c.x < -FIN || c.x >= FIN || c.z < -FIN || c.z >= FIN);
    }

    /** Distancia a la orilla: negativa adentro de la isla. */
    public static double distancia(double x, double z) {
        double qx = Math.abs(x - (X0 + X1) / 2) - (X1 - X0) / 2 + R;
        double qz = Math.abs(z - (Z0 + Z1) / 2) - (Z1 - Z0) / 2 + R;
        return Math.min(Math.max(qx, qz), 0) + Math.hypot(Math.max(qx, 0), Math.max(qz, 0)) - R;
    }

    private static Vec3 afuera(double x, double z) {
        double dx = x - (X0 + X1) / 2;
        double dz = z - (Z0 + Z1) / 2;
        double qx = Math.abs(dx) - (X1 - X0) / 2 + R;
        double qz = Math.abs(dz) - (Z1 - Z0) / 2 + R;
        double sx = Math.signum(dx);
        double sz = Math.signum(dz);
        if (qx > 0 && qz > 0) {
            double l = Math.hypot(qx, qz);
            return new Vec3(sx * qx / l, 0, sz * qz / l);
        }
        return qx > qz ? new Vec3(sx, 0, 0) : new Vec3(0, 0, sz);
    }

    /** El mismo punto, pero sin pasarse de donde está permitido. */
    public static Vec3 meter(Vec3 p, double margen) {
        double x = p.x;
        double z = p.z;
        for (int i = 0; i < 4; i++) {
            double d = distancia(x, z) + margen;
            if (d <= 0) {
                break;
            }
            Vec3 n = afuera(x, z);
            x -= n.x * (d + 0.001);
            z -= n.z * (d + 0.001);
        }
        return new Vec3(x, p.y, z);
    }

    /** Recorta un paso para no cruzar: se resbala a lo largo de las nubes. */
    public static Vec3 frenar(Vec3 pos, Vec3 paso) {
        if (distancia(pos.x + paso.x, pos.z + paso.z) + MARGEN <= 0) {
            return paso;
        }
        Vec3 a = meter(pos.add(paso.x, 0, paso.z), MARGEN);
        return new Vec3(a.x - pos.x, paso.y, a.z - pos.z);
    }

    // ------------------------------------------------------------------ para dibujar: la orilla recorrida de principio a fin

    public static final double LARGO = 2 * (X1 - X0 - 2 * R) + 2 * (Z1 - Z0 - 2 * R) + 2 * Math.PI * R;

    /** {x, z, hacia afuera x, hacia afuera z} a esa distancia del inicio. */
    public static double[] punto(double s) {
        double lx = X1 - X0 - 2 * R;
        double lz = Z1 - Z0 - 2 * R;
        double c = Math.PI * R / 2;
        s = (s % LARGO + LARGO) % LARGO;
        if (s < lx) {
            return new double[]{X0 + R + s, Z1, 0, 1};
        }
        if ((s -= lx) < c) {
            return arco(X1 - R, Z1 - R, Math.PI / 2 - s / R);
        }
        if ((s -= c) < lz) {
            return new double[]{X1, Z1 - R - s, 1, 0};
        }
        if ((s -= lz) < c) {
            return arco(X1 - R, Z0 + R, -s / R);
        }
        if ((s -= c) < lx) {
            return new double[]{X1 - R - s, Z0, 0, -1};
        }
        if ((s -= lx) < c) {
            return arco(X0 + R, Z0 + R, -Math.PI / 2 - s / R);
        }
        if ((s -= c) < lz) {
            return new double[]{X0, Z0 + R + s, -1, 0};
        }
        return arco(X0 + R, Z1 - R, Math.PI - (s - lz) / R);
    }

    private static double[] arco(double cx, double cz, double a) {
        return new double[]{cx + Math.cos(a) * R, cz + Math.sin(a) * R, Math.cos(a), Math.sin(a)};
    }

    /** En qué parte de la orilla queda lo más cercano a ese punto. */
    public static double donde(double x, double z) {
        double lx = X1 - X0 - 2 * R;
        double lz = Z1 - Z0 - 2 * R;
        double c = Math.PI * R / 2;
        Vec3 n = afuera(x, z);
        boolean esquina = n.x != 0 && n.z != 0;
        if (!esquina) {
            return n.z > 0 ? x - X0 - R : n.x > 0 ? lx + c + Z1 - R - z : n.z < 0 ? lx + 2 * c + lz + X1 - R - x : 2 * lx + 3 * c + lz + z - Z0 - R;
        }
        double a = Math.atan2(n.z, n.x);
        if (n.x > 0 && n.z > 0) {
            return lx + (Math.PI / 2 - a) * R;
        }
        if (n.x > 0) {
            return lx + c + lz - a * R;
        }
        if (n.z < 0) {
            return 2 * lx + 2 * c + lz + (-Math.PI / 2 - a) * R;
        }
        return 2 * lx + 3 * c + 2 * lz + (Math.PI - a) * R;
    }
}
