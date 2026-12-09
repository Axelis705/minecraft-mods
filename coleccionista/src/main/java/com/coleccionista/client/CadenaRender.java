package com.coleccionista.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * (Cliente) Las cadenas de Encadenados dibujadas en el mundo, eslabón por eslabón: entre cada pareja (cuelga cuando
 * están cerca, se estira cuando se alejan y se queda en el piso si cuelga de más) y del grillete de la pared a la cintura de quien sigue
 * encadenado. También marca las placas de las compuertas (roja sin pisar, verde pisada).
 */
public final class CadenaRender {
    private static final ResourceLocation BLANCO = com.axeliscore.plat.client.Draw.BLANCO;

    private CadenaRender() {
    }

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener(CadenaRender::dibujar);
    }

    private static Vec3 cintura(Entity e, float pt) {
        return e.getPosition(pt).add(0, e.getBbHeight() * 0.48, 0);
    }

    private static void dibujar(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || !EncadenadosCliente.enJuego()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        float pt = e.getPartialTick();
        Vec3 cam = e.getCamera().getPosition();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        RenderType rt = tipo();
        VertexConsumer vc = buf.getBuffer(rt);
        for (EncadenadosCliente.Cadena c : EncadenadosCliente.cadenas) {
            Entity a = EncadenadosCliente.ents.get(c.a()), b = EncadenadosCliente.ents.get(c.b());
            if (a == null || b == null || a.distanceToSqr(cam) > 96 * 96) {
                continue;
            }
            double piso = Math.min(a.getPosition(pt).y, b.getPosition(pt).y) + 0.06;
            cadena(vc, ps, cintura(a, pt), cintura(b, pt), EncadenadosCliente.largo, piso);
        }
        for (EncadenadosCliente.Grillete g : EncadenadosCliente.grilletes.values()) {
            Entity a = EncadenadosCliente.ents.get(g.id());
            if (a == null || g.argolla() == null || a.distanceToSqr(cam) > 96 * 96) {
                continue;
            }
            Vec3 pie = a.getPosition(pt).add(0, 0.25, 0);
            cadena(vc, ps, g.argolla(), pie, EncadenadosCliente.radio + 1.6, a.getPosition(pt).y + 0.06);
        }
        buf.endBatch(rt);
        // las placas de las compuertas
        if ("JUEGO".equals(EncadenadosCliente.fase)) {
            RenderType rp = RenderType.entityTranslucent(BLANCO);
            VertexConsumer vp = buf.getBuffer(rp);
            float brillo = (float) (0.55 + 0.25 * Math.sin(System.currentTimeMillis() / 300.0));
            for (EncadenadosCliente.Placa p : EncadenadosCliente.placas) {
                if (cam.distanceToSqr(p.x() + 0.5, p.y(), p.z() + 0.5) > 48 * 48) {
                    continue;
                }
                int col = p.abierta() ? 0x60E070 : p.on() ? 0xB0E060 : 0xE04040;
                placa(vp, ps, p.x(), p.y() + 0.08F, p.z(), col, (p.on() || p.abierta() ? 0.45F : 0.3F) * brillo);
            }
            buf.endBatch(rp);
        }
        ps.popPose();
    }

    /** Cómo se dibujan los eslabones (sólidos, con la luz del mundo y sombreado por cara). */
    public static RenderType tipo() {
        // sin descartar caras (las de atrás también se ven: los eslabones son cajitas giradas)
        return RenderType.entityCutoutNoCull(BLANCO);
    }

    /**
     * Una cadena de {@code a} a {@code b} que cuelga como una de verdad: la flecha sale del largo que sobra (una catenaria aproximada:
     * flecha = raíz de 3·distancia·sobrante/8), se mece apenas de lado cuando está floja, vibra cuando está tirante y no baja del piso
     * (lo que sobra queda arrastrando). (9-dic) Con eslabones de verdad (ver {@link #eslabones}), ya no con la textura de Minecraft.
     */
    static void cadena(VertexConsumer vc, PoseStack ps, Vec3 a, Vec3 b, double largo, double piso) {
        cadena(vc, ps, a, b, largo, piso, -1);
    }

    /** Lo mismo con una luz fija ({@code luzFija} &lt; 0: la del mundo en cada eslabón). */
    static void cadena(VertexConsumer vc, PoseStack ps, Vec3 a, Vec3 b, double largo, double piso, int luzFija) {
        cadena(vc, ps, a, b, largo, piso, luzFija, 1.0);
    }

    /** Lo mismo, de otro tamaño ({@code tam} 1 = la cadena entre personas; las esposas la llevan más chica). */
    static void cadena(VertexConsumer vc, PoseStack ps, Vec3 a, Vec3 b, double largo, double piso, int luzFija, double tam) {
        List<Vec3> p = curva(a, b, largo, piso);
        if (p.size() >= 2) {
            eslabones(vc, ps, p, luzFija, tam, (long) (a.x * 31 + b.z * 17));
        }
    }

    /** Los puntos de una cadena que cuelga de {@code a} a {@code b} (incluidos los dos extremos). */
    static List<Vec3> curva(Vec3 a, Vec3 b, double largo, double piso) {
        List<Vec3> l = new ArrayList<>();
        double d = a.distanceTo(b);
        if (d < 0.02) {
            l.add(a);
            l.add(b);
            return l;
        }
        double floja = Math.max(0, largo - d);
        double flecha = 0.02 + Math.sqrt(3 * d * floja / 8.0);
        double tension = Math.min(1, d / Math.max(0.1, largo));
        double ms = System.currentTimeMillis() / 1000.0;
        Vec3 dir = b.subtract(a).scale(1 / d);
        Vec3 lado = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : dir.cross(new Vec3(0, 1, 0)).normalize();
        double fase = (a.x + b.z) * 1.7;
        double mece = Math.sin(ms * 1.6 + fase) * 0.06 * Math.min(1, flecha);
        double vibra = tension > 0.97 ? Math.sin(ms * 47 + fase) * 0.012 : 0;
        int n = Math.max(4, (int) Math.ceil((d + floja) / 0.12));
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            double c = 4 * t * (1 - t);
            Vec3 p = a.lerp(b, t).add(0, -flecha * c + vibra * c, 0).add(lado.scale(mece * c));
            if (p.y < piso) {
                p = new Vec3(p.x, piso, p.z);
            }
            l.add(p);
        }
        return l;
    }

    /** Ruido fijo (0..1) para que cada eslabón tenga su tono. */
    private static double ruido(long n) {
        n = (n ^ (n >>> 33)) * 0xff51afd7ed558ccdL;
        n = (n ^ (n >>> 33)) * 0xc4ceb9fe1a85ec53L;
        return ((n ^ (n >>> 33)) & 0xFFFF) / 65535.0;
    }

    /**
     * (9-dic, Axelis: "no me gusta que sea la cadena de Minecraft normal, ponle una cadena un poquito mejor hecha") Eslabones de verdad a lo
     * largo de una línea de puntos: óvalos de alambre de hierro (cuatro barritas), uno acostado y el siguiente parado, metidos uno en el
     * otro; de hierro viejo, unos más oscuros y otros con óxido. {@code tam} cambia el tamaño (las esposas la llevan a la mitad).
     */
    static void eslabones(VertexConsumer vc, PoseStack ps, List<Vec3> puntos, int luzFija, double tam, long semilla) {
        double paso = 0.17 * tam, largoE = paso * 1.55, anchoE = paso * 0.78, alambre = Math.max(0.012, 0.034 * tam);
        // el largo de cada tramo de la línea
        double[] acc = new double[puntos.size()];
        for (int i = 1; i < puntos.size(); i++) {
            acc[i] = acc[i - 1] + puntos.get(i).distanceTo(puntos.get(i - 1));
        }
        double total = acc[acc.length - 1];
        int n = Math.max(1, (int) Math.round(total / paso));
        double paso2 = total / n;
        Minecraft mc = Minecraft.getInstance();
        Matrix4f m = ps.last().pose();
        Matrix3f nm = ps.last().normal();
        int j = 0;
        Vec3 w0prev = null;
        for (int i = 0; i < n; i++) {
            double s = (i + 0.5) * paso2;
            while (j < acc.length - 2 && acc[j + 1] < s) {
                j++;
            }
            Vec3 p0 = puntos.get(j), p1 = puntos.get(j + 1);
            double seg = acc[j + 1] - acc[j];
            double t = seg < 1e-6 ? 0 : (s - acc[j]) / seg;
            Vec3 c = p0.lerp(p1, t);
            Vec3 tg = p1.subtract(p0);
            if (tg.lengthSqr() < 1e-10) {
                continue;
            }
            tg = tg.normalize();
            // el plano de cada eslabón: el primero "acostado" y el siguiente "parado" (girado 90° sobre la cadena)
            Vec3 ref = Math.abs(tg.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 w0 = tg.cross(ref).normalize();
            if (w0prev != null && w0.dot(w0prev) < 0) {
                w0 = w0.scale(-1);
            }
            w0prev = w0;
            Vec3 w1 = tg.cross(w0).normalize();
            Vec3 w = i % 2 == 0 ? w0 : w1, nn = tg.cross(w).normalize();
            int luz = luzFija >= 0 ? luzFija : mc.level == null ? 0xF000F0 : LevelRenderer.getLightColor(mc.level, BlockPos.containing(c));
            double r = ruido(semilla * 131 + i);
            int base = 70 + (int) (r * 26);
            int cr = base, cg = base - 2, cb = base + 4;
            if (r > 0.72) {
                // un poco de óxido
                double o = (r - 0.72) / 0.28 * 0.55;
                cr = (int) (cr + (128 - cr) * o);
                cg = (int) (cg + (78 - cg) * o);
                cb = (int) (cb + (46 - cb) * o);
            }
            double hl = largoE / 2, ha = anchoE / 2, h = alambre / 2;
            // las dos barritas largas y las dos puntas
            caja(vc, m, nm, c.add(w.scale(ha - h)), tg, w, nn, hl, h, h, cr, cg, cb, luz);
            caja(vc, m, nm, c.add(w.scale(-(ha - h))), tg, w, nn, hl, h, h, cr, cg, cb, luz);
            caja(vc, m, nm, c.add(tg.scale(hl - h)), tg, w, nn, h, ha - alambre, h, cr, cg, cb, luz);
            caja(vc, m, nm, c.add(tg.scale(-(hl - h))), tg, w, nn, h, ha - alambre, h, cr, cg, cb, luz);
        }
    }

    /** Una caja orientada: centro, sus tres ejes (unitarios) y la mitad de su medida en cada uno. */
    private static void caja(VertexConsumer vc, Matrix4f m, Matrix3f nm, Vec3 c, Vec3 a, Vec3 b, Vec3 d, double ha, double hb, double hd,
            int r, int g, int bl, int luz) {
        Vec3 A = a.scale(ha), B = b.scale(hb), D = d.scale(hd);
        for (int eje = 0; eje < 3; eje++) {
            for (int sg = -1; sg <= 1; sg += 2) {
                Vec3 nrm, u, v;
                Vec3 cc;
                if (eje == 0) {
                    nrm = a.scale(sg);
                    cc = c.add(A.scale(sg));
                    u = B;
                    v = D;
                } else if (eje == 1) {
                    nrm = b.scale(sg);
                    cc = c.add(B.scale(sg));
                    u = D;
                    v = A;
                } else {
                    nrm = d.scale(sg);
                    cc = c.add(D.scale(sg));
                    u = A;
                    v = B;
                }
                if (sg < 0) {
                    Vec3 tmp = u;
                    u = v;
                    v = tmp;
                }
                // un poco más claro arriba (como si brillara el metal)
                float k = (float) (0.9 + 0.2 * Math.max(0, nrm.y));
                int rr = Math.min(255, (int) (r * k)), gg = Math.min(255, (int) (g * k)), bb = Math.min(255, (int) (bl * k));
                vtx(vc, m, nm, cc.subtract(u).subtract(v), rr, gg, bb, luz, nrm);
                vtx(vc, m, nm, cc.add(u).subtract(v), rr, gg, bb, luz, nrm);
                vtx(vc, m, nm, cc.add(u).add(v), rr, gg, bb, luz, nrm);
                vtx(vc, m, nm, cc.subtract(u).add(v), rr, gg, bb, luz, nrm);
            }
        }
    }

    private static void vtx(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 p, int r, int g, int b, int luz, Vec3 nn) {
        vc.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(r, g, b, 255).uv(0.5F, 0.5F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(luz)
                .normal(n, (float) nn.x, (float) nn.y, (float) nn.z).endVertex();
    }

    private static void placa(VertexConsumer vc, PoseStack ps, float x, float y, float z, int rgb, float a) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255, al = (int) (a * 255);
        float i = 0.06F;
        int luz = 0xF000F0;
        vc.vertex(m, x + i, y, z + i).color(r, g, b, al).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(luz).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m, x + i, y, z + 1 - i).color(r, g, b, al).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(luz).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m, x + 1 - i, y, z + 1 - i).color(r, g, b, al).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(luz).normal(n, 0, 1, 0)
                .endVertex();
        vc.vertex(m, x + 1 - i, y, z + i).color(r, g, b, al).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(luz).normal(n, 0, 1, 0).endVertex();
    }
}
