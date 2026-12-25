package com.endupdate.client;

import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.CoreEntityRenderer;
import com.axeliscore.plat.client.Draw;
import com.endupdate.EndUpdate;
import com.endupdate.dragon.Efecto;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Dibuja lo que sueltan los ataques del dragón (ver {@link Efecto}): cristales, rayo, fuego, ondas y la estrella. */
public class EfectoRenderer extends CoreEntityRenderer<Efecto, EfectoRenderer.Snap> {
    private static final ResourceLocation CRISTAL = tex("cristal"), RAYO = tex("rayo"), LLAMA = tex("llama"), BRILLO = tex("brillo"), ONDA = tex("onda");
    private static final int VIOLETA = 0xB26BFF, LILA = 0xE2C4FF, HIELO = 0x9FD8FF, ROSA = 0xFF7AC8;

    public static final class Snap {
        int tipo, dura, id;
        float a, b, edad;
        Vec3 hasta, cam, boca;
    }

    private static ResourceLocation tex(String n) {
        return Ids.rl(EndUpdate.MODID, "textures/efecto/" + n + ".png");
    }

    public EfectoRenderer(EntityRendererProvider.Context c) {
        super(c);
    }

    @Override
    protected Snap snap(Efecto e, float pt) {
        Snap s = new Snap();
        s.tipo = e.tipo();
        s.dura = e.dura();
        s.id = e.getId();
        s.a = e.a();
        s.b = e.b();
        s.edad = e.tickCount + pt;
        Vec3 yo = new Vec3(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()), Mth.lerp(pt, e.zo, e.getZ()));
        s.cam = Draw.camPos().subtract(yo);
        Vec3 h = e.hasta();
        s.hasta = (e.hastaAntes == null ? h : e.hastaAntes.lerp(h, 0.55 * pt)).subtract(yo);
        if (s.tipo == Efecto.RAYO || s.tipo == Efecto.LLAMA) {
            // sale de su boca de verdad, donde la tenga la animación en este cuadro
            var g = BarraDragon.actual(net.minecraft.client.Minecraft.getInstance());
            Vec3 b = g == null ? null : g.bocaCliente(pt);
            if (b != null && b.distanceToSqr(yo) < 100) {
                s.boca = b.subtract(yo);
                s.hasta = s.hasta.subtract(s.boca);
                s.cam = s.cam.subtract(s.boca);
            }
        }
        return s;
    }

    /** Un número de 0 a 1 que siempre sale igual para esta entidad. */
    private static float azar(int id, int k) {
        int n = id * 73856093 ^ k * 19349663;
        n = (n ^ n >>> 13) * 1274126177;
        return ((n ^ n >>> 16) & 0xFFFF) / 65535F;
    }

    private static float suave(float a, float b, float x) {
        float t = Mth.clamp((x - a) / (b - a), 0, 1);
        return t * t * (3 - 2 * t);
    }

    @Override
    protected void draw(Snap s, PoseStack ps, Draw d, int light) {
        if (s.boca != null) {
            ps.translate(s.boca.x, s.boca.y, s.boca.z);
        }
        switch (s.tipo) {
            case Efecto.AGUJA -> aguja(s, ps, d);
            case Efecto.ESPINA -> espina(s, ps, d);
            case Efecto.RAYO -> rayo(s, ps, d);
            case Efecto.LLAMA -> llama(s, ps, d);
            case Efecto.FUEGO -> fuego(s, ps, d);
            case Efecto.ONDA -> onda(s, ps, d);
            case Efecto.NOVA -> nova(s, ps, d);
            default -> estallido(s, ps, d);
        }
    }

    // ------------------------------------------------------------------ cristales

    /** Un cristal de seis lados, de pie en {@code pie} y apuntando a {@code eje}: cada cara con su propia luz. */
    private static void cristal(PoseStack ps, Draw d, Vec3 pie, Vec3 eje, double alto, double r, int color, float brilla, float giro) {
        Vec3 u = eje.normalize(), x = Math.abs(u.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0).cross(u).normalize(), z = u.cross(x).normalize();
        double[] hs = {0, 0.30, 0.74, 1}, rs = {0.62, 1, 0.80, 0};
        for (int capa = 0; capa < 2; capa++) {
            Pincel p = new Pincel(capa == 0 ? d.cutout(CRISTAL) : d.luz(CRISTAL), ps.last(), capa == 1);
            for (int i = 0; i < 6; i++) {
                double g0 = giro + i * Math.PI / 3, g1 = g0 + Math.PI / 3;
                float cara = 0.62F + 0.38F * (float) (0.5 + 0.5 * Math.sin(g0 * 1.0 + 0.8));
                Vec3 a = x.scale(Math.cos(g0)).add(z.scale(Math.sin(g0))), b = x.scale(Math.cos(g1)).add(z.scale(Math.sin(g1)));
                for (int k = 0; k < 3; k++) {
                    p.color(color, capa == 0 ? cara : brilla * cara);
                    Vec3 c0 = pie.add(u.scale(alto * hs[k])), c1 = pie.add(u.scale(alto * hs[k + 1]));
                    p.cuadro(c1.add(a.scale(r * rs[k + 1])), c1.add(b.scale(r * rs[k + 1])), c0.add(b.scale(r * rs[k])), c0.add(a.scale(r * rs[k])), (i & 1) * 0.5F,
                            1 - (float) hs[k + 1], (i & 1) * 0.5F + 0.5F, 1 - (float) hs[k]);
                }
            }
        }
    }

    private static void aguja(Snap s, PoseStack ps, Draw d) {
        float cae = s.a, k = s.edad / cae;
        Vec3 dir = new Vec3((azar(s.id, 1) - 0.5) * 0.5, 1, (azar(s.id, 2) - 0.5) * 0.5).normalize();
        double alto = s.b, r = 0.30 + alto * 0.052;
        if (k < 1) {
            // cae desde muy arriba, cada vez más rápido, con una estela
            double y = 46 * (1 - Math.pow(Math.max(0, (k - 0.35F) / 0.65F), 1.7));
            if (k < 0.35F) {
                return;
            }
            Vec3 punta = dir.scale(y);
            cristal(ps, d, punta.add(dir.scale(alto)), dir.scale(-1), alto, r, LILA, 0.55F, s.edad * 0.4F);
            Pincel p = new Pincel(d.luz(RAYO), ps.last(), true).color(VIOLETA, 0.55F);
            p.tira(punta.add(dir.scale(alto)), punta.add(dir.scale(alto + 11)), 0.9, 0.1, s.cam, 0, 1);
            return;
        }
        float queda = s.dura - s.edad, encoge = suave(0, 5, queda), hunde = 0.35F + 0.25F * azar(s.id, 5);
        float tiembla = s.edad - cae < 5 ? (float) Math.sin(s.edad * 5) * 0.05F * (5 - s.edad + cae) / 5F : 0;
        Vec3 e = new Vec3(dir.x + tiembla, dir.y, dir.z).normalize();
        cristal(ps, d, e.scale(alto * (1 - hunde * 0.6)), e.scale(-1), alto * encoge, r * encoge, LILA, 0.30F + 0.5F * (1 - suave(0, 12, s.edad - cae)), azar(s.id, 3) * 6);
        if (s.edad - cae < 8) {
            golpe(s, ps, d, s.edad - cae, 2.4F, VIOLETA);
        }
    }

    private static void espina(Snap s, PoseStack ps, Draw d) {
        float t = s.edad - s.a;
        if (t < 0) {
            // el piso se abre y brilla antes de que brote
            Pincel p = new Pincel(d.luz(BRILLO), ps.last(), true).color(HIELO, 0.5F * suave(s.a - 9, s.a, s.edad));
            plano(p, 1.3 * (0.6 + 0.4 * s.edad / s.a), 0.06, s.edad * 0.05);
            return;
        }
        float sale = 1 - (float) Math.pow(1 - Math.min(1, t / 3.2F), 3), k = sale * suave(0, 6, s.dura - s.edad);
        for (int i = 0; i < 4; i++) {
            double g = azar(s.id, i * 3) * Math.PI * 2, inc = i == 0 ? 0.10 : 0.42 + azar(s.id, i * 3 + 1) * 0.25, alto = s.b * (i == 0 ? 1 : 0.42 + 0.28 * azar(s.id, i * 3 + 2));
            Vec3 eje = new Vec3(Math.cos(g) * inc, 1, Math.sin(g) * inc).normalize(), pie = i == 0 ? Vec3.ZERO : new Vec3(Math.cos(g) * 0.35, 0, Math.sin(g) * 0.35);
            cristal(ps, d, pie.add(eje.scale(-0.4)), eje, (alto + 0.4) * k, (0.24 + alto * 0.085) * (0.5 + 0.5 * k), i % 2 == 0 ? 0xCFEBFF : LILA, 0.28F + 0.6F * (1 - suave(0, 9, t)), (float) g);
        }
        if (t < 8) {
            golpe(s, ps, d, t, 1.8F, HIELO);
        }
    }

    /** El destello del golpe: una marca que se abre en el piso. */
    private static void golpe(Snap s, PoseStack ps, Draw d, float t, float r, int color) {
        Pincel p = new Pincel(d.luz(BRILLO), ps.last(), true).color(color, 1.1F * (1 - t / 8F));
        plano(p, r * (0.6 + 0.8 * t / 8F), 0.08, 0);
    }

    private static void plano(Pincel p, double r, double y, double giro) {
        Vec3[] q = new Vec3[4];
        for (int i = 0; i < 4; i++) {
            double g = giro + Math.PI / 4 + i * Math.PI / 2;
            q[i] = new Vec3(Math.cos(g) * r * 1.414, y, Math.sin(g) * r * 1.414);
        }
        p.cuadro(q[0], q[1], q[2], q[3], 0, 0, 1, 1);
    }

    // ------------------------------------------------------------------ rayo y fuego

    private static void rayo(Snap s, PoseStack ps, Draw d) {
        Vec3 h = s.hasta;
        double largo = h.length();
        if (largo < 0.5) {
            return;
        }
        float avisa = s.a, cierra = suave(0, 6, s.dura - s.edad);
        Vec3 u = h.scale(1 / largo);
        if (s.edad < avisa) {
            // la mira: una línea delgada que se va encendiendo, y la bola que junta en la boca
            float k = s.edad / avisa;
            Pincel p = new Pincel(d.luz(RAYO), ps.last(), true).color(ROSA, 0.25F + 0.45F * k * (0.7F + 0.3F * (float) Math.sin(s.edad * 1.9F)));
            p.tira(Vec3.ZERO, h, 0.12 + 0.12 * k, 0.12 + 0.12 * k, s.cam, 0, (float) largo / 4);
            Pincel g = new Pincel(d.luz(BRILLO), ps.last(), true);
            for (int i = 0; i < 3; i++) {
                g.color(i == 0 ? LILA : VIOLETA, 0.5F + 0.5F * k).frente(Vec3.ZERO, (1.0 + i * 1.3) * (0.3 + 1.1 * k), s.edad * (0.2F + i * 0.13F), s.cam, 0, 0, 1, 1);
            }
            g.color(ROSA, 0.5F * k);
            ps.pushPose();
            ps.translate(h.x, h.y + 0.08, h.z);
            plano(new Pincel(d.luz(BRILLO), ps.last(), true).color(ROSA, 0.7F * k), 1.7, 0.02, s.edad * 0.1);
            ps.popPose();
            return;
        }
        float t = s.edad - avisa, abre = suave(0, 5, t) * cierra, late = 1 + 0.10F * (float) Math.sin(s.edad * 2.3F);
        Pincel p = new Pincel(d.luz(RAYO), ps.last(), true);
        double[][] capas = {{3.1, 0.34}, {1.75, 0.62}, {0.72, 1.35}};
        int[] colores = {VIOLETA, ROSA, 0xFFF4FF};
        for (int i = 0; i < 3; i++) {
            double w = capas[i][0] * abre * late;
            float corre = -s.edad * (0.22F + 0.09F * i);
            p.color(colores[i], (float) capas[i][1]);
            p.tira(Vec3.ZERO, h, w * 0.75, w, s.cam, corre, corre + (float) largo / (5 - i));
        }
        // dos hilos que se enroscan alrededor
        for (int j = 0; j < 2; j++) {
            Vec3 x = u.cross(new Vec3(0, 1, 0)).normalize(), y = u.cross(x), antes = null;
            p.color(LILA, 0.8F);
            int n = (int) Math.min(48, largo * 1.6);
            for (int i = 0; i <= n; i++) {
                double k = i / (double) n, g = k * largo * 0.9 - s.edad * 0.9 + j * Math.PI, r = (0.85 + 0.25 * Math.sin(k * 20 + s.edad)) * abre;
                Vec3 q = h.scale(k).add(x.scale(Math.cos(g) * r)).add(y.scale(Math.sin(g) * r));
                if (antes != null) {
                    p.tira(antes, q, 0.13 * abre, 0.13 * abre, s.cam, 0, 0.5F);
                }
                antes = q;
            }
        }
        Pincel g = new Pincel(d.luz(BRILLO), ps.last(), true);
        g.color(LILA, 1).frente(Vec3.ZERO, 3.2 * abre * late, s.edad * 0.4F, s.cam, 0, 0, 1, 1);
        g.color(VIOLETA, 1).frente(h, 5.4 * abre * late, -s.edad * 0.3F, s.cam, 0, 0, 1, 1);
        g.color(0xFFFFFF, 1).frente(h, 2.4 * abre, s.edad * 0.6F, s.cam, 0, 0, 1, 1);
    }

    /** El chorro de fuego: lenguas que salen de la boca, crecen y se deshacen. */
    private static void llama(Snap s, PoseStack ps, Draw d) {
        Vec3 h = s.hasta;
        double largo = h.length();
        float abre = suave(0, 6, s.edad) * suave(0, 5, s.dura - s.edad);
        Pincel p = new Pincel(d.luz(LLAMA), ps.last(), true);
        int n = 34;
        for (int i = 0; i < n; i++) {
            float k = ((i + azar(s.id, i)) / n + s.edad * 0.075F) % 1F;
            double sale = k * largo * abre, ancho = 0.5 + k * 2.6;
            float g = azar(s.id, i + 50) * 6.28F, lejos = k * 1.5F;
            Vec3 q = h.scale(sale / Math.max(0.01, largo)).add(Math.cos(g + s.edad * 0.1) * lejos * 0.6, Math.sin(g) * lejos * 0.45 + k * 0.6, Math.sin(g + s.edad * 0.1) * lejos * 0.6);
            int f = (int) (s.edad * 0.7F + i) & 3;
            p.color(k < 0.16F ? 0xF3C8FF : k < 0.42F ? 0xC665F2 : k < 0.7F ? 0x8A3BE0 : 0x4E22B0, (1 - k * k) * 0.62F);
            p.frente(q, ancho, g + s.edad * 0.12F * (i % 2 == 0 ? 1 : -1), s.cam, 0, f / 4F, 1, (f + 1) / 4F);
        }
        new Pincel(d.luz(BRILLO), ps.last(), true).color(VIOLETA, 0.9F).frente(Vec3.ZERO, 2.2 * abre, s.edad * 0.4F, s.cam, 0, 0, 1, 1);
    }

    private static void fuego(Snap s, PoseStack ps, Draw d) {
        float k = suave(0, 7, s.edad) * suave(0, 14, s.dura - s.edad), r = s.a;
        plano(new Pincel(d.luz(BRILLO), ps.last(), true).color(VIOLETA, 0.55F * k * (0.85F + 0.15F * (float) Math.sin(s.edad * 0.7F + s.id))), r * 1.25, 0.05, s.id);
        Pincel p = new Pincel(d.luz(LLAMA), ps.last(), true);
        int n = Math.round(5 + r * 3);
        for (int i = 0; i < n; i++) {
            double g = i * 2.4 + azar(s.id, i), lejos = r * Math.sqrt((i + 0.4) / n);
            int f = (int) (s.edad * 0.45F + azar(s.id, i + 20) * 4) & 3;
            float alto = (0.75F + 0.75F * azar(s.id, i + 40)) * (1.15F - 0.35F * (float) (lejos / r)) * k;
            p.color(i % 3 == 0 ? 0xF7D6FF : i % 3 == 1 ? 0xC98BFF : 0x8F5BFF, 0.9F);
            p.parado(new Vec3(Math.cos(g) * lejos, 0.02, Math.sin(g) * lejos), 0.85 * (0.6 + 0.4 * k), alto * 1.25, s.cam, 0, f / 4F, 1, (f + 1) / 4F);
        }
    }

    // ------------------------------------------------------------------ ondas y la estrella

    /** Una pared baja de luz que corre por el piso. */
    private static void onda(Snap s, PoseStack ps, Draw d) {
        double r = s.a * s.edad, alto = 1.25;
        float k = 1 - suave(s.b * 0.75F, s.b, (float) r);
        int n = (int) Mth.clamp(r * 5, 24, 120);
        Pincel p = new Pincel(d.luz(ONDA), ps.last(), true);
        for (int i = 0; i < n; i++) {
            double g0 = i * Math.PI * 2 / n, g1 = (i + 1) * Math.PI * 2 / n;
            Vec3 a = new Vec3(Math.cos(g0) * r, 0.03, Math.sin(g0) * r), b = new Vec3(Math.cos(g1) * r, 0.03, Math.sin(g1) * r), y = new Vec3(0, alto, 0);
            Vec3 ai = a.scale(Math.max(0, 1 - 2.6 / Math.max(2.6, r))).add(0, 0.03, 0), bi = b.scale(Math.max(0, 1 - 2.6 / Math.max(2.6, r))).add(0, 0.03, 0);
            float u = (i % 4) / 4F;
            p.color(LILA, 0.95F * k).cuadro(a.add(y), b.add(y), b, a, u, 0, u + 0.25F, 1);
            p.color(VIOLETA, 0.55F * k).cuadro(ai, bi, b, a, u, 0, u + 0.25F, 1);
        }
    }

    /** Una esfera de luz (de dos caras, con la fuerza en el color). */
    private static void esfera(Pincel p, double r, float giro, float arruga, float edad) {
        int n = 18, m = 10;
        for (int j = 0; j < m; j++) {
            double f0 = -Math.PI / 2 + j * Math.PI / m, f1 = f0 + Math.PI / m;
            for (int i = 0; i < n; i++) {
                double g0 = giro + i * Math.PI * 2 / n, g1 = g0 + Math.PI * 2 / n;
                p.cuadro(bola(r, g0, f1, arruga, edad), bola(r, g1, f1, arruga, edad), bola(r, g1, f0, arruga, edad), bola(r, g0, f0, arruga, edad), i % 6 / 6F, 1 - (j + 1F) / m, (i % 6 + 1) / 6F,
                        1 - j / (float) m);
            }
        }
    }

    private static Vec3 bola(double r, double g, double f, float arruga, float edad) {
        double q = r * (1 + arruga * (Math.sin(g * 3 + edad * 0.31) * Math.cos(f * 4 - edad * 0.23) + 0.5 * Math.sin(g * 5 - edad * 0.41 + f * 3)));
        return new Vec3(Math.cos(g) * Math.cos(f) * q, Math.sin(f) * q, Math.sin(g) * Math.cos(f) * q);
    }

    private static void nova(Snap s, PoseStack ps, Draw d) {
        float k = Mth.clamp(s.edad / s.dura, 0, 1), falta = s.dura - s.edad;
        // al final se encoge de golpe, justo antes de estallar
        double r = s.a * (0.12 + 0.88 * Math.pow(k, 0.8)) * (falta < 7 ? 0.25 + 0.75 * falta / 7 : 1) * (1 + 0.04 * Math.sin(s.edad * (0.5 + k * 1.4)));
        esfera(new Pincel(d.luz(ONDA), ps.last(), true).color(VIOLETA, 0.42F + 0.2F * k), r * 1.18, s.edad * 0.05F, 0.07F, s.edad);
        esfera(new Pincel(d.luz(CRISTAL), ps.last(), true).color(ROSA, 0.5F + 0.3F * k), r * 0.92, -s.edad * 0.08F, 0.05F, s.edad * 1.4F);
        esfera(new Pincel(d.luz(BRILLO), ps.last(), true).color(0xFFFFFF, 0.9F), r * 0.6, 0, 0.02F, s.edad);
        // tres anillos que giran cada uno por su lado
        Pincel p = new Pincel(d.luz(RAYO), ps.last(), true);
        for (int j = 0; j < 3; j++) {
            double inc = 0.5 + j * 1.05, w = s.edad * (0.06 + 0.03 * j) * (j % 2 == 0 ? 1 : -1), R = r * (1.55 + j * 0.28);
            p.color(j == 1 ? HIELO : LILA, 0.75F + 0.25F * k);
            Vec3 antes = null;
            for (int i = 0; i <= 40; i++) {
                double g = i * Math.PI / 20;
                Vec3 q = new Vec3(Math.cos(g) * R, Math.sin(g) * R * Math.sin(inc), Math.sin(g) * R * Math.cos(inc)).yRot((float) w);
                if (antes != null) {
                    p.tira(antes, q, 0.22 + 0.2 * k, 0.22 + 0.2 * k, s.cam, i * 0.1F, i * 0.1F + 0.1F);
                }
                antes = q;
            }
        }
        // rayos que se le van saliendo mientras más cerca está de estallar
        int n = 5 + (int) (k * 13);
        for (int i = 0; i < n; i++) {
            double g = azar(s.id, i) * 6.28 + s.edad * 0.02 * (i % 2 == 0 ? 1 : -1), f = (azar(s.id, i + 30) - 0.5) * 2.4, l = r * (1.6 + 2.6 * k * (0.6 + 0.4 * Math.sin(s.edad * 0.5 + i * 2)));
            Vec3 u = new Vec3(Math.cos(g) * Math.cos(f), Math.sin(f), Math.sin(g) * Math.cos(f));
            p.color(LILA, 0.55F * k).tira(u.scale(r * 0.7), u.scale(l), 0.75, 0.05, s.cam, 0, 1);
        }
        Pincel g = new Pincel(d.luz(BRILLO), ps.last(), true);
        g.color(VIOLETA, 0.8F).frente(Vec3.ZERO, r * (4.6 + 0.4 * Math.sin(s.edad * 0.8)), s.edad * 0.03F, s.cam, 0, 0, 1, 1);
        // la marca en el piso: hasta que no te cubras, ahí estás
        g.color(ROSA, 0.35F + 0.4F * k * (0.5F + 0.5F * (float) Math.sin(s.edad * (0.3F + k))));
        plano(g, 9 + 12 * k, -6.2, s.edad * 0.02);
    }

    private static void estallido(Snap s, PoseStack ps, Draw d) {
        float k = Mth.clamp(s.edad / s.dura, 0, 1), sale = 1 - (float) Math.pow(1 - k, 2.6), fuerza = (1 - k) * (1 - k);
        double r = s.a * sale;
        esfera(new Pincel(d.luz(ONDA), ps.last(), true).color(LILA, 0.85F * fuerza), r, s.edad * 0.02F, 0.03F, s.edad);
        esfera(new Pincel(d.luz(CRISTAL), ps.last(), true).color(VIOLETA, 0.6F * fuerza), r * 0.82, -s.edad * 0.03F, 0.05F, s.edad);
        esfera(new Pincel(d.luz(BRILLO), ps.last(), true).color(0xFFFFFF, 1.2F * Math.max(0, 1 - k * 2.2F)), s.a * 0.35 * Math.min(1, k * 5), 0, 0.02F, s.edad);
        Pincel p = new Pincel(d.luz(ONDA), ps.last(), true);
        int n = 96;
        for (int i = 0; i < n; i++) {
            double g0 = i * Math.PI * 2 / n, g1 = (i + 1) * Math.PI * 2 / n, y = -5.6;
            Vec3 a = new Vec3(Math.cos(g0) * r * 1.04, y, Math.sin(g0) * r * 1.04), b = new Vec3(Math.cos(g1) * r * 1.04, y, Math.sin(g1) * r * 1.04), h = new Vec3(0, 7 * (1 - k * 0.6), 0);
            p.color(LILA, fuerza).cuadro(a.add(h), b.add(h), b, a, (i % 4) / 4F, 0, (i % 4) / 4F + 0.25F, 1);
        }
    }
}
