package com.endupdate.client;

import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.CoreEntityRenderer;
import com.axeliscore.plat.client.Draw;
import com.endupdate.EndUpdate;
import com.endupdate.dragon.Efecto;
import com.endupdate.dragon.Guardian;
import com.endupdate.dragon.Variante;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Dibuja lo que sueltan los ataques del dragón (ver {@link Efecto}): cristales, rayo, fuego, ondas y la estrella. */
public class EfectoRenderer extends CoreEntityRenderer<Efecto, EfectoRenderer.Snap> {
    private static final ResourceLocation CRISTAL = tex("cristal"), RAYO = tex("rayo"), LLAMA = tex("llama"), BRILLO = tex("brillo"), ONDA = tex("onda");

    public static final class Snap {
        int tipo, dura, id;
        float a, b, edad;
        Variante v;
        Vec3 hasta, cam, boca, yo;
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
        s.v = e.variante();
        s.id = e.getId();
        s.a = e.a();
        s.b = e.b();
        s.edad = e.tickCount + pt;
        Vec3 yo = new Vec3(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()), Mth.lerp(pt, e.zo, e.getZ()));
        s.cam = Draw.camPos().subtract(yo);
        s.yo = yo;
        Vec3 h = e.hasta();
        s.hasta = (e.hastaAntes == null ? h : e.hastaAntes.lerp(h, 0.55 * pt)).subtract(yo);
        if (s.tipo == Efecto.RAYO && s.b != 3 || s.tipo == Efecto.LLAMA) {
            // sale de su boca de verdad, donde la tenga la animación en este cuadro
            var g = BarraDragon.actual(net.minecraft.client.Minecraft.getInstance());
            Vec3 b = g == null ? null : g.bocaCliente(pt);
            if (b != null && b.distanceToSqr(yo) < 100) {
                s.boca = b.subtract(yo);
                s.hasta = s.hasta.subtract(s.boca);
                s.cam = s.cam.subtract(s.boca);
            }
        }
        if (s.tipo == Efecto.CURA) {
            // el hilo llega hasta el corazón del dragón
            var g = BarraDragon.actual(net.minecraft.client.Minecraft.getInstance());
            Vec3 b = g == null ? null : g.cristalCliente(0, pt);
            if (b != null) {
                s.hasta = b.subtract(yo);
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
            case Efecto.PINCHO -> pincho(s, ps, d);
            case Efecto.GRIETA -> grieta(s, ps, d);
            case Efecto.CURA -> cura(s, ps, d);
            case Efecto.TAJO -> tajo(s, ps, d);
            case Efecto.LATIGO -> latigo(s, ps, d);
            case Efecto.CHOQUE -> choque(s, ps, d);
            case Efecto.MUERTE -> muerte(s, ps, d);
            case Efecto.RAYO -> rayo(s, ps, d);
            case Efecto.LLAMA -> llama(s, ps, d);
            case Efecto.FUEGO -> fuego(s, ps, d);
            case Efecto.ONDA -> onda(s, ps, d);
            case Efecto.NOVA -> nova(s, ps, d);
            case Efecto.COLUMNA -> columna(s, ps, d);
            case Efecto.CIELO -> cielo(s, ps, d);
            case Efecto.SUELO -> suelo(s, ps, d);
            case Efecto.HIELO -> hielo(s, ps, d);
            case Efecto.ESQUIRLAS -> esquirlas(s, ps, d);
            case Efecto.COPO -> copo(s, ps, d);
            default -> estallido(s, ps, d);
        }
    }

    // ------------------------------------------------------------------ cristales

    /** Un cristal de seis lados, de pie en {@code pie} y apuntando a {@code eje}: cada cara con su propia luz. */
    private static void cristal(PoseStack ps, Draw d, Vec3 pie, Vec3 eje, double alto, double r, int color, float brilla, float giro) {
        Vec3 u = eje.normalize(), x = Math.abs(u.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0).cross(u).normalize(), z = u.cross(x).normalize();
        double[] hs = {0, 0.30, 0.74, 1}, rs = {0.62, 1, 0.80, 0};
        for (int capa = 0; capa < (brilla < 0.04F ? 1 : 2); capa++) {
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
        float cae = s.a, sale = cae - Efecto.VUELO;
        // de dónde viene: el ala que lo lanzó
        Vec3 o = s.hasta.length() < 2 || s.hasta.length() > 220 ? new Vec3(4, 46, 3) : s.hasta, dir = o.normalize();
        double alto = s.b, r = 0.30 + alto * 0.052;
        if (s.edad < cae) {
            if (s.edad < sale) {
                // le crece en el ala, ya apuntando a donde va, y tiembla antes de salir
                float k = Mth.clamp(s.edad / Math.max(1, sale), 0, 1), crece = suave(0, 0.75F, k);
                Vec3 tiembla = new Vec3(Math.sin(s.edad * 2.7), Math.sin(s.edad * 3.3 + 1), Math.sin(s.edad * 2.1 + 2)).scale(0.12 * k * k);
                cristal(ps, d, o.add(dir.scale(alto * 0.5)).add(tiembla), dir.scale(-1), alto * crece, r * crece, s.v.claro, 0.35F + 0.75F * k, s.edad * 0.15F);
                new Pincel(d.luz(BRILLO), ps.last(), true).color(s.v.fuerte, 0.35F + 0.65F * k).frente(o, 1.4 + 3.4 * k, s.edad * 0.2F, s.cam, 0, 0, 1, 1);
                return;
            }
            // sale disparado: gira sobre sí mismo y deja una estela
            float k = Mth.clamp((s.edad - sale) / Efecto.VUELO, 0, 1);
            double va = Math.pow(k, 1.25);
            Vec3 punta = o.scale(1 - va), cola = punta.add(dir.scale(alto));
            cristal(ps, d, cola, dir.scale(-1), alto, r, s.v.claro, 0.75F, s.edad * 0.7F);
            double estela = Math.min(16, o.length() * va);
            Pincel p = new Pincel(d.luz(RAYO), ps.last(), true);
            p.color(s.v.fuerte, 0.85F).tira(cola, cola.add(dir.scale(estela)), 1.5, 0.15, s.cam, 0, 1);
            p.color(0xFFFFFF, 0.7F).tira(cola, cola.add(dir.scale(estela * 0.6)), 0.5, 0.05, s.cam, 0, 1);
            if (k < 0.25F) {
                new Pincel(d.luz(BRILLO), ps.last(), true).color(s.v.claro, 1 - k * 4).frente(o, 4 + 14 * k, 0, s.cam, 0, 0, 1, 1);
            }
            return;
        }
        // clavado: queda inclinado como llegó, pero nunca tan acostado que no se vea
        dir = new Vec3(dir.x, Math.max(dir.y, 0.62), dir.z).normalize();
        float queda = s.dura - s.edad, encoge = suave(0, 5, queda), hunde = 0.35F + 0.25F * azar(s.id, 5);
        float tiembla = s.edad - cae < 5 ? (float) Math.sin(s.edad * 5) * 0.05F * (5 - s.edad + cae) / 5F : 0;
        Vec3 e = new Vec3(dir.x + tiembla, dir.y, dir.z).normalize();
        cristal(ps, d, e.scale(alto * (1 - hunde * 0.6)), e.scale(-1), alto * encoge, r * encoge, s.v.claro, 0.30F + 0.5F * (1 - suave(0, 12, s.edad - cae)), azar(s.id, 3) * 6);
        if (s.edad - cae < 8) {
            golpe(s, ps, d, s.edad - cae, 2.4F, s.v.fuerte);
        }
    }

    /** Flota y gira; un hilo de luz verde va de él al corazón del dragón. */
    private static void cura(Snap s, PoseStack ps, Draw d) {
        float llega = suave(0, s.a, s.edad), k = llega * suave(0, 14, s.dura - s.edad), late = 0.5F + 0.5F * (float) Math.sin(s.edad * 0.25F + s.id);
        Vec3 c = s.hasta.scale(1 - llega).add(0, 1.9 + 0.22 * Math.sin(s.edad * 0.09F + s.id), 0), arriba = new Vec3(0.10, 1, 0.06).normalize();
        float gira = s.edad * 0.07F + s.id;
        cristal(ps, d, c.subtract(arriba.scale(0.62 * k)), arriba, 2.6 * k, 0.86 * k, s.v.claro, 0.50F + 0.35F * late, gira);
        cristal(ps, d, c.add(arriba.scale(0.62 * k)), arriba.scale(-1), 2.2 * k, 0.87 * k, s.v.claro, 0.50F + 0.35F * late, gira);
        Pincel anillo = new Pincel(d.luz(RAYO), ps.last(), true);
        for (int j = 0; j < 2; j++) {
            // dos aros finos que suben y bajan alrededor
            double alto = 0.9 * Math.sin(s.edad * 0.07 + j * Math.PI);
            Vec3 antes = null;
            for (int i = 0; i <= 24; i++) {
                double g = i * Math.PI / 12;
                Vec3 q = c.add(Math.cos(g) * 1.35 * k, alto, Math.sin(g) * 1.35 * k);
                if (antes != null) {
                    anillo.color(0x7CFFC0, 0.7F * k).tira(antes, q, 0.12, 0.12, s.cam, 0, 1);
                }
                antes = q;
            }
        }
        for (int i = 0; i < 5; i++) {
            double g = s.edad * 0.06 + i * Math.PI * 2 / 5, r = 1.75 + 0.2 * Math.sin(s.edad * 0.1 + i);
            Vec3 q = c.add(Math.cos(g) * r, 0.5 * Math.sin(g * 2 + i), Math.sin(g) * r);
            cristal(ps, d, q.add(0, -0.35, 0), new Vec3(Math.cos(g) * 0.4, 1, Math.sin(g) * 0.4), 0.8 * k, 0.17 * k, s.v.hielo, 0.8F, gira + i);
        }
        Pincel b = new Pincel(d.luz(BRILLO), ps.last(), true);
        b.color(0x4DFFA0, 0.55F * k * (0.7F + 0.3F * late)).frente(c, 7.5, s.edad * 0.03F, s.cam, 0, 0, 1, 1);
        b.color(s.v.claro, 0.6F * k).frente(c, 3.6, -s.edad * 0.05F, s.cam, 0, 0, 1, 1);
        double largo = s.hasta.subtract(c).length();
        if (s.edad > s.a && largo > 2 && largo < 160) {
            Pincel p = new Pincel(d.luz(RAYO), ps.last(), true);
            float corre = -s.edad * 0.16F;
            p.color(0x2EE08A, 0.55F * k).tira(c, s.hasta, 0.95, 0.55, s.cam, corre, corre + (float) largo / 6);
            p.color(0xD6FFE4, 0.85F * k).tira(c, s.hasta, 0.26, 0.18, s.cam, corre * 1.6F, corre * 1.6F + (float) largo / 5);
            for (int i = 0; i < 4; i++) {
                // las gotas de vida que le van llegando
                float u = (s.edad * 0.022F + i * 0.25F) % 1;
                b.color(0xA8FFD0, k * (float) Math.sin(u * Math.PI)).frente(c.lerp(s.hasta, u), 1.5, 0, s.cam, 0, 0, 1, 1);
            }
        }
    }

    /** El filo de luz de un golpe: tres garras, la mordida que se cierra o la cola que barre todo alrededor. */
    private static void tajo(Snap s, PoseStack ps, Draw d) {
        float t = s.edad - s.a;
        if (t < 0) {
            return;
        }
        int forma = Math.round(s.b), n = forma == 3 ? 40 : 18;
        // (el giro viene como si fuera un lugar: se le quita el de la entidad)
        double y = Math.toRadians(s.hasta.x + s.yo.x), dura = s.dura - s.a, va = Math.min(1, t / (dura * 0.55)), se = 1 - suave((float) (dura * 0.45), (float) dura, t);
        Pincel p = new Pincel(d.luz(RAYO), ps.last(), true);
        int filos = forma == 2 ? 2 : 3;
        for (int j = 0; j < filos; j++) {
            Vec3 antes = null;
            for (int i = 0; i <= n; i++) {
                double u = i / (double) n;
                if (u > va) {
                    break;
                }
                Vec3 q;
                if (forma == 3) {
                    double g = y + Math.PI + (u - 0.05) * Math.PI * 1.9, r = 10.5 + j * 1.3;
                    q = new Vec3(-Math.sin(g) * r, 0.7 + j * 0.55, Math.cos(g) * r);
                } else if (forma == 2) {
                    // arriba y abajo se cierran al frente
                    double g = y + (u - 0.5) * 1.15, r = 8.5 + 3.5 * Math.sin(u * Math.PI), abre = (j == 0 ? 1 : -1) * 2.6 * (1 - va * 0.85) * Math.sin(u * Math.PI);
                    q = new Vec3(-Math.sin(g) * r, 2.0 + abre, Math.cos(g) * r);
                } else {
                    double lado = forma == 0 ? 1 : -1, g = y + lado * (u - 0.5) * 1.9, r = 6.0 + j * 1.7 + 1.6 * Math.sin(u * Math.PI);
                    q = new Vec3(-Math.sin(g) * r, 3.9 - 3.4 * u + j * 0.25, Math.cos(g) * r);
                }
                if (antes != null) {
                    // delgado en las puntas, ancho en medio, y más vivo donde va el golpe
                    double w = Math.sin(Math.PI * Math.min(1, u / Math.max(0.05, va))) * (forma == 3 ? 1.5 : 1.15);
                    float a = (float) (se * (0.35 + 0.65 * u / Math.max(0.05, va)));
                    p.color(forma == 2 ? s.v.peligro : s.v.fuerte, 0.9F * a).tira(antes, q, w * 1.7, w * 1.7, s.cam, 0, 1);
                    p.color(0xFFFFFF, a).tira(antes, q, w * 0.45, w * 0.45, s.cam, 0, 1);
                }
                antes = q;
            }
        }
    }

    /** La cadena cae de golpe en línea recta: un destello dorado, el piso rajado al rojo y piedras que saltan. */
    private static void latigo(Snap s, PoseStack ps, Draw d) {
        float t = s.edad - s.a;
        if (t < 0) {
            return;
        }
        double y = Math.toRadians(s.hasta.x + s.yo.x);
        Vec3 u = new Vec3(-Math.sin(y), 0, Math.cos(y)), l = new Vec3(u.z, 0, -u.x);
        float pega = 1 - suave(1, 8, t), queda = 1 - suave(8, 26, t);
        Pincel p = new Pincel(d.luz(RAYO), ps.last(), true);
        // el golpe: una pared de luz que se cae
        Vec3 a = u.scale(4).add(0, 0.3, 0), b = u.scale(s.b).add(0, 0.3, 0), alto = new Vec3(0, 2.6 * pega, 0);
        p.color(0xFFA22E, 0.9F * pega).cuadro(a.add(alto), b.add(alto), b, a, 0, 0, 6, 1);
        p.color(0xFFF0C8, 0.8F * pega).tira(a, b, 1.6 * pega, 1.0 * pega, s.cam, 0, 5);
        // la raja: quebrada, con ramitas
        Vec3 antes = u.scale(4).add(0, 0.07, 0);
        int n = 14;
        for (int i = 1; i <= n; i++) {
            Vec3 q = u.scale(4 + (s.b - 4) * i / n).add(l.scale((azar(s.id, i) - 0.5) * 1.5)).add(0, 0.07, 0), w = l.scale(0.30 + 0.16 * azar(s.id, i + 40)), r = u.add(l.scale(azar(s.id, i + 20) < 0.5 ? 1.3 : -1.3)).scale(1.1 + azar(s.id, i + 60));
            p.color(0xFF7A1E, queda).cuadro(antes.subtract(w), antes.add(w), q.add(w), q.subtract(w), 0, 0, 1, 1);
            p.color(0xFFB04A, 0.7F * queda).cuadro(q.subtract(w.scale(0.6)), q.add(w.scale(0.6)), q.add(r).add(w.scale(0.1)), q.add(r).subtract(w.scale(0.1)), 0, 0, 1, 1);
            antes = q;
        }
        piedras(s, ps, d, t, 16, i -> u.scale(5 + (s.b - 6) * azar(s.id, i + 80)).add(l.scale((azar(s.id, i + 100) - 0.5) * 1.6)), 0x9A8F6E);
    }

    /** Un pisotón o una caída: anillo de polvo, rajas en estrella y piedras. */
    private static void choque(Snap s, PoseStack ps, Draw d) {
        float t = s.edad, k = Mth.clamp(t / 14F, 0, 1), se = 1 - suave(9, 22, t);
        double r = s.b * (1 - Math.pow(1 - k, 2.4));
        Pincel p = new Pincel(d.luz(ONDA), ps.last(), true);
        int n = 44;
        for (int i = 0; i < n; i++) {
            double g0 = i * Math.PI * 2 / n, g1 = (i + 1) * Math.PI * 2 / n, h0 = (1.3 + 0.9 * azar(s.id, i % n)) * (1 - k * 0.6), h1 = (1.3 + 0.9 * azar(s.id, (i + 1) % n)) * (1 - k * 0.6);
            Vec3 a = new Vec3(Math.cos(g0) * r, 0.05, Math.sin(g0) * r), b = new Vec3(Math.cos(g1) * r, 0.05, Math.sin(g1) * r);
            p.color(s.v.claro, 0.55F * se).cuadro(a.add(0, h0, 0), b.add(0, h1, 0), b, a, (i % 4) / 4F, 0, (i % 4 + 1) / 4F, 1);
        }
        Pincel q = new Pincel(d.luz(RAYO), ps.last(), true);
        for (int i = 0; i < 9; i++) {
            double g = i * 0.698 + azar(s.id, i) * 0.5;
            Vec3 antes = new Vec3(Math.cos(g) * 1.5, 0.06, Math.sin(g) * 1.5);
            for (int j = 1; j <= 4; j++) {
                g += (azar(s.id, i * 5 + j) - 0.5) * 0.45;
                double lejos = 1.5 + (s.b * 0.75 - 1.5) * j / 4.0 * Math.min(1, k * 1.8);
                Vec3 a = new Vec3(Math.cos(g) * lejos, 0.06, Math.sin(g) * lejos), w = new Vec3(-Math.sin(g), 0, Math.cos(g)).scale(0.42 * (1.15 - j * 0.24));
                q.color(j == 1 ? s.v.claro : s.v.fuerte, (1.0F - 0.17F * j) * se).cuadro(antes.subtract(w), antes.add(w), a.add(w.scale(0.7)), a.subtract(w.scale(0.7)), 0, 0, 1, 1);
                antes = a;
            }
        }
        piedras(s, ps, d, t, 26, i -> {
            double g = azar(s.id, i + 90) * 6.28, l = (0.25 + 0.6 * azar(s.id, i + 120)) * s.b * Math.min(1, 0.4 + t / 20);
            return new Vec3(Math.cos(g) * l, 0, Math.sin(g) * l);
        }, 0xB9B48A);
    }

    /** Su final: rayos de luz que se le escapan cada vez más, el piso que se raja, y al reventar una columna hasta el cielo, anillos y pedazos de cristal. */
    private static void muerte(Snap s, PoseStack ps, Draw d) {
        Vec3 c = new Vec3(0, 2.4, 0);
        Pincel b = new Pincel(d.luz(BRILLO), ps.last(), true), p = new Pincel(d.luz(RAYO), ps.last(), true);
        float t = s.edad - s.a;
        if (t < 0) {
            float k = Mth.clamp(s.edad / s.a, 0, 1), late = 0.75F + 0.25F * (float) Math.sin(s.edad * (0.4F + k));
            int n = 4 + (int) (Math.pow(k, 1.3) * 34);
            for (int i = 0; i < n; i++) {
                double g = azar(s.id, i) * 6.28 + s.edad * 0.012 * (i % 2 == 0 ? 1 : -1), f = azar(s.id, i + 50) * 1.9 - 0.35, l = (8 + 22 * azar(s.id, i + 100)) * (0.35 + 0.65 * k) * late;
                Vec3 u = new Vec3(Math.cos(g) * Math.cos(f), Math.sin(f), Math.sin(g) * Math.cos(f));
                float a = Math.min(1, 0.35F + k) * 0.60F;
                // en tramos cada vez más tenues: la punta se deshace en el aire
                for (int j = 0; j < 5; j++) {
                    double l0 = 1.2 + (l - 1.2) * j / 5, l1 = 1.2 + (l - 1.2) * (j + 1) / 5, w = 0.45 + (1.2 + 1.7 * k) * j / 5, w1 = 0.45 + (1.2 + 1.7 * k) * (j + 1) / 5;
                    p.color(i % 3 == 0 ? 0xFFFFFF : i % 3 == 1 ? s.v.claro : s.v.fuerte, a * (1 - j / 5F) * (1 - j / 5F)).tira(c.add(u.scale(l0)), c.add(u.scale(l1)), w, w1, s.cam, 0, 1);
                }
            }
            b.color(s.v.fuerte, 0.55F * k * late).frente(c, 9 + 16 * k, s.edad * 0.02F, s.cam, 0, 0, 1, 1);
            b.color(0xFFFFFF, 0.45F * k * k).frente(c, 2 + 8 * k * k, -s.edad * 0.03F, s.cam, 0, 0, 1, 1);
            rajas(s, p, 4 + 11 * k, 0.9F * k, 11);
            // motas que suben en espiral
            for (int i = 0; i < 26; i++) {
                float u = (s.edad * 0.013F + azar(s.id, i + 300)) % 1;
                double g = azar(s.id, i + 330) * 6.28 + u * 4, r = 6.5 * (1 - u * 0.75);
                b.color(i % 2 == 0 ? s.v.claro : s.v.hielo, k * (float) Math.sin(u * Math.PI)).frente(new Vec3(Math.cos(g) * r, u * 17, Math.sin(g) * r), 0.8 + 0.6 * azar(s.id, i + 360), 0, s.cam, 0, 0, 1, 1);
            }
            return;
        }
        float se = 1 - suave(14, 60, t), q = Mth.clamp(t / 30F, 0, 1);
        // la columna
        double abre = suave(0, 4, t) * (1 - 0.75 * suave(10, 60, t));
        p.color(s.v.fuerte, 0.42F * se).tira(new Vec3(0, -1, 0), new Vec3(0, 150, 0), 15 * abre, 9 * abre, s.cam, -s.edad * 0.08F, 9 - s.edad * 0.08F);
        p.color(s.v.claro, 0.38F * se).tira(new Vec3(0, -1, 0), new Vec3(0, 150, 0), 7 * abre, 4 * abre, s.cam, -s.edad * 0.13F, 12 - s.edad * 0.13F);
        p.color(0xFFFFFF, 0.30F * se).tira(new Vec3(0, -1, 0), new Vec3(0, 150, 0), 2.6 * abre, 1.4 * abre, s.cam, 0, 6);
        b.color(s.v.claro, 0.12F * (1 - suave(0, 16, t))).frente(c, 14 + 34 * q, 0, s.cam, 0, 0, 1, 1);
        b.color(s.v.fuerte, 0.28F * se).frente(c, 26 + 12 * q, s.edad * 0.01F, s.cam, 0, 0, 1, 1);
        // tres anillos que se van por el piso, uno tras otro
        Pincel o = new Pincel(d.luz(ONDA), ps.last(), true);
        for (int j = 0; j < 3; j++) {
            float u = Mth.clamp((t - j * 6) / 34F, 0, 1);
            if (u <= 0 || u >= 1) {
                continue;
            }
            double r = 46 * (1 - Math.pow(1 - u, 2)), alto = (5 - j) * (1 - u * 0.5);
            int n = 72;
            for (int i = 0; i < n; i++) {
                double g0 = i * Math.PI * 2 / n, g1 = (i + 1) * Math.PI * 2 / n;
                Vec3 a = new Vec3(Math.cos(g0) * r, 0.05, Math.sin(g0) * r), e = new Vec3(Math.cos(g1) * r, 0.05, Math.sin(g1) * r);
                o.color(j == 1 ? s.v.fuerte : s.v.claro, 0.32F * (1 - u)).cuadro(a.add(0, alto, 0), e.add(0, alto, 0), e, a, (i % 4) / 4F, 0, (i % 4 + 1) / 4F, 1);
            }
        }
        rajas(s, p, 15, se, 11);
        // lo que queda de él: cristales y placas que salen volando
        for (int i = 0; i < 54; i++) {
            double g = azar(s.id, i + 400) * 6.28, va = 0.25 + 0.75 * azar(s.id, i + 430), sube = 0.45 + 0.85 * azar(s.id, i + 460), h = 1.5 + sube * t - 0.028 * t * t, r = 0.16 + 0.34 * azar(s.id, i + 490);
            if (h < 0 || new Vec3(Math.cos(g) * (2 + va * t), h, Math.sin(g) * (2 + va * t)).distanceTo(s.cam) < 11) {
                continue;
            }
            Vec3 a = new Vec3(Math.cos(g) * (2 + va * t), h, Math.sin(g) * (2 + va * t)), eje = new Vec3(Math.sin(t * 0.31 + i), Math.cos(t * 0.23 + i * 2), Math.sin(t * 0.27 + i * 3));
            cristal(ps, d, a, eje, r * 3.4, r, i % 3 == 0 ? 0x3A2C55 : i % 3 == 1 ? s.v.claro : s.v.hielo, i % 3 == 0 ? 0 : 0.7F * se, i);
        }
    }

    /** Rajas en estrella que se abren desde el centro, a ras del piso. */
    private static void rajas(Snap s, Pincel p, double largo, float fuerza, int cuantas) {
        for (int i = 0; i < cuantas; i++) {
            double g = i * Math.PI * 2 / cuantas + azar(s.id, i + 520) * 0.5;
            Vec3 antes = new Vec3(Math.cos(g) * 1.2, 0.07, Math.sin(g) * 1.2);
            for (int j = 1; j <= 5; j++) {
                g += (azar(s.id, i * 5 + j + 540) - 0.5) * 0.45;
                double lejos = 1.2 + (largo - 1.2) * j / 5.0;
                Vec3 a = new Vec3(Math.cos(g) * lejos, 0.07, Math.sin(g) * lejos), w = new Vec3(-Math.sin(g), 0, Math.cos(g)).scale(0.5 * (1.12 - j * 0.2));
                p.color(j < 3 ? s.v.claro : s.v.fuerte, (1.05F - 0.15F * j) * fuerza).cuadro(antes.subtract(w), antes.add(w), a.add(w.scale(0.7)), a.subtract(w.scale(0.7)), 0, 0, 1, 1);
                antes = a;
            }
        }
    }

    /** Pedazos del piso que saltan, giran y vuelven a caer. */
    private static void piedras(Snap s, PoseStack ps, Draw d, float t, int n, java.util.function.IntFunction<Vec3> donde, int color) {
        for (int i = 0; i < n; i++) {
            double sube = 0.32 + 0.38 * azar(s.id, i + 150), h = sube * t - 0.036 * t * t, r = 0.10 + 0.20 * azar(s.id, i + 180);
            if (h < -0.1) {
                continue;
            }
            Vec3 q = donde.apply(i).add(0, h, 0), eje = new Vec3(Math.sin(t * 0.5 + i), Math.cos(t * 0.37 + i * 2), Math.sin(t * 0.43 + i * 3));
            cristal(ps, d, q, eje, r * 2.4, r, color, 0, i);
        }
    }

    private static void espina(Snap s, PoseStack ps, Draw d) {
        float t = s.edad - s.a;
        if (t < 0) {
            // el piso se abre y brilla antes de que brote
            Pincel p = new Pincel(d.luz(BRILLO), ps.last(), true).color(s.v.hielo, 0.5F * suave(s.a - 9, s.a, s.edad));
            plano(p, 1.3 * (0.6 + 0.4 * s.edad / s.a), 0.06, s.edad * 0.05);
            return;
        }
        float sale = 1 - (float) Math.pow(1 - Math.min(1, t / 3.2F), 3), k = sale * suave(0, 6, s.dura - s.edad);
        for (int i = 0; i < 4; i++) {
            double g = azar(s.id, i * 3) * Math.PI * 2, inc = i == 0 ? 0.10 : 0.42 + azar(s.id, i * 3 + 1) * 0.25, alto = s.b * (i == 0 ? 1 : 0.42 + 0.28 * azar(s.id, i * 3 + 2));
            Vec3 eje = new Vec3(Math.cos(g) * inc, 1, Math.sin(g) * inc).normalize(), pie = i == 0 ? Vec3.ZERO : new Vec3(Math.cos(g) * 0.35, 0, Math.sin(g) * 0.35);
            cristal(ps, d, pie.add(eje.scale(-0.4)), eje, (alto + 0.4) * k, (0.24 + alto * 0.085) * (0.5 + 0.5 * k), i % 2 == 0 ? s.v == Variante.NORMAL ? 0xCFEBFF : s.v.hielo : s.v.claro, 0.28F + 0.6F * (1 - suave(0, 9, t)), (float) g);
        }
        if (t < 8) {
            golpe(s, ps, d, t, 1.8F, s.v.hielo);
        }
    }

    /** Un cristal bajo que se queda en el piso. Son muchos a la vez: solo brilla al salir. */
    private static void pincho(Snap s, PoseStack ps, Draw d) {
        float t = s.edad - s.a;
        if (t < 0) {
            plano(new Pincel(d.luz(BRILLO), ps.last(), true).color(s.v.peligro, 0.6F * suave(0, s.a, s.edad)), 0.7 + 0.5 * s.edad / s.a, 0.06, s.edad * 0.05);
            return;
        }
        float k = (1 - (float) Math.pow(1 - Math.min(1, t / 3.2F), 3)) * suave(0, 6, s.dura - s.edad), brilla = 0.8F * (1 - suave(0, 14, t));
        for (int i = 0; i < 3; i++) {
            double g = azar(s.id, i * 3) * Math.PI * 2, inc = i == 0 ? 0.12 : 0.5 + azar(s.id, i * 3 + 1) * 0.3, alto = s.b * (i == 0 ? 1 : 0.45 + 0.25 * azar(s.id, i * 3 + 2));
            Vec3 eje = new Vec3(Math.cos(g) * inc, 1, Math.sin(g) * inc).normalize();
            cristal(ps, d, eje.scale(-0.35), eje, (alto + 0.35) * k, (0.20 + alto * 0.09) * (0.5 + 0.5 * k), i == 1 ? s.v.hielo : s.v.claro, brilla, (float) g);
        }
        plano(new Pincel(d.luz(BRILLO), ps.last(), true).color(s.v.peligro, 0.22F * k), 1.15, 0.05, s.id);
    }

    /** El piso abierto: rajas que arden desde el centro y llamas bajas, sin parar. */
    private static void grieta(Snap s, PoseStack ps, Draw d) {
        float k = suave(0, 18, s.edad) * suave(0, 14, s.dura - s.edad), late = 0.82F + 0.18F * (float) Math.sin(s.edad * 0.22F + s.id);
        double r = s.a;
        plano(new Pincel(d.luz(BRILLO), ps.last(), true).color(s.v.fuerte, 0.5F * k * late), r * 1.35, 0.045, s.id);
        Pincel p = new Pincel(d.luz(RAYO), ps.last(), true);
        for (int i = 0; i < 7; i++) {
            double g = i * 0.898 + azar(s.id, i) * 0.6, x = 0, z = 0, ancho = 0.42;
            for (int j = 0; j < 3; j++) {
                g += (azar(s.id, i * 5 + j + 30) - 0.5) * 1.3;
                double l = r * (0.28 + 0.16 * azar(s.id, i * 5 + j + 60)) * k, X = x + Math.cos(g) * l, Z = z + Math.sin(g) * l, w = ancho * 0.62;
                Vec3 n = new Vec3(-Math.sin(g), 0, Math.cos(g));
                p.color(j == 0 ? s.v.claro : s.v.fuerte, (1.0F - 0.22F * j) * late);
                p.cuadro(new Vec3(x, 0.055, z).subtract(n.scale(ancho / 2)), new Vec3(x, 0.055, z).add(n.scale(ancho / 2)), new Vec3(X, 0.055, Z).add(n.scale(w / 2)),
                        new Vec3(X, 0.055, Z).subtract(n.scale(w / 2)), 0, 0, 1, 1);
                x = X;
                z = Z;
                ancho = w;
            }
        }
        Pincel q = new Pincel(d.luz(LLAMA), ps.last(), true);
        for (int i = 0; i < 8; i++) {
            double g = i * 2.4 + azar(s.id, i), lejos = r * 0.8 * Math.sqrt((i + 0.4) / 8);
            int f = (int) (s.edad * 0.45F + azar(s.id, i + 20) * 4) & 3;
            float alto = (0.55F + 0.55F * azar(s.id, i + 40)) * k;
            q.color(fuego(s.v, i % 3 == 0 ? 0 : i % 3 == 1 ? 0.3F : 0.55F), 0.85F);
            q.parado(new Vec3(Math.cos(g) * lejos, 0.02, Math.sin(g) * lejos), 0.75 * (0.6 + 0.4 * k), alto * 1.25, s.cam, 0, f / 4F, 1, (f + 1) / 4F);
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
            Pincel p = new Pincel(d.luz(RAYO), ps.last(), true).color(s.v.peligro, 0.25F + 0.45F * k * (0.7F + 0.3F * (float) Math.sin(s.edad * 1.9F)));
            p.tira(Vec3.ZERO, h, 0.12 + 0.12 * k, 0.12 + 0.12 * k, s.cam, 0, (float) largo / 4);
            Pincel g = new Pincel(d.luz(BRILLO), ps.last(), true);
            for (int i = 0; i < (s.b == 1 ? 0 : 3); i++) {
                g.color(i == 0 ? s.v.claro : s.v.fuerte, 0.5F + 0.5F * k).frente(Vec3.ZERO, (1.0 + i * 1.3) * (0.3 + 1.1 * k), s.edad * (0.2F + i * 0.13F), s.cam, 0, 0, 1, 1);
            }
            g.color(s.v.peligro, 0.5F * k);
            ps.pushPose();
            ps.translate(h.x, h.y + 0.08, h.z);
            plano(new Pincel(d.luz(BRILLO), ps.last(), true).color(s.v.peligro, 0.7F * k), 1.7, 0.02, s.edad * 0.1);
            ps.popPose();
            return;
        }
        // el de un jugador es delgado: no le tapa la vista
        float t = s.edad - avisa, abre = suave(0, 5, t) * cierra * (s.b == 3 ? 0.26F : 1), late = 1 + 0.10F * (float) Math.sin(s.edad * 2.3F);
        Pincel p = new Pincel(d.luz(RAYO), ps.last(), true);
        double[][] capas = {{3.1, 0.30}, {1.75, 0.50}, {0.72, 0.72}};
        int[] colores = {s.v.fuerte, s.v.peligro, 0xFFF4FF};
        for (int i = 0; i < 3; i++) {
            double w = capas[i][0] * abre * late;
            float corre = -s.edad * (0.22F + 0.09F * i);
            p.color(colores[i], (float) capas[i][1]);
            p.tira(Vec3.ZERO, h, w * 0.75, w, s.cam, corre, corre + (float) largo / (5 - i));
        }
        // dos hilos que se enroscan alrededor
        for (int j = 0; j < 2; j++) {
            Vec3 x = u.cross(new Vec3(0, 1, 0)).normalize(), y = u.cross(x), antes = null;
            p.color(s.v.claro, 0.8F);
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
        if (s.b != 1) {
            g.color(s.v.claro, 0.5F).frente(Vec3.ZERO, 3.2 * abre * late, s.edad * 0.4F, s.cam, 0, 0, 1, 1);
        }
        g.color(s.v.fuerte, 0.7F).frente(h, 5.4 * abre * late, -s.edad * 0.3F, s.cam, 0, 0, 1, 1);
        g.color(0xFFFFFF, 0.4F).frente(h, 2.4 * abre, s.edad * 0.6F, s.cam, 0, 0, 1, 1);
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
            p.color(fuego(s.v, k), (1 - k * k) * 0.62F);
            p.frente(q, ancho, g + s.edad * 0.12F * (i % 2 == 0 ? 1 : -1), s.cam, 0, f / 4F, 1, (f + 1) / 4F);
        }
        new Pincel(d.luz(BRILLO), ps.last(), true).color(s.v.fuerte, 0.9F).frente(Vec3.ZERO, 2.2 * abre, s.edad * 0.4F, s.cam, 0, 0, 1, 1);
    }

    /** El color de su fuego: de casi blanco en la boca al oscuro en la punta (k de 0 a 1). */
    private static int fuego(Variante v, float k) {
        int claro = com.axeliscore.ui.Ui.mix(0xFF000000 | v.claro, 0xFFFFFFFF, 0.25F), fuerte = 0xFF000000 | v.fuerte, hondo = com.axeliscore.ui.Ui.mix(fuerte, 0xFF100018, 0.45F);
        return (k < 0.35F ? com.axeliscore.ui.Ui.mix(claro, fuerte, k / 0.35F) : com.axeliscore.ui.Ui.mix(fuerte, hondo, Math.min(1, (k - 0.35F) / 0.5F))) & 0xFFFFFF;
    }

    /** Lo propio de cada variante: un géiser de fuego, un pilar de hielo o un rayo que cae del cielo. */
    private static void columna(Snap s, PoseStack ps, Draw d) {
        float t = s.edad - s.a, k = Mth.clamp(s.edad / s.a, 0, 1);
        if (t < 0) {
            plano(new Pincel(d.luz(BRILLO), ps.last(), true).color(s.v.fuerte, 0.25F + 0.65F * k * k), 1.9 * (0.5 + 0.5 * k), 0.06, s.edad * 0.06);
            if (s.v == Variante.TORMENTA) {
                // un hilo que busca el piso
                new Pincel(d.luz(RAYO), ps.last(), true).color(s.v.claro, 0.30F * k).tira(new Vec3(0, s.b, 0), Vec3.ZERO, 0.08, 0.16, s.cam, 0, 6);
            }
            return;
        }
        float se = 1 - suave(4, 17, t);
        if (s.v == Variante.ESCARCHA) {
            float sale = 1 - (float) Math.pow(1 - Math.min(1, t / 3.6F), 3), q = sale * suave(0, 5, s.dura - s.edad);
            for (int i = 0; i < 6; i++) {
                double g = azar(s.id, i * 3) * 6.28, inc = i == 0 ? 0.06 : 0.34 + 0.3 * azar(s.id, i * 3 + 1), alto = s.b * (i == 0 ? 1.15 : 0.40 + 0.34 * azar(s.id, i * 3 + 2));
                Vec3 eje = new Vec3(Math.cos(g) * inc, 1, Math.sin(g) * inc).normalize(), pie = i == 0 ? Vec3.ZERO : new Vec3(Math.cos(g) * 0.5, 0, Math.sin(g) * 0.5);
                cristal(ps, d, pie.add(eje.scale(-0.4)), eje, (alto + 0.4) * q, (0.34 + alto * 0.10) * (0.5 + 0.5 * q), i % 2 == 0 ? s.v.claro : s.v.hielo, 0.22F + 0.6F * (1 - suave(0, 9, t)), (float) g);
            }
        } else if (s.v == Variante.TORMENTA) {
            Pincel p = new Pincel(d.luz(RAYO), ps.last(), true);
            int forma = (int) (s.edad / 2);
            for (int hilo = 0; hilo < 3; hilo++) {
                Vec3 antes = null;
                int n = 13;
                double x = 0, z = 0;
                for (int i = 0; i <= n; i++) {
                    double h = s.b * i / n, abre = Math.min(1, i / 3.0) * (hilo == 0 ? 1.1 : 2.4);
                    x += (azar(s.id + forma * 31, i * 7 + hilo * 50) - 0.5) * abre * 1.6;
                    z += (azar(s.id + forma * 31, i * 7 + hilo * 50 + 3) - 0.5) * abre * 1.6;
                    Vec3 a = new Vec3(x, h, z);
                    if (antes != null && (hilo == 0 || i > 3 + hilo * 2)) {
                        double w = (hilo == 0 ? 1.5 : 0.6) * se;
                        p.color(s.v.fuerte, 0.7F * se).tira(antes, a, w, w, s.cam, 0, 1);
                        p.color(0xFFFFFF, 1.1F * se).tira(antes, a, w * 0.32, w * 0.32, s.cam, 0, 1);
                    }
                    antes = a;
                }
            }
            new Pincel(d.luz(BRILLO), ps.last(), true).color(s.v.claro, se).frente(new Vec3(0, 0.6, 0), 5.5 * se, 0, s.cam, 0, 0, 1, 1);
        } else {
            Pincel p = new Pincel(d.luz(LLAMA), ps.last(), true);
            double sube = s.b * (1 - Math.pow(1 - Math.min(1, t / 6), 2));
            for (int i = 0; i < 22; i++) {
                float u = ((i + azar(s.id, i)) / 22 + s.edad * 0.09F) % 1F;
                double g = azar(s.id, i + 40) * 6.28 + s.edad * 0.2, r = 0.35 + 0.55 * u;
                int f = (int) (s.edad * 0.8F + i) & 3;
                p.color(fuego(s.v, u * 0.9F), (1 - u * u) * 0.75F * se);
                p.frente(new Vec3(Math.cos(g) * r * 0.6, u * sube, Math.sin(g) * r * 0.6), 1.3 + 1.6 * (1 - u), (float) g, s.cam, 0, f / 4F, 1, (f + 1) / 4F);
            }
            new Pincel(d.luz(RAYO), ps.last(), true).color(s.v.claro, 0.8F * se).tira(Vec3.ZERO, new Vec3(0, sube, 0), 1.3 * se, 0.3 * se, s.cam, -s.edad * 0.2F, 1 - s.edad * 0.2F);
        }
        if (t < 9) {
            golpe(s, ps, d, t, 2.4F, s.v.fuerte);
        }
    }

    // ------------------------------------------------------------------ el hielo (con las texturas de hielo del propio Minecraft)

    private static final ResourceLocation HIELO = Ids.rl("minecraft", "textures/block/ice.png"), FIRME = Ids.rl("minecraft", "textures/block/packed_ice.png");

    /** Un pico de hielo de cuatro caras, afilado y chueco. */
    private static void pico(Pincel p, Vec3 pie, Vec3 eje, double alto, double r, float giro, float luz) {
        Vec3 u = eje.normalize(), x = Math.abs(u.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0).cross(u).normalize(), z = u.cross(x).normalize(), punta = pie.add(u.scale(alto));
        for (int i = 0; i < 4; i++) {
            double g0 = giro + i * Math.PI / 2, g1 = g0 + Math.PI / 2;
            Vec3 a = pie.add(x.scale(Math.cos(g0) * r)).add(z.scale(Math.sin(g0) * r)), b = pie.add(x.scale(Math.cos(g1) * r)).add(z.scale(Math.sin(g1) * r));
            p.color(0xFFFFFF, luz * (i == 0 ? 1 : i == 2 ? 0.66F : 0.82F));
            p.cuadro(punta, punta, a, b, 0, 0, (float) Math.min(1, r * 2), (float) Math.min(1, alto));
        }
    }

    /** El piso congelado: una placa de hielo que se extiende desde el centro, y picos inclinados hacia donde corre la ola. */
    private static void suelo(Snap s, PoseStack ps, Draw d) {
        float t = s.edad - s.a;
        if (t < 0) {
            return;
        }
        float abre = suave(0, 5, t), queda = suave(0, 14, s.dura - s.edad), brillo = 1 - suave(0, 12, t);
        double r = s.b * (0.35 + 0.65 * abre), y = 0.03 + azar(s.id, 1) * 0.025;
        Pincel p = new Pincel(d.translucent(HIELO), ps.last(), false).color(0xEAF7FF, 1).alfa(0.92F * queda);
        int n = 10;
        Vec3 c = new Vec3(0, y, 0);
        Vec3[] q = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            double g = (i % n) * Math.PI * 2 / n, w = r * (0.82 + 0.34 * azar(s.id, 10 + i % n));
            q[i] = new Vec3(Math.cos(g) * w, y, Math.sin(g) * w);
        }
        for (int i = 0; i < n; i++) {
            p.losa(c, q[i + 1], q[i], q[i]);
        }
        // la escarcha de la orilla
        Pincel e = new Pincel(d.luz(RAYO), ps.last(), true).color(s.v.claro, (0.35F + 0.65F * brillo) * queda);
        for (int i = 0; i < n; i++) {
            e.tira(q[i].add(0, 0.02, 0), q[i + 1].add(0, 0.02, 0), 0.16 + 0.3 * brillo, 0.16 + 0.3 * brillo, s.cam, 0, 1);
        }
        double hacia = Math.toRadians(s.hasta.add(s.yo).x + 90);
        float sale = 1 - (float) Math.pow(1 - Math.min(1, t / 4F), 3);
        Pincel k = new Pincel(d.cutout(FIRME), ps.last(), false);
        for (int i = 0; i < 7; i++) {
            // más en los costados que en medio: por ahí se camina
            double lado = i % 2 == 0 ? 1 : -1, g = hacia + lado * (0.9 + 1.1 * azar(s.id, 30 + i)), w = s.b * (0.72 + 0.3 * azar(s.id, 40 + i)), alto = (0.45 + 0.95 * azar(s.id, 50 + i)) * sale * queda;
            Vec3 pie = new Vec3(Math.cos(g) * w, -0.12, Math.sin(g) * w), eje = new Vec3(Math.cos(hacia) * 0.75 + Math.cos(g) * 0.35, 1, Math.sin(hacia) * 0.75 + Math.sin(g) * 0.35);
            pico(k, pie, eje, alto + 0.12, 0.16 + alto * 0.17, i, 0.95F);
        }
        if (t < 8) {
            new Pincel(d.luz(BRILLO), ps.last(), true).color(s.v.claro, 0.8F * (1 - t / 8)).frente(new Vec3(0, 0.5, 0), 3.2 + t * 0.2, 0, s.cam, 0, 0, 1, 1);
        }
    }

    /** Una caja de hielo girada, contada desde los pies de lo que encierra. */
    private static void bloque(Pincel p, Vec3 c, double ax, double alto, double az, double giro, float luz) {
        double co = Math.cos(giro), se = Math.sin(giro);
        Vec3[] v = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? -ax : ax, z = (i & 2) == 0 ? -az : az;
            v[i] = c.add(x * co - z * se, (i & 4) == 0 ? 0 : alto, x * se + z * co);
        }
        float u = (float) Math.max(1, Math.round(ax * 2)), h = (float) Math.max(1, Math.round(alto));
        int[][] caras = {{4, 5, 1, 0}, {5, 7, 3, 1}, {7, 6, 2, 3}, {6, 4, 0, 2}};
        for (int i = 0; i < 4; i++) {
            p.color(0xFFFFFF, luz * (i % 2 == 0 ? 0.92F : 0.76F)).cuadro(v[caras[i][0]], v[caras[i][1]], v[caras[i][2]], v[caras[i][3]], 0, 0, u, h);
        }
        p.color(0xFFFFFF, luz).cuadro(v[4], v[6], v[7], v[5], 0, 0, u, u);
    }

    /** Atrapado: un bloque de hielo que crece de abajo hacia arriba, con picos en el pie; antes de reventar tiembla y se le ven las grietas. */
    private static void hielo(Snap s, PoseStack ps, Draw d) {
        float falta = s.dura - s.edad, sube = suave(0, 5, s.edad), brillo = 1 - suave(0, 10, s.edad), rompe = 1 - suave(0, 16, falta);
        double r = s.a * 0.5 + 0.20, alto = (s.b + 0.28) * sube, tiembla = rompe * 0.05 * Math.sin(s.edad * 5);
        double giro = (azar(s.id, 3) - 0.5) * 0.5;
        Vec3 c = new Vec3(tiembla, 0, -tiembla);
        Pincel k = new Pincel(d.cutout(FIRME), ps.last(), false);
        for (int i = 0; i < 8; i++) {
            double g = i * Math.PI / 4 + azar(s.id, 5 + i) * 0.5, h = (0.35 + 0.75 * azar(s.id, 15 + i)) * Math.min(1.5, s.b * 0.55) * sube;
            pico(k, c.add(Math.cos(g) * r * 1.02, -0.1, Math.sin(g) * r * 1.02), new Vec3(Math.cos(g) * 0.55, 1, Math.sin(g) * 0.55), h + 0.1, 0.13 + r * 0.22, i, 0.95F);
        }
        Pincel p = new Pincel(d.translucent(HIELO), ps.last(), false).alfa(0.66F);
        bloque(p, c, r, alto, r, giro, 1);
        p.alfa(0.42F);
        // dos pedazos chuecos: no es una caja perfecta
        bloque(p, c.add(r * 0.35, 0, r * 0.3), r * 0.86, alto * 0.62, r * 0.86, giro + 0.6, 0.95F);
        bloque(p, c.add(-r * 0.25, alto * 0.45, -r * 0.2), r * 0.8, alto * 0.66 * sube, r * 0.8, giro - 0.5, 1);
        Pincel g = new Pincel(d.luz(RAYO), ps.last(), true);
        if (rompe > 0) {
            for (int i = 0; i < 7; i++) {
                double a = i * 0.9 + azar(s.id, 60 + i), y0 = alto * azar(s.id, 70 + i);
                Vec3 antes = c.add(Math.cos(a) * r * 1.25, y0, Math.sin(a) * r * 1.25);
                for (int j = 1; j <= 3; j++) {
                    a += (azar(s.id, 80 + i * 3 + j) - 0.5) * 0.7;
                    y0 += (azar(s.id, 120 + i * 3 + j) - 0.4) * 0.6;
                    Vec3 q = c.add(Math.cos(a) * r * 1.25, Math.max(0.1, Math.min(alto, y0)), Math.sin(a) * r * 1.25);
                    g.color(0xFFFFFF, rompe).tira(antes, q, 0.07, 0.04, s.cam, 0, 1);
                    antes = q;
                }
            }
        }
        if (brillo > 0.02F) {
            new Pincel(d.luz(BRILLO), ps.last(), true).color(s.v.claro, brillo).frente(c.add(0, s.b * 0.5, 0), 2.4 + s.b, 0, s.cam, 0, 0, 1, 1);
        }
    }

    /** El bloque de hielo hecho pedazos, que salen volando y caen. */
    private static void esquirlas(Snap s, PoseStack ps, Draw d) {
        float t = s.edad, queda = 1 - suave(s.dura - 7, s.dura, t);
        Pincel k = new Pincel(d.cutout(FIRME), ps.last(), false);
        for (int i = 0; i < 18; i++) {
            double g = azar(s.id, i) * 6.28, v = 0.16 + 0.24 * azar(s.id, 20 + i), y0 = s.b * azar(s.id, 40 + i), y = y0 + (0.10 + 0.22 * azar(s.id, 60 + i)) * t - 0.024 * t * t, r = s.a * 0.4 + v * t;
            Vec3 q = new Vec3(Math.cos(g) * r, Math.max(0, y), Math.sin(g) * r), eje = new Vec3(Math.cos(g + t * 0.3), Math.sin(t * 0.45 + i) * 1.3, Math.sin(g + t * 0.3));
            pico(k, q, eje, (0.32 + 0.42 * azar(s.id, 80 + i)) * queda, 0.15 * queda, i, 1);
        }
        if (t < 6) {
            new Pincel(d.luz(BRILLO), ps.last(), true).color(s.v.claro, 1 - t / 6).frente(new Vec3(0, s.b * 0.5, 0), 2.5 + s.b + t * 0.4, 0, s.cam, 0, 0, 1, 1);
        }
    }

    /** Un copo de nieve enorme que se dibuja en el piso: seis brazos con sus ramas, de adentro hacia afuera. */
    private static void copo(Snap s, PoseStack ps, Draw d) {
        float crece = suave(0, s.a, s.edad), queda = suave(0, 24, s.dura - s.edad), late = 0.85F + 0.15F * (float) Math.sin(s.edad * 0.35);
        Pincel p = new Pincel(d.luz(RAYO), ps.last(), true);
        double largo = s.b, y = 0.10;
        for (int capa = 0; capa < 2; capa++) {
            double w = capa == 0 ? 0.95 : 0.34;
            p.color(capa == 0 ? s.v.fuerte : 0xF4FCFF, (capa == 0 ? 0.75F : 1F) * queda * late);
            for (int i = 0; i < 6; i++) {
                double g = i * Math.PI / 3 + azar(s.id, 0);
                Vec3 u = new Vec3(Math.cos(g), 0, Math.sin(g)), l = new Vec3(-u.z, 0, u.x);
                raya(p, u, y, 0, largo * crece, l, 0, 0, w);
                for (int j = 1; j <= 4; j++) {
                    double en = largo * (0.18 + 0.19 * j), sale = suave((float) (en / largo), (float) (en / largo) + 0.22F, crece), rama = largo * (0.30 - 0.05 * Math.abs(j - 2)) * sale;
                    for (int lado = -1; lado <= 1; lado += 2) {
                        raya(p, u, y, en, en + rama * 0.62, l, 0, lado * rama * 0.72, w * 0.72);
                    }
                }
            }
            for (int i = 0; i < 6; i++) {
                double g = i * Math.PI / 3 + azar(s.id, 0), h = g + Math.PI / 3, r = largo * 0.22 * crece;
                Vec3 a = new Vec3(Math.cos(g) * r, y, Math.sin(g) * r), b = new Vec3(Math.cos(h) * r, y, Math.sin(h) * r), m = b.subtract(a).normalize(), n = new Vec3(-m.z, 0, m.x).scale(w * 0.35);
                p.cuadro(a.subtract(n), a.add(n), b.add(n), b.subtract(n), 0, 0, 1, 1);
            }
        }
    }

    /** Una raya acostada en el piso, a lo largo de {@code u} y desviándose hacia {@code l}. */
    private static void raya(Pincel p, Vec3 u, double y, double de, double a, Vec3 l, double l0, double l1, double ancho) {
        Vec3 q = u.scale(de).add(l.scale(l0)).add(0, y, 0), z = u.scale(a).add(l.scale(l1)).add(0, y, 0), m = z.subtract(q);
        if (m.lengthSqr() < 1.0E-4) {
            return;
        }
        Vec3 n = new Vec3(-m.z, 0, m.x).normalize().scale(ancho / 2);
        p.cuadro(q.subtract(n), q.add(n), z.add(n.scale(0.5)), z.subtract(n.scale(0.5)), 0, 0, 1, 1);
    }

    private static void fuego(Snap s, PoseStack ps, Draw d) {
        float k = suave(0, 7, s.edad) * suave(0, 14, s.dura - s.edad), r = s.a;
        plano(new Pincel(d.luz(BRILLO), ps.last(), true).color(s.v.fuerte, 0.55F * k * (0.85F + 0.15F * (float) Math.sin(s.edad * 0.7F + s.id))), r * 1.25, 0.05, s.id);
        Pincel p = new Pincel(d.luz(LLAMA), ps.last(), true);
        int n = Math.round(5 + r * 3);
        for (int i = 0; i < n; i++) {
            double g = i * 2.4 + azar(s.id, i), lejos = r * Math.sqrt((i + 0.4) / n);
            int f = (int) (s.edad * 0.45F + azar(s.id, i + 20) * 4) & 3;
            float alto = (0.75F + 0.75F * azar(s.id, i + 40)) * (1.15F - 0.35F * (float) (lejos / r)) * k;
            p.color(fuego(s.v, i % 3 == 0 ? 0 : i % 3 == 1 ? 0.3F : 0.55F), 0.9F);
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
            p.color(s.v.claro, 0.95F * k).cuadro(a.add(y), b.add(y), b, a, u, 0, u + 0.25F, 1);
            p.color(s.v.fuerte, 0.55F * k).cuadro(ai, bi, b, a, u, 0, u + 0.25F, 1);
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

    // ------------------------------------------------------------------ el portal del cielo

    /** El cielo del End de Minecraft: los pedazos que se rompen son de él. */
    private static final ResourceLocation CIELO = Ids.rl("minecraft", "textures/environment/end_sky.png");
    /** El cielo se raja como un vidrio: tantos gajos, y tantos aros en cada uno. */
    private static final int GAJOS = 18, AROS = 4;
    private static final double GRANDE = 19;

    /** Una esquina de los pedazos, contada desde el centro del portal. */
    private static Vec3 esquina(Snap s, Vec3 x, Vec3 y, int gajo, int aro, double abre) {
        if (aro == 0) {
            return Vec3.ZERO;
        }
        int g = Math.floorMod(gajo, GAJOS);
        double w = (g + (azar(s.id, g * 5 + aro * 97) - 0.5) * 0.85) * Math.PI * 2 / GAJOS, borde = 1 + ((g & 1) * 2 - 1) * 0.10 + (azar(s.id, g + 300) - 0.5) * 0.22;
        double r = GRANDE * borde * new double[] {0, 0.26, 0.55, 0.80, 1}[aro] * (aro < AROS ? 0.74 + 0.52 * azar(s.id, g * 7 + aro * 31) : 1) * abre;
        return x.scale(Math.cos(w) * r).add(y.scale(Math.sin(w) * r * 1.16));
    }

    /**
     * La entrada del dragón. El cielo del End se raja como un vidrio, con rayos que caen a las torres; se hace pedazos (pedazos de verdad, que
     * salen volando y caen), y atrás queda un túnel con fondo por donde se ve venir. Al final se cierra de golpe. Todo está en su lugar del mundo:
     * no es un dibujo que voltea a ver a la cámara.
     */
    private static void cielo(Snap s, PoseStack ps, Draw d) {
        float t = s.edad, rompe = Guardian.T_ROMPE, late = 0.90F + 0.10F * (float) Math.sin(t * 0.9) * (float) Math.sin(t * 0.37);
        Vec3 n = Guardian.frenteDelPortal(s.b), x = new Vec3(0, 1, 0).cross(n).normalize(), y = n.cross(x), piso = Guardian.portal(s.b).scale(-1);
        float cierra = 1 - suave(Guardian.T_CAIDA + 8, Guardian.T_CAIDA + 34, t), abre = t < rompe ? 0 : (float) (cierra * (1 + 0.10 * Math.exp(-(t - rompe) * 0.25) * Math.sin((t - rompe) * 0.8)));
        Vec3[][] e = new Vec3[AROS + 1][GAJOS + 1];
        for (int a = 0; a <= AROS; a++) {
            for (int g = 0; g <= GAJOS; g++) {
                e[a][g] = esquina(s, x, y, g, a, t < rompe ? 1 : Math.max(0.001, abre));
            }
        }
        if (t < rompe) {
            rajaduras(s, ps, d, e, n, t / rompe);
        } else if (abre > 0.01F) {
            tunel(s, ps, d, e, n, x, y, t, abre, cierra, late);
        }
        if (t >= rompe) {
            pedazos(s, ps, d, x, y, n, t - rompe);
        }
        // la tormenta que gira alrededor
        float nube = suave(4, rompe, t) * cierra;
        Pincel g = new Pincel(d.luz(BRILLO), ps.last(), true);
        for (int i = 0; i < 30; i++) {
            double w = i * 2.4 + t * (0.016 + 0.012 * azar(s.id, i + 700)), r = GRANDE * (0.95 + 0.62 * azar(s.id, i + 730)) * (t < rompe ? 1.25 - 0.25 * t / rompe : 1);
            g.color(i % 3 == 0 ? s.v.peligro : s.v.fuerte, 0.19F * nube * (0.7F + 0.3F * (float) Math.sin(t * 0.2 + i)));
            g.frente(x.scale(Math.cos(w) * r).add(y.scale(Math.sin(w) * r * 1.16)).add(n.scale(-3)), 15 + 9 * azar(s.id, i + 760), (float) w, s.cam, 0, 0, 1, 1);
            g.frente(x.scale(Math.cos(w) * r).add(y.scale(Math.sin(w) * r * 1.16)).add(n.scale(-3)), 17 + 9 * azar(s.id, i + 760), (float) w + 0.785F, s.cam, 0, 0, 1, 1);
        }
        // la luz que baja hasta la arena
        float baja = (t < rompe ? 0.25F * suave(20, rompe, t) : (0.75F + 0.6F * (float) Math.exp(-(t - rompe) * 0.10)) * cierra) * late;
        Pincel p = new Pincel(d.luz(RAYO), ps.last(), true);
        for (int i = 0; i < 9; i++) {
            double w = i * Math.PI * 2 / 9 + 0.3, vive = 0.55 + 0.45 * Math.sin(t * (0.07 + 0.05 * azar(s.id, i + 800)) + i * 2.1);
            Vec3 o = x.scale(Math.cos(w) * GRANDE * 0.45).add(y.scale(Math.sin(w) * GRANDE * 0.5)), q = piso.add(x.scale(Math.cos(w) * 15)).add(piso.multiply(1, 0, 1).normalize().scale(Math.sin(w) * 15));
            Vec3[] c = new Vec3[9];
            for (int k = 0; k < 9; k++) {
                c[k] = o.lerp(q, k / 8.0);
            }
            p.cinta(c, s.cam, false, i % 2 == 0 ? s.v.claro : s.v.fuerte, u -> 5 + 9 * u, u -> 0.27 * baja * vive * (1 - 0.8 * u));
        }
        // rayos del borde a las torres: caen sobre ellas (hay una cada 36 grados, a 42 del centro)
        int cuantos = 0;
        for (int cae : Guardian.T_TRUENOS) {
            float u = t - cae;
            if (u >= 0 && u < 9) {
                // solo a las torres del lado del portal: los que iban a las de atrás le pasaban a la cámara por encima
                int cual = (int) (azar(s.id, cae) * 5.99);
                double w = s.b + Math.PI + (cual - 2.5) * Math.PI / 5;
                Vec3 de = t < rompe ? e[2 + (cae & 1)][cae % GAJOS] : e[AROS][cae % GAJOS], hasta = piso.add(Math.cos(w) * 42, 16, Math.sin(w) * 42);
                trueno(p, s, de, hasta, cae * 17 + (int) (u / 2), (1 - u / 9) * (u < 2 || (int) u % 3 != 0 ? 1 : 0.45F));
                cuantos++;
            }
        }
        float golpe = t < rompe ? 0 : (float) Math.exp(-(t - rompe) * 0.22), pega = Math.max(golpe, cuantos > 0 ? 0.25F : 0);
        if (pega > 0.05F) {
            Pincel b = new Pincel(d.luz(BRILLO), ps.last(), true);
            for (int i = 0; i < 6; i++) {
                double w = i * Math.PI / 3;
                b.color(s.v.claro, 0.55F * pega).frente(x.scale(Math.cos(w) * 9).add(y.scale(Math.sin(w) * 10)).add(n.scale(2)), 30, i, s.cam, 0, 0, 1, 1);
            }
        }
        if (t >= rompe && t < rompe + 16) {
            // la onda del golpe, en el plano del cielo
            double r = GRANDE * (1 + 2.4 * suave(0, 16, t - rompe));
            aro(new Pincel(d.luz(RAYO), ps.last(), true), s.v.claro, 1 - (t - rompe) / 16, x, y, n.scale(1), r, 5.5 * (1 - (t - rompe) / 20), s.cam);
        }
        float junta = suave(Guardian.T_CAIDA + 26, Guardian.T_CAIDA + 34, t) * (1 - suave(Guardian.T_CAIDA + 34, Guardian.T_CAIDA + 42, t));
        if (junta > 0.02F) {
            new Pincel(d.luz(BRILLO), ps.last(), true).color(0xFFFFFF, junta).frente(Vec3.ZERO, 34 * junta, t * 0.1F, s.cam, 0, 0, 1, 1);
        }
    }

    private static void aro(Pincel p, int rgb, float f, Vec3 x, Vec3 y, Vec3 c, double r, double ancho, Vec3 cam) {
        Vec3[] q = new Vec3[49];
        for (int i = 0; i <= 48; i++) {
            double w = i * Math.PI / 24;
            q[i] = c.add(x.scale(Math.cos(w) * r)).add(y.scale(Math.sin(w) * r * 1.1));
        }
        p.cinta(q, cam, true, rgb, u -> ancho, u -> f);
    }

    /** Un rayo quebrado, con dos ramas. */
    private static void trueno(Pincel p, Snap s, Vec3 a, Vec3 b, int forma, float f) {
        int n = 22;
        double largo = a.distanceTo(b);
        Vec3 u = b.subtract(a).normalize(), l = Math.abs(u.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0).cross(u).normalize(), m = u.cross(l);
        Vec3[] q = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            // quiebres grandes y, encima, chicos
            double k = i / (double) n, abre = largo * 0.05 * Math.sin(k * Math.PI), h = k * 5, c = h - Math.floor(h);
            int g = (int) h;
            double x1 = Mth.lerp(c, azar(s.id + forma, g + 80), azar(s.id + forma, g + 81)) - 0.5, y1 = Mth.lerp(c, azar(s.id + forma, g + 90), azar(s.id + forma, g + 91)) - 0.5;
            q[i] = a.lerp(b, k).add(l.scale((x1 * 2.6 + (azar(s.id + forma, i) - 0.5) * 1.1) * abre)).add(m.scale((y1 * 2.6 + (azar(s.id + forma, i + 50) - 0.5) * 1.1) * abre));
        }
        rayo(p, s, q, 1.7, f);
        for (int de : new int[] {5, 9, 14}) {
            // las ramas, que se adelgazan hasta acabarse
            Vec3[] r = new Vec3[8];
            r[0] = q[de];
            double lado = azar(s.id + forma, de + 30) - 0.5, otro = azar(s.id + forma, de + 40) - 0.5;
            for (int j = 1; j < 8; j++) {
                r[j] = r[j - 1].add(u.scale(largo * 0.032)).add(l.scale((lado * 1.5 + azar(s.id + forma, de * 9 + j) - 0.5) * largo * 0.045)).add(m.scale((otro * 1.5 + azar(s.id + forma, de * 11 + j) - 0.5) * largo * 0.045));
            }
            rayo(p, s, r, 0.85, f * 0.8F);
        }
    }

    private static void rayo(Pincel p, Snap s, Vec3[] q, double w, float f) {
        p.cinta(q, s.cam, false, s.v.fuerte, k -> w * 2.6 * (1 - 0.6 * k), k -> 0.75 * f * (1 - 0.4 * k));
        p.cinta(q, s.cam, false, 0xFFFFFF, k -> w * 0.75 * (1 - 0.65 * k), k -> 1.1 * f * (1 - 0.3 * k));
    }

    /** Antes de romperse: las rajaduras corren desde el centro, y la luz de atrás empuja por ellas. */
    private static void rajaduras(Snap s, PoseStack ps, Draw d, Vec3[][] e, Vec3 n, float k) {
        Pincel p = new Pincel(d.luz(RAYO), ps.last(), true);
        float tiembla = k * k * 0.22F, fuerza = 0.55F + 0.45F * k;
        for (int g = 0; g < GAJOS; g++) {
            // cada raja sale a su tiempo; las de los aros, cuando ya llegaron las que las cruzan
            float nace = 0.42F * azar(s.id, g + 400);
            for (int a = 0; a < AROS; a++) {
                float corre = Mth.clamp((k - nace - a * 0.13F) / 0.13F, 0, 1);
                if (corre > 0) {
                    Vec3 q0 = e[a][g], q1 = q0.lerp(e[a + 1][g], corre), z = n.scale(Math.sin(s.edad * 2.3 + g) * tiembla);
                    raja(p, s, q0.add(z), q1.add(z), (a == 0 ? 0.26 : 0.62 - a * 0.10) * (0.5 + 1.3 * k), a == 0 ? fuerza * 0.7F : fuerza);
                }
                float cruza = Mth.clamp((k - nace - a * 0.13F - 0.13F) / 0.14F, 0, 1);
                if (a > 0 && cruza > 0 && azar(s.id, g * 3 + a + 450) > 0.24F) {
                    raja(p, s, e[a][g], e[a][g].lerp(e[a][g + 1], cruza), 0.42 * (0.5 + 1.5 * k), fuerza * 0.85F);
                }
            }
        }
        Pincel b = new Pincel(d.luz(BRILLO), ps.last(), true);
        b.color(s.v.claro, 0.35F + 0.25F * k).frente(Vec3.ZERO, 5 + 7 * k, s.edad * 0.03F, s.cam, 0, 0, 1, 1);
        b.color(s.v.fuerte, 0.55F * k).frente(Vec3.ZERO, 30 * k + 6, -s.edad * 0.02F, s.cam, 0, 0, 1, 1);
    }

    private static void raja(Pincel p, Snap s, Vec3 a, Vec3 b, double ancho, float f) {
        p.color(s.v.fuerte, 0.70F * f).tira(a, b, ancho * 3.0, ancho * 3.0, s.cam, 0.4F, 0.6F);
        p.color(0xF6ECFF, f).tira(a, b, ancho, ancho * 0.9, s.cam, 0.4F, 0.6F);
    }

    /** Lo que se ve por el hoyo: un túnel de verdad, que se aleja. El dragón vuela por adentro. */
    private static void tunel(Snap s, PoseStack ps, Draw d, Vec3[][] e, Vec3 n, Vec3 x, Vec3 y, float t, float abre, float cierra, float late) {
        double hondo = 62;
        // el fondo oscuro: cada orilla del hoyo se lleva hacia atrás por la línea de la vista, así tapa justo lo que se ve por él
        Pincel f = new Pincel(d.cutout(CIELO), ps.last(), false).color(0x1A0A36, 1);
        double lejos = s.cam.length(), k = (lejos + hondo) / lejos;
        Vec3 medio = s.cam.add(Vec3.ZERO.subtract(s.cam).scale(k));
        for (int g = 0; g < GAJOS; g++) {
            Vec3 a = s.cam.add(e[AROS][g].subtract(s.cam).scale(k)), b = s.cam.add(e[AROS][g + 1].subtract(s.cam).scale(k));
            f.cuadro(medio, b, a, a, 0.5F, 0.5F, 0.51F, 0.51F);
        }
        double R = GRANDE * 0.90 * abre;
        Pincel p = new Pincel(d.luz(RAYO), ps.last(), true);
        int[] tonos = {s.v.fuerte, 0x4A55FF, s.v.peligro, 0x8A3CFF, s.v.claro, 0x3A2AD0};
        for (int b = 0; b < 10; b++) {
            // los brazos del remolino, pegados a la pared del túnel
            int m = 40;
            double ancho = b % 2 == 0 ? 0.62 : 0.44;
            Vec3 a0 = null, a1 = null;
            for (int i = 0; i <= m; i++) {
                double u = i / (double) m, r = R * (1 - 0.80 * Math.pow(u, 0.75)) * (b % 2 == 0 ? 1 : 0.93), w = b * Math.PI / 5 + u * 3.4 - t * 0.075;
                Vec3 z = n.scale(-1 - hondo * 0.92 * u), q0 = x.scale(Math.cos(w - ancho) * r).add(y.scale(Math.sin(w - ancho) * r * 1.16)).add(z), q1 = x.scale(Math.cos(w + ancho) * r).add(y.scale(Math.sin(w + ancho) * r * 1.16)).add(z);
                if (a0 != null) {
                    p.color(tonos[b % 6], (float) ((0.80 - 0.30 * u) * (b % 2 == 0 ? 1 : 0.8)) * late * Math.min(1, abre)).cuadro(a0, a1, q1, q0, 0, 0.5F, 1, 0.5F);
                }
                a0 = q0;
                a1 = q1;
            }
        }
        for (int g = 0; g < GAJOS; g++) {
            // de la orilla rota a la boca del túnel: el canto del vidrio, encendido
            double w0 = g * Math.PI * 2 / GAJOS, w1 = (g + 1) * Math.PI * 2 / GAJOS, r = R * 0.80;
            Vec3 z = n.scale(-5), q0 = x.scale(Math.cos(w0) * r).add(y.scale(Math.sin(w0) * r * 1.16)).add(z), q1 = x.scale(Math.cos(w1) * r).add(y.scale(Math.sin(w1) * r * 1.16)).add(z);
            p.color(tonos[g % 6], (0.24F + 0.26F * azar(s.id, g + 2300)) * late * Math.min(1, abre)).cuadro(e[AROS][g], e[AROS][g + 1], q1, q0, 0.5F, 0.5F, 0.5F, 0.5F);
        }
        for (int j = 0; j < 9; j++) {
            // aros que vienen hacia afuera
            double u = 1 - ((j / 9.0 + t * 0.011) % 1), r = R * (1 - 0.80 * Math.pow(u, 0.75));
            aro(p, j % 2 == 0 ? s.v.claro : s.v.fuerte, (float) (0.6 * Math.sin(Math.PI * Math.min(1, (1 - u) * 1.15))) * cierra, x, y, n.scale(-1 - hondo * 0.92 * u), r, 1.3 * (1.2 - u), s.cam);
        }
        Pincel b = new Pincel(d.luz(BRILLO), ps.last(), true);
        b.color(0xFFFFFF, 0.9F * late).frente(n.scale(-hondo * 0.93), 13 * abre, t * 0.05F, s.cam, 0, 0, 1, 1);
        b.color(s.v.claro, 0.8F * late).frente(n.scale(-hondo * 0.90), 30 * abre, -t * 0.03F, s.cam, 0, 0, 1, 1);
        for (int i = 0; i < 90; i++) {
            // chispas que salen del fondo
            double u = 1 - ((azar(s.id, i + 900) + t * (0.010 + 0.012 * azar(s.id, i + 1000))) % 1), w = azar(s.id, i + 1100) * 6.283 + u * 3 - t * 0.05, r = R * (1 - 0.80 * Math.pow(u, 0.75)) * (0.25 + 0.72 * azar(s.id, i + 1200));
            b.color(i % 3 == 0 ? 0xFFFFFF : s.v.claro, (float) Math.min(1, (1 - u) * 4) * cierra * 0.9F);
            b.frente(x.scale(Math.cos(w) * r).add(y.scale(Math.sin(w) * r * 1.16)).add(n.scale(-1 - hondo * 0.9 * u)), 0.9 + 1.5 * azar(s.id, i + 1300), i, s.cam, 0, 0, 1, 1);
        }
        float ojos = suave(Guardian.T_ROMPE + 5, Guardian.T_ROMPE + 11, t) * (1 - suave(Guardian.T_SALE + 8, Guardian.T_SALE + 20, t));
        if (ojos > 0.01F) {
            // dos ojos se abren en lo hondo, antes de que se le vea el cuerpo
            for (int lado = -1; lado <= 1; lado += 2) {
                Vec3 q = n.scale(-hondo * 0.62).add(x.scale(lado * 3.3)).add(y.scale(2));
                p.color(0xFFFFFF, ojos).tira(q.add(x.scale(lado * 1.9)).add(y.scale(0.9)), q.subtract(x.scale(lado * 1.5)).subtract(y.scale(0.5)), 0.5, 1.9 * ojos, s.cam, 0.4F, 0.6F);
                b.color(s.v.peligro, 0.9F * ojos).frente(q, 8, 0, s.cam, 0, 0, 1, 1);
            }
        }
        // la orilla: vidrio roto al rojo blanco, con arcos que le corren
        int forma = (int) (t / 2);
        p.cinta(e[AROS], s.cam, true, s.v.fuerte, u -> 2.2 * Math.min(1, abre * 1.5), u -> 0.7 * late);
        p.cinta(e[AROS], s.cam, true, 0xF6ECFF, u -> (0.45 + 0.4 * azar(s.id + forma, (int) (u * GAJOS))) * Math.min(1, abre * 1.5), u -> late);
        for (int g = 0; g < GAJOS; g++) {
            if (azar(s.id + forma, g + 60) > 0.55F) {
                Vec3 q = e[AROS][g].lerp(e[AROS][g + 1], 0.5), z = q.scale(1 + 0.10 + 0.24 * azar(s.id + forma, g + 90)).add(n.scale(1.5));
                p.color(s.v.claro, 0.85F * cierra).tira(e[AROS][g], z, 0.45, 0.3, s.cam, 0.4F, 0.6F);
                p.tira(z, e[AROS][g + 1], 0.3, 0.12, s.cam, 0.4F, 0.6F);
            }
        }
    }

    private static Vec3 girar(Vec3 v, Vec3 eje, double w) {
        double c = Math.cos(w), q = Math.sin(w);
        return v.scale(c).add(eje.cross(v).scale(q)).add(eje.scale(eje.dot(v) * (1 - c)));
    }

    /** Los pedazos de cielo: salen hacia la arena girando, con las orillas encendidas, y caen. */
    private static void pedazos(Snap s, PoseStack ps, Draw d, Vec3 x, Vec3 y, Vec3 n, float t) {
        if (t > 74) {
            return;
        }
        float queda = 1 - suave(52, 74, t), arde = 0.35F + 0.65F * (float) Math.exp(-t * 0.05);
        Vec3[][] c = new Vec3[GAJOS * AROS][];
        for (int g = 0; g < GAJOS; g++) {
            for (int a = 0; a < AROS; a++) {
                int i = g * AROS + a;
                Vec3 q0 = esquina(s, x, y, g, a, 1), q1 = esquina(s, x, y, g + 1, a, 1), q2 = esquina(s, x, y, g + 1, a + 1, 1), q3 = esquina(s, x, y, g, a + 1, 1), m = q0.add(q1).add(q2).add(q3).scale(0.25);
                double empuja = 0.30 + 0.75 * azar(s.id, i + 1400), lado = (a < 2 ? 0.38 : 0.28) + 0.36 * azar(s.id, i + 1500), baja = 0.5 * 0.030 * t * t;
                Vec3 fuera = m.lengthSqr() < 0.01 ? Vec3.ZERO : m.normalize(), va = m.add(n.scale(empuja * t * (1 - t * 0.0035))).add(fuera.scale(lado * t)).add(0, -baja, 0);
                Vec3 eje = new Vec3(azar(s.id, i + 1600) - 0.5, azar(s.id, i + 1700) - 0.5, azar(s.id, i + 1800) - 0.5).normalize();
                double w = t * (0.05 + 0.13 * azar(s.id, i + 1900));
                Vec3[] v = {q0, q1, q2, q3};
                for (int j = 0; j < 4; j++) {
                    v[j] = va.add(girar(v[j].subtract(m).scale(0.96 * (a < 2 ? queda * (1 - suave(12, 26, t)) : queda)), eje, w));
                }
                c[i] = v;
            }
        }
        Pincel p = new Pincel(d.cutout(CIELO), ps.last(), false);
        for (int i = 0; i < c.length; i++) {
            float u = azar(s.id, i + 2000) * 0.6F, w = azar(s.id, i + 2100) * 0.6F, l = 0.55F + 0.45F * azar(s.id, i + 2200);
            p.color(0x6E5C9C, l).cuadro(c[i][0], c[i][1], c[i][2], c[i][3], u, w, u + 0.35F, w + 0.35F);
        }
        Pincel o = new Pincel(d.luz(RAYO), ps.last(), true);
        for (int i = 0; i < c.length; i++) {
            for (int j = 0; j < 4; j++) {
                Vec3 a = c[i][j], b = c[i][(j + 1) & 3];
                o.color(s.v.fuerte, 0.6F * arde * queda).tira(a, b, 0.75, 0.75, s.cam, 0.4F, 0.6F);
                o.color(0xF4E8FF, arde * queda).tira(a, b, 0.2, 0.2, s.cam, 0.4F, 0.6F);
            }
        }
    }

    private static void nova(Snap s, PoseStack ps, Draw d) {
        float k = Mth.clamp(s.edad / s.dura, 0, 1), falta = s.dura - s.edad;
        // al final se encoge de golpe, justo antes de estallar
        double r = s.a * (0.12 + 0.88 * Math.pow(k, 0.8)) * (falta < 7 ? 0.25 + 0.75 * falta / 7 : 1) * (1 + 0.04 * Math.sin(s.edad * (0.5 + k * 1.4)));
        esfera(new Pincel(d.luz(ONDA), ps.last(), true).color(s.v.fuerte, 0.42F + 0.2F * k), r * 1.18, s.edad * 0.05F, 0.07F, s.edad);
        esfera(new Pincel(d.luz(CRISTAL), ps.last(), true).color(s.v.peligro, 0.5F + 0.3F * k), r * 0.92, -s.edad * 0.08F, 0.05F, s.edad * 1.4F);
        esfera(new Pincel(d.luz(BRILLO), ps.last(), true).color(0xFFFFFF, 0.9F), r * 0.6, 0, 0.02F, s.edad);
        // tres anillos que giran cada uno por su lado
        Pincel p = new Pincel(d.luz(RAYO), ps.last(), true);
        for (int j = 0; j < 3; j++) {
            double inc = 0.5 + j * 1.05, w = s.edad * (0.06 + 0.03 * j) * (j % 2 == 0 ? 1 : -1), R = r * (1.55 + j * 0.28);
            p.color(j == 1 ? s.v.hielo : s.v.claro, 0.75F + 0.25F * k);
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
            p.color(s.v.claro, 0.55F * k).tira(u.scale(r * 0.7), u.scale(l), 0.75, 0.05, s.cam, 0, 1);
        }
        Pincel g = new Pincel(d.luz(BRILLO), ps.last(), true);
        g.color(s.v.fuerte, 0.8F).frente(Vec3.ZERO, r * (4.6 + 0.4 * Math.sin(s.edad * 0.8)), s.edad * 0.03F, s.cam, 0, 0, 1, 1);
        // la marca en el piso: hasta que no te cubras, ahí estás
        g.color(s.v.peligro, 0.35F + 0.4F * k * (0.5F + 0.5F * (float) Math.sin(s.edad * (0.3F + k))));
        plano(g, 9 + 12 * k, -6.2, s.edad * 0.02);
    }

    /**
     * La onda de la Supernova: una pared de luz que barre la isla con miles de estelas saliendo del centro. Quien está detrás de una torre
     * la ve pasar por los dos lados.
     */
    /** Hasta dónde llega la onda hacia ese lado antes de toparse con una torre en pie (detrás de ella no pasa: se parte en dos). */
    private static double tope(java.util.List<double[]> torres, Snap s, double g) {
        double r = 1e9;
        for (double[] t : torres) {
            double x = t[0] - s.yo.x, z = t[1] - s.yo.z, lejos = Math.hypot(x, z), ancho = Math.asin(Math.min(0.9, (t[2] + 0.9) / Math.max(1, lejos)));
            double dif = Math.abs(Mth.wrapDegrees((float) Math.toDegrees(g - Math.atan2(z, x))));
            if (dif < Math.toDegrees(ancho)) {
                r = Math.min(r, lejos - t[2] * 0.4);
            }
        }
        return r;
    }

    private static void barrido(Snap s, PoseStack ps, Draw d) {
        float k = Mth.clamp(s.edad / s.dura, 0, 1), queda = 1 - suave(0.55F, 1, k);
        double r = Efecto.frente(s.a, s.edad, s.dura);
        // la bola blanca del centro
        esfera(new Pincel(d.luz(BRILLO), ps.last(), true).color(0xFFFFFF, 1.2F * Math.max(0, 1 - k * 2.4F)), 5 + 16 * Math.min(1, k * 4), 0, 0.02F, s.edad);
        esfera(new Pincel(d.luz(ONDA), ps.last(), true).color(s.v.fuerte, 0.22F * queda), r * 0.96, s.edad * 0.02F, 0.03F, s.edad);
        // la pared
        Pincel p = new Pincel(d.luz(ONDA), ps.last(), true);
        int n = 180;
        var dragon = BarraDragon.actual(net.minecraft.client.Minecraft.getInstance());
        java.util.List<double[]> torres = dragon == null ? java.util.List.of() : dragon.enPie();
        boolean[] pasa = new boolean[n];
        for (int i = 0; i < n; i++) {
            pasa[i] = r < tope(torres, s, (i + 0.5) * Math.PI * 2 / n);
        }
        for (int capa = 0; capa < 3; capa++) {
            double R = r * (1 - capa * 0.045), alto = (18 - capa * 4) * (1 - 0.35 * k);
            p.color(capa == 0 ? s.v.claro : capa == 1 ? s.v.fuerte : s.v.peligro, (0.80F - 0.12F * capa) * queda);
            for (int i = 0; i < n; i++) {
                if (!pasa[i]) {
                    continue;
                }
                double g0 = i * Math.PI * 2 / n, g1 = (i + 1) * Math.PI * 2 / n;
                Vec3 a = new Vec3(Math.cos(g0) * R, -7, Math.sin(g0) * R), b = new Vec3(Math.cos(g1) * R, -7, Math.sin(g1) * R), h = new Vec3(0, alto, 0);
                p.cuadro(a.add(h), b.add(h), b, a, (i % 9) / 9F, 0, (i % 9 + 1) / 9F, 1);
            }
        }
        // el filo de adelante, a ras del piso, y el polvo que levanta: así se ve por dónde viene aunque el piso sea claro
        Pincel filo = new Pincel(d.luz(RAYO), ps.last(), true), polvo = new Pincel(d.luz(BRILLO), ps.last(), true);
        for (int i = 0; i < n; i++) {
            if (!pasa[i]) {
                continue;
            }
            double g0 = i * Math.PI * 2 / n, g1 = (i + 1) * Math.PI * 2 / n;
            Vec3 a = new Vec3(Math.cos(g0) * r, -5.4, Math.sin(g0) * r), c = new Vec3(Math.cos(g1) * r, -5.4, Math.sin(g1) * r);
            filo.color(0xFFFFFF, 0.9F * queda).tira(a, c, 0.55, 0.55, s.cam, 0, 1);
            filo.color(s.v.fuerte, 0.8F * queda).tira(a, c, 2.2, 2.2, s.cam, 0, 1);
            if (i % 4 == 0) {
                double sube = 1.5 + 3 * azar(s.id, i + 900);
                polvo.color(i % 8 == 0 ? s.v.claro : s.v.fuerte, 0.42F * queda).frente(a.scale(0.985).add(0, sube, 0), 5 + 5 * azar(s.id, i + 950), i + s.edad * 0.1F, s.cam, 0, 0, 1, 1);
            }
        }
        // las estelas: van detrás de la pared y se quedan un momento más
        Pincel q = new Pincel(d.luz(RAYO), ps.last(), true);
        for (int i = 0; i < 130; i++) {
            double g = i * 2.39996 + azar(s.id, i) * 0.2, y = -5.6 + Math.pow(azar(s.id, i + 200), 1.8) * 17, largo = 18 + 30 * azar(s.id, i + 400), punta = r * (0.86 + 0.14 * azar(s.id, i + 600));
            punta = Math.min(punta, tope(torres, s, g));
            if (punta < r * 0.86 - largo) {
                continue;
            }
            Vec3 u = new Vec3(Math.cos(g), 0, Math.sin(g));
            double ancho = 0.35 + 1.5 * azar(s.id, i + 800);
            q.color(i % 4 == 0 ? 0xFFFFFF : i % 4 == 1 ? s.v.hielo : i % 4 == 2 ? s.v.claro : s.v.fuerte, 0.95F * queda);
            q.tira(u.scale(Math.max(2, punta - largo)).add(0, y * 0.75, 0), u.scale(Math.max(2.5, punta)).add(0, y, 0), ancho * 0.2, ancho, s.cam, 0, 1);
        }
    }

    private static void estallido(Snap s, PoseStack ps, Draw d) {
        if (s.a > 50) {
            barrido(s, ps, d);
            return;
        }
        float k = Mth.clamp(s.edad / s.dura, 0, 1), sale = 1 - (float) Math.pow(1 - k, 2.6), fuerza = (1 - k) * (1 - k);
        double r = s.a * sale;
        // desde adentro (el que lo hizo) se ve la onda irse, no una pantalla blanca
        boolean dentro = s.cam.length() < s.a * 0.9;
        fuerza *= dentro ? 0.30F : 1;
        esfera(new Pincel(d.luz(ONDA), ps.last(), true).color(s.v.claro, 0.85F * fuerza), r, s.edad * 0.02F, 0.03F, s.edad);
        esfera(new Pincel(d.luz(CRISTAL), ps.last(), true).color(s.v.fuerte, 0.6F * fuerza), r * 0.82, -s.edad * 0.03F, 0.05F, s.edad);
        esfera(new Pincel(d.luz(BRILLO), ps.last(), true).color(0xFFFFFF, (dentro ? 0.12F : 1.2F) * Math.max(0, 1 - k * 2.2F)), s.a * 0.35 * Math.min(1, k * 5), 0, 0.02F, s.edad);
        Pincel p = new Pincel(d.luz(ONDA), ps.last(), true);
        int n = 96;
        for (int i = 0; i < n; i++) {
            double g0 = i * Math.PI * 2 / n, g1 = (i + 1) * Math.PI * 2 / n, y = s.b > 0 ? -s.b : -5.6;
            Vec3 a = new Vec3(Math.cos(g0) * r * 1.04, y, Math.sin(g0) * r * 1.04), b = new Vec3(Math.cos(g1) * r * 1.04, y, Math.sin(g1) * r * 1.04), h = new Vec3(0, 7 * (1 - k * 0.6), 0);
            p.color(s.v.claro, fuerza).cuadro(a.add(h), b.add(h), b, a, (i % 4) / 4F, 0, (i % 4) / 4F + 0.25F, 1);
        }
    }
}
