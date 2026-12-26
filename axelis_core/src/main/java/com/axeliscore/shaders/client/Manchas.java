package com.axeliscore.shaders.client;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

/**
 * En qué partes del mapa de sombras se dibujaron criaturas. Antes de volver a dibujarlas basta con limpiar esos pedacitos: copiar el mapa
 * completo en cada cuadro pesa mucho en las computadoras modestas (en ultra son 4096 x 4096 puntos).
 */
final class Manchas {
    private final List<int[]> cajas = new ArrayList<>();
    private long area;

    void olvidar() {
        cajas.clear();
        area = 0;
    }

    /** Los rectángulos (x0, y0, x1, y1) que hay que limpiar, o null si son tantos que conviene copiar todo. */
    List<int[]> cajas(int lado) {
        return cajas.size() > 200 || area > (long) lado * lado / 2 ? null : cajas;
    }

    /** Aquí va a quedar la sombra de esa criatura. */
    void agregar(Matrix4f todo, Vec3 ancla, Entity e, int lado) {
        AABB b = e.getBoundingBox();
        double mas = Math.max(1.5, 0.8 * Math.max(b.getXsize(), b.getYsize()));        // alas, colas, armas: se salen de su caja
        int[] c = caja(todo, ancla, b.inflate(mas), lado);
        if (c != null) {
            cajas.add(c);
            area += (long) (c[2] - c[0]) * (c[3] - c[1]);
        }
    }

    /** El rectángulo del mapa donde cae una caja del mundo (null = queda fuera). */
    static int[] caja(Matrix4f todo, Vec3 ancla, AABB b, int lado) {
        float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
        Vector4f p = new Vector4f();
        for (int i = 0; i < 8; i++) {
            todo.transform(p.set((float) ((i & 1) == 0 ? b.minX - ancla.x : b.maxX - ancla.x), (float) ((i & 2) == 0 ? b.minY - ancla.y : b.maxY - ancla.y),
                    (float) ((i & 4) == 0 ? b.minZ - ancla.z : b.maxZ - ancla.z), 1));
            x0 = Math.min(x0, p.x);
            y0 = Math.min(y0, p.y);
            x1 = Math.max(x1, p.x);
            y1 = Math.max(y1, p.y);
        }
        float xCerca = x0 > 0 ? x0 : x1 < 0 ? -x1 : 0, xLejos = Math.max(Math.abs(x0), Math.abs(x1));
        float yCerca = y0 > 0 ? y0 : y1 < 0 ? -y1 : 0, yLejos = Math.max(Math.abs(y0), Math.abs(y1));
        int a = punto(encoge(x0, x0 < 0 ? yCerca : yLejos), lado) - 3, c = punto(encoge(x1, x1 > 0 ? yCerca : yLejos), lado) + 4;
        int d = punto(encoge(y0, y0 < 0 ? xCerca : xLejos), lado) - 3, e = punto(encoge(y1, y1 > 0 ? xCerca : xLejos), lado) + 4;
        a = Math.max(0, a);
        d = Math.max(0, d);
        c = Math.min(lado, c);
        e = Math.min(lado, e);
        return c <= a || e <= d ? null : new int[]{a, d, c, e};
    }

    /** Lo mismo que ax_sombra.vsh: el centro del mapa va más grande que las orillas. */
    private static float encoge(float v, float otro) {
        return v / ((float) Math.sqrt(v * v + otro * otro) * 0.88F + 0.12F);
    }

    private static int punto(float v, int lado) {
        return (int) Math.floor((v * 0.5F + 0.5F) * lado);
    }
}
