package com.axelismon;

import net.minecraft.world.phys.Vec3;

/** Una zona cerrada vista desde arriba: un rectángulo con las esquinas redondeadas, desde el fondo del mundo hasta el cielo. */
public record Muro(int x0, int z0, int x1, int z1) {
    private static final double MARGEN = 0.45;

    private double radio() {
        return Math.min(24, Math.min(x1 - x0, z1 - z0) / 2.0);
    }

    /** Distancia a la orilla: negativa adentro. */
    public double distancia(double x, double z) {
        double r = radio();
        double qx = Math.abs(x - (x0 + x1) / 2.0) - (x1 - x0) / 2.0 + r;
        double qz = Math.abs(z - (z0 + z1) / 2.0) - (z1 - z0) / 2.0 + r;
        return Math.min(Math.max(qx, qz), 0) + Math.sqrt(Math.max(qx, 0) * Math.max(qx, 0) + Math.max(qz, 0) * Math.max(qz, 0)) - r;
    }

    /** Hacia dónde queda afuera, en ese punto. */
    public Vec3 afuera(double x, double z) {
        double r = radio();
        double dx = x - (x0 + x1) / 2.0;
        double dz = z - (z0 + z1) / 2.0;
        double qx = Math.abs(dx) - (x1 - x0) / 2.0 + r;
        double qz = Math.abs(dz) - (z1 - z0) / 2.0 + r;
        double sx = dx < 0 ? -1 : 1;
        double sz = dz < 0 ? -1 : 1;
        if (qx > 0 && qz > 0) {
            double l = Math.sqrt(qx * qx + qz * qz);
            return new Vec3(sx * qx / l, 0, sz * qz / l);
        }
        return qx > qz ? new Vec3(sx, 0, 0) : new Vec3(0, 0, sz);
    }

    /** Recorta un paso para que no entre: se resbala por la orilla, como en una pared. Si ya estaba adentro no lo toca (lo saca el servidor). */
    public Vec3 frenar(Vec3 pos, Vec3 paso) {
        if (paso.x == 0 && paso.z == 0 || distancia(pos.x, pos.z) < 0) {
            return paso;
        }
        // un paso muy largo se revisa por partes, para no saltarse una zona chica
        int partes = Math.max(1, (int) Math.ceil(paso.horizontalDistance() / 0.5));
        double x = pos.x;
        double z = pos.z;
        for (int i = 0; i < partes; i++) {
            x += paso.x / partes;
            z += paso.z / partes;
            double d = distancia(x, z) - MARGEN;
            if (d < 0) {
                Vec3 n = afuera(x, z);
                x -= n.x * d;
                z -= n.z * d;
            }
        }
        double nx = x - pos.x;
        double nz = z - pos.z;
        return Math.abs(nx - paso.x) < 1e-9 && Math.abs(nz - paso.z) < 1e-9 ? paso : new Vec3(nx, paso.y, nz);
    }
}
