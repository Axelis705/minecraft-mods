package com.campanero.client;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Geo;
import com.axeliscore.anim.Pose;
import com.axeliscore.anim.client.GeoRenderer;
import com.campanero.Campanero;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Lo que cuelga de él se mueve con física: la capa es una tela (una red de puntos con peso) y las cadenas, los faldones, las mangas y el
 * badajo son péndulos. Así cada tajo, cada salto y cada parada los sacude distinto, sin animarlos.
 */
public final class Fisica {
    private static final Map<Campanero, Fisica> TODAS = new WeakHashMap<>();
    private static final int NX = 13, NY = 16;

    static Fisica de(Campanero j) {
        return TODAS.computeIfAbsent(j, k -> new Fisica());
    }

    // ------------------------------------------------------------------ péndulos

    /** hueso, largo (unidades del modelo), resorte que lo regresa, freno, cuánto le toca. */
    private record Colgado(String hueso, float largo, float resorte, float freno, float cuanto) {
    }

    private static final Colgado[] COLGADOS = {new Colgado("cadena_r", 17, 7, 0.985F, 1), new Colgado("cadena_l", 17, 7, 0.985F, 1), new Colgado("badajo", 17, 30, 0.975F, 0.6F),
            new Colgado("falda_f", 11, 90, 0.93F, 1), new Colgado("falda_f_low", 18, 46, 0.95F, 1), new Colgado("falda_b", 11, 90, 0.93F, 1), new Colgado("falda_b_low", 18, 42, 0.95F, 1),
            new Colgado("falda_r", 11, 110, 0.93F, 1), new Colgado("falda_r_low", 18, 52, 0.95F, 1), new Colgado("falda_l", 11, 110, 0.93F, 1), new Colgado("falda_l_low", 18, 52, 0.95F, 1),
            new Colgado("manga_r", 15, 44, 0.95F, 1), new Colgado("manga_l", 15, 44, 0.95F, 1)};
    private final Vector3f[] punta = new Vector3f[COLGADOS.length], vel = new Vector3f[COLGADOS.length];
    private double antes = -1, ox, oy, oz;
    private GeoRenderer.Frame frame;
    private Geo geoDe;

    /** (Cliente, cada cuadro) ajusta la pose: cada cosa colgada queda donde la dejó su propio peso. */
    public static void mover(Campanero j, AnimHost h, Pose pose, float pt) {
        de(j).colgar(j, h.geo(), pose, pt);
    }

    private static void base(Campanero j, float pt, PoseStack ps) {
        float yaw = Mth.rotLerp(pt, j.yBodyRotO, j.yBodyRot);
        ps.mulPose(new Quaternionf().rotationY((float) Math.toRadians(180F - yaw)));
        ps.scale(-1F, -1F, 1F);
        ps.scale(ModClient.ESCALA, ModClient.ESCALA, ModClient.ESCALA);
        ps.translate(0F, -1.501F, 0F);
    }

    private void colgar(Campanero j, Geo geo, Pose pose, float pt) {
        double ahora = j.level().getGameTime() + (double) pt;
        double x = Mth.lerp(pt, j.xo, j.getX()), y = Mth.lerp(pt, j.yo, j.getY()), z = Mth.lerp(pt, j.zo, j.getZ());
        boolean nuevo = antes < 0 || ahora - antes > 10 || ahora < antes || Math.abs(x - ox) + Math.abs(y - oy) + Math.abs(z - oz) > 3 || geo != geoDe;
        float dt = nuevo ? 0 : (float) ((ahora - antes) / 20);
        if (!nuevo && dt <= 0) {
            dt = 0;
        }
        if (geo != geoDe) {
            geoDe = geo;
            frame = new GeoRenderer.Frame(geo);
        }
        // las piernas empujan la tela
        int lr = geo.bone("leg_r"), ll = geo.bone("leg_l"), rr = geo.bone("leg_r_low"), rl = geo.bone("leg_l_low");
        float adelante = Math.min(pose.rot[lr * 3], pose.rot[ll * 3]), atras = Math.max(pose.rot[lr * 3] + pose.rot[rr * 3] * 0.55F, pose.rot[ll * 3] + pose.rot[rl * 3] * 0.55F);
        PoseStack ps = new PoseStack();
        base(j, pt, ps);
        GeoRenderer.compute(geo, pose, ps, frame);
        Vector3f corre = new Vector3f((float) (x - ox), (float) (y - oy), (float) (z - oz));
        for (int i = 0; i < COLGADOS.length; i++) {
            Colgado c = COLGADOS[i];
            int b = geo.bone(c.hueso);
            if (b < 0) {
                continue;
            }
            int pa = geo.bones[b].parent;
            Matrix4f mb = frame.mundo(b);
            Vector3f p = mb.transformPosition(new Vector3f());
            float largo = c.largo / 16F * ModClient.ESCALA;
            // hacia dónde colgaría con la pose de la animación
            Vector3f quiere = mb.transformDirection(new Vector3f(0, 1, 0)).normalize(largo).add(p);
            if (nuevo || punta[i] == null || !Float.isFinite(punta[i].x)) {
                punta[i] = new Vector3f(quiere);
                vel[i] = new Vector3f();
            } else if (dt > 0) {
                punta[i].sub(corre);                                          // el mundo no se mueve con él
                int n = Math.max(1, (int) Math.ceil(dt / 0.008F));
                float s = Math.min(dt, 0.12F) / n;
                for (int k = 0; k < n; k++) {
                    vel[i].add((quiere.x - punta[i].x) * c.resorte * s, (quiere.y - punta[i].y) * c.resorte * s - 16F * s, (quiere.z - punta[i].z) * c.resorte * s);
                    vel[i].mul((float) Math.pow(c.freno, s * 60));
                    if (vel[i].lengthSquared() > 1600) {
                        vel[i].normalize(40);
                    }
                    punta[i].add(vel[i].x * s, vel[i].y * s, vel[i].z * s);
                    Vector3f q = new Vector3f(punta[i]).sub(p);
                    if (q.lengthSquared() < 1.0E-6F) {
                        q.set(0, -1, 0);
                    }
                    Vector3f dir = new Vector3f(q).normalize();
                    punta[i].set(p).add(dir.x * largo, dir.y * largo, dir.z * largo);
                    float fuera = vel[i].dot(dir);
                    vel[i].sub(dir.x * fuera, dir.y * fuera, dir.z * fuera);
                }
            }
            // de vuelta a los giros del hueso (en el espacio de su padre)
            Matrix3f pm = new Matrix3f(frame.mundo(pa));
            Vector3f d = new Vector3f(punta[i]).sub(p);
            pm.invert().transform(d).normalize();
            float rx = (float) Math.asin(Mth.clamp(d.z, -1, 1)), rz = (float) Math.atan2(-d.x, d.y);
            int o = b * 3;
            float ax = rx - geo.bones[b].rx, az = rz - geo.bones[b].rz;
            switch (c.hueso) {
                case "falda_f" -> ax = Math.min(Math.min(ax, 0.06F), adelante * 0.82F);
                case "falda_f_low" -> ax = Mth.clamp(ax, -0.9F, 0.75F);
                case "falda_b" -> ax = Math.max(Math.max(ax, -0.04F), atras * 0.55F);
                case "falda_b_low" -> ax = Mth.clamp(ax, -0.6F, 1.0F);
                case "falda_r" -> az = Math.max(az, pose.rot[lr * 3 + 2] * 0.8F);
                case "falda_l" -> az = Math.min(az, pose.rot[ll * 3 + 2] * 0.8F);
                default -> {
                }
            }
            if (c.hueso.startsWith("falda")) {
                az = Mth.clamp(az, -0.7F, 0.7F);
            }
            float w = c.cuanto;
            pose.rot[o] += (Mth.clamp(ax, -2.2F, 2.2F) - pose.rot[o]) * w;
            pose.rot[o + 2] += (Mth.clamp(az, -1.6F, 1.6F) - pose.rot[o + 2]) * w;
        }
        antes = ahora;
        ox = x;
        oy = y;
        oz = z;
    }

    // ------------------------------------------------------------------ la capa

    private final float[] p = new float[NX * NY * 3], q = new float[NX * NY * 3], n = new float[NX * NY * 3];
    private float[] reposo;
    /** De cada esquina de la malla de la capa: su punto en la red, y su lugar en la textura. */
    private int[] esquina;
    private float[] uvs, dibujo;
    private double tAntes = -1, cx, cy, cz;
    private float sobra;

    private void leer(Malla m) {
        reposo = new float[NX * NY * 3];
        int caras = 0;
        for (byte f : m.banderas) {
            caras += (f & Malla.TELA) != 0 ? 1 : 0;
        }
        esquina = new int[caras * 4];
        uvs = new float[caras * 8];
        dibujo = new float[caras * 4 * 8];
        int k = 0;
        for (int i = 0; i < m.banderas.length; i++) {
            if ((m.banderas[i] & Malla.TELA) == 0) {
                continue;
            }
            for (int e = 0; e < 4; e++) {
                int v = m.cara[i * 4 + e];
                float x = m.pos[v * 3] * 16, y = 24 - m.pos[v * 3 + 1] * 16;
                float t = (57.5F - y) / 54.5F;
                int b = Mth.clamp(Math.round(t * (NY - 1)), 0, NY - 1), a = Mth.clamp(Math.round((x / (10.8F + 4.2F * t) + 1) * 0.5F * (NX - 1)), 0, NX - 1);
                int o = (b * NX + a);
                esquina[k * 4 + e] = o;
                for (int c = 0; c < 3; c++) {
                    reposo[o * 3 + c] = m.pos[v * 3 + c];
                }
                uvs[k * 8 + e * 2] = m.uv[i * 8 + e * 2];
                uvs[k * 8 + e * 2 + 1] = m.uv[i * 8 + e * 2 + 1];
            }
            k++;
        }
    }

    /** Mueve la capa y la dibuja. {@code m}: el hueso de la capa en la vista; {@code base}: la vista parada en los pies de él. */
    void capa(Campanero j, Malla malla, Matrix4f m, Matrix4f base, float pt, Malla.Luces l, MultiBufferSource buf, Geo geo, GeoRenderer.Frame f) {
        if (reposo == null) {
            leer(malla);
        }
        Matrix4f inv = new Matrix4f(base).invert(), w = new Matrix4f(inv).mul(m);
        double ahora = j.level().getGameTime() + (double) pt, x = Mth.lerp(pt, j.xo, j.getX()), y = Mth.lerp(pt, j.yo, j.getY()), z = Mth.lerp(pt, j.zo, j.getZ());
        boolean nuevo = tAntes < 0 || ahora - tAntes > 10 || ahora < tAntes || Math.abs(x - cx) + Math.abs(y - cy) + Math.abs(z - cz) > 3 || !Float.isFinite(p[p.length - 1]);
        Vector3f v = new Vector3f();
        if (nuevo) {
            for (int i = 0; i < NX * NY; i++) {
                w.transformPosition(v.set(reposo[i * 3], reposo[i * 3 + 1], reposo[i * 3 + 2]));
                p[i * 3] = q[i * 3] = v.x;
                p[i * 3 + 1] = q[i * 3 + 1] = v.y;
                p[i * 3 + 2] = q[i * 3 + 2] = v.z;
            }
            sobra = 0;
        } else {
            float dx = (float) (x - cx), dy = (float) (y - cy), dz = (float) (z - cz);
            for (int i = 0; i < NX * NY; i++) {
                p[i * 3] -= dx;
                q[i * 3] -= dx;
                p[i * 3 + 1] -= dy;
                q[i * 3 + 1] -= dy;
                p[i * 3 + 2] -= dz;
                q[i * 3 + 2] -= dz;
            }
            sobra = Math.min(0.12F, sobra + (float) ((ahora - tAntes) / 20));
            // el cuerpo, como cápsulas: la tela no lo atraviesa
            Matrix4f hips = new Matrix4f(inv).mul(f.mundo(geo.bone("hips"))), pecho = new Matrix4f(inv).mul(f.mundo(geo.bone("chest")));
            float[] cap = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0};
            poner(cap, 0, hips, 0, 26F / 16F, 0);
            poner(cap, 3, hips, 0, -2F / 16F, 0);
            poner(cap, 6, pecho, 0, 2F / 16F, 0);
            poner(cap, 9, pecho, 0, -11F / 16F, 1F / 16F);
            Vector3f atras = w.transformDirection(new Vector3f(0, 0, 1)).normalize();
            float e = ModClient.ESCALA / 16F;
            final float h = 1 / 90F;
            while (sobra >= h) {
                sobra -= h;
                paso(j, w, h, cap, e, atras, (float) ahora / 20F);
            }
        }
        tAntes = ahora;
        cx = x;
        cy = y;
        cz = z;
        pintar(base, l, buf);
    }

    private static void poner(float[] c, int o, Matrix4f m, float x, float y, float z) {
        Vector3f v = m.transformPosition(new Vector3f(x, y, z));
        c[o] = v.x;
        c[o + 1] = v.y;
        c[o + 2] = v.z;
    }

    private void paso(Campanero j, Matrix4f w, float h, float[] cap, float e, Vector3f atras, float t) {
        Vector3f v = new Vector3f();
        float vx = Mth.sin(t * 1.3F) * 1.6F + Mth.sin(t * 2.9F + 1) * 0.9F, vz = Mth.cos(t * 1.1F) * 1.5F;
        for (int b = 0; b < NY; b++) {
            for (int a = 0; a < NX; a++) {
                int i = (b * NX + a) * 3;
                if (b == 0) {
                    w.transformPosition(v.set(reposo[i], reposo[i + 1], reposo[i + 2]));
                    p[i] = q[i] = v.x;
                    p[i + 1] = q[i + 1] = v.y;
                    p[i + 2] = q[i + 2] = v.z;
                    continue;
                }
                float ola = Mth.sin(t * 2.1F + b * 0.55F + a * 0.35F);
                float fx = vx * 0.5F + atras.x * (1.2F + ola * 1.5F), fy = -15F, fz = vz * 0.5F + atras.z * (1.2F + ola * 1.5F);
                for (int c = 0; c < 3; c++) {
                    float u = p[i + c], d = (u - q[i + c]) * 0.984F;
                    d = Mth.clamp(d, -0.5F, 0.5F);
                    q[i + c] = u;
                    p[i + c] = u + d + (c == 0 ? fx : c == 1 ? fy : fz) * h * h;
                }
            }
        }
        // agachado o de cabeza, la espalda ya no es una pared: la tela solo cae
        float pared = 0.5F * Mth.clamp(1.25F - 1.6F * Math.abs(atras.y), 0, 1);
        for (int k = 0; k < 7; k++) {
            for (int b = 0; b < NY; b++) {
                for (int a = 0; a < NX; a++) {
                    int i = b * NX + a;
                    if (a + 1 < NX) {
                        unir(i, i + 1, 1);
                    }
                    if (b + 1 < NY) {
                        unir(i, i + NX, 1);
                        if (a + 1 < NX) {
                            unir(i, i + NX + 1, 0.5F);
                        }
                        if (a > 0) {
                            unir(i, i + NX - 1, 0.5F);
                        }
                    }
                    if (b + 2 < NY) {
                        unir(i, i + NX * 2, 0.25F);
                    }
                }
            }
            for (int i = NX; i < NX * NY; i++) {
                choca(i, cap, 0, 15.5F * e, 11.5F * e);
                choca(i, cap, 6, 9.5F * e, 11F * e);
                int o = i * 3;
                // siempre detrás de la espalda
                float d = (p[o] - cap[6]) * atras.x + (p[o + 1] - cap[7]) * atras.y + (p[o + 2] - cap[8]) * atras.z, falta = 2.5F * e - d;
                if (falta > 0 && pared > 0) {
                    p[o] += atras.x * falta * pared;
                    p[o + 1] += atras.y * falta * pared;
                    p[o + 2] += atras.z * falta * pared;
                }
                if (p[o + 1] < 0.04F) {
                    p[o + 1] = 0.04F;
                    q[o] += (p[o] - q[o]) * 0.3F;
                    q[o + 2] += (p[o + 2] - q[o + 2]) * 0.3F;
                }
            }
        }
    }

    private void unir(int a, int b, float w) {
        int i = a * 3, k = b * 3;
        float rx = reposo[i] - reposo[k], ry = reposo[i + 1] - reposo[k + 1], rz = reposo[i + 2] - reposo[k + 2];
        float largo = (float) Math.sqrt(rx * rx + ry * ry + rz * rz) * ModClient.ESCALA;
        float dx = p[k] - p[i], dy = p[k + 1] - p[i + 1], dz = p[k + 2] - p[i + 2], d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d < 1.0E-5F) {
            return;
        }
        float f = (d - largo) / d * w;
        boolean fa = a < NX, fb = b < NX;
        if (fa && fb) {
            return;
        }
        float wa = fa ? 0 : fb ? 1 : 0.5F, wb = fb ? 0 : fa ? 1 : 0.5F;
        p[i] += dx * f * wa;
        p[i + 1] += dy * f * wa;
        p[i + 2] += dz * f * wa;
        p[k] -= dx * f * wb;
        p[k + 1] -= dy * f * wb;
        p[k + 2] -= dz * f * wb;
    }

    private void choca(int i, float[] c, int o, float r0, float r1) {
        int k = i * 3;
        float ax = c[o + 3] - c[o], ay = c[o + 4] - c[o + 1], az = c[o + 5] - c[o + 2];
        float u = Mth.clamp(((p[k] - c[o]) * ax + (p[k + 1] - c[o + 1]) * ay + (p[k + 2] - c[o + 2]) * az) / (ax * ax + ay * ay + az * az + 1.0E-6F), 0, 1);
        float dx = p[k] - c[o] - ax * u, dy = p[k + 1] - c[o + 1] - ay * u, dz = p[k + 2] - c[o + 2] - az * u, d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz), r = r0 + (r1 - r0) * u;
        if (d < r && d > 1.0E-5F) {
            float f = (r - d) / d;
            p[k] += dx * f;
            p[k + 1] += dy * f;
            p[k + 2] += dz * f;
        }
    }

    private void pintar(Matrix4f base, Malla.Luces l, MultiBufferSource buf) {
        java.util.Arrays.fill(n, 0);
        for (int b = 0; b < NY; b++) {
            for (int a = 0; a < NX; a++) {
                int i = (b * NX + a) * 3, d = (b * NX + Math.min(NX - 1, a + 1)) * 3, s = (b * NX + Math.max(0, a - 1)) * 3, ab = (Math.min(NY - 1, b + 1) * NX + a) * 3, ar = (Math.max(0, b - 1) * NX + a) * 3;
                float ux = p[d] - p[s], uy = p[d + 1] - p[s + 1], uz = p[d + 2] - p[s + 2], wx = p[ab] - p[ar], wy = p[ab + 1] - p[ar + 1], wz = p[ab + 2] - p[ar + 2];
                float x = uy * wz - uz * wy, y = uz * wx - ux * wz, z = ux * wy - uy * wx, g = (float) Math.sqrt(x * x + y * y + z * z) + 1.0E-6F;
                n[i] = x / g;
                n[i + 1] = y / g;
                n[i + 2] = z / g;
            }
        }
        Vector3f v = new Vector3f();
        for (int c = 0; c < esquina.length; c++) {
            int o = esquina[c] * 3, k = c * 8;
            base.transformPosition(v.set(p[o], p[o + 1], p[o + 2]));
            dibujo[k] = v.x;
            dibujo[k + 1] = v.y;
            dibujo[k + 2] = v.z;
            dibujo[k + 3] = uvs[c * 2];
            dibujo[k + 4] = uvs[c * 2 + 1];
            base.transformDirection(v.set(n[o], n[o + 1], n[o + 2]));
            dibujo[k + 5] = v.x;
            dibujo[k + 6] = v.y;
            dibujo[k + 7] = v.z;
        }
        Malla.suelta(dibujo, esquina.length, l, buf);
    }
}
