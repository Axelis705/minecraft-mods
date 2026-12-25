package com.endupdate.client;

import com.axeliscore.anim.Geo;
import com.axeliscore.anim.client.GeoRenderer;
import com.axeliscore.combat.client.JefeRenderer;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.Draw;
import com.axeliscore.plat.client.VB;
import com.endupdate.EndUpdate;
import com.endupdate.dragon.Cadena;
import com.endupdate.dragon.Guardian;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Dibuja al dragón y su cadena. La cadena sale del eslabón que el modelo tiene en el collar (donde quede ese hueso en ese cuadro) y
 * llega hasta la entidad {@link Cadena}: eslabón por eslabón, cada uno girado un cuarto de vuelta respecto al anterior, colgando si
 * está floja y dándole vueltas a la torre cuando se enreda.
 */
public class GuardianRenderer extends JefeRenderer<Guardian> {
    private static final ResourceLocation CADENA = Ids.rl(EndUpdate.MODID, "textures/entity/cadena.png");
    private static final float PASO = 0.80F;

    /** El eslabón del collar, contado desde los pies del dragón (en ejes del mundo). */
    private final Vector3f collar = new Vector3f();
    private Matrix4f base;

    public GuardianRenderer(EntityRendererProvider.Context c) {
        super(c, EndUpdate.MODID, "dragon_end", 3.5F, 2.0F, 1);
    }

    @Override
    protected void drawExtra(Snap s, Geo geo, GeoRenderer.Frame f, PoseStack ps, Draw d) {
        int b = geo.bone("cadena");
        if (base != null && b >= 0) {
            PoseStack h = new PoseStack();
            atBone(f, b, h);
            h.last().pose().getTranslation(collar);
            new Matrix4f(base).invert().transformPosition(collar);
        }
    }

    @Override
    public void render(Guardian e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        // en el End casi no hay luz y él es negro: siempre se alcanza a ver, como si las torres lo alumbraran
        light = net.minecraft.client.renderer.LightTexture.pack(Math.max(9, net.minecraft.client.renderer.LightTexture.block(light)),
                net.minecraft.client.renderer.LightTexture.sky(light));
        base = new Matrix4f(ps.last().pose());
        super.render(e, yaw, pt, ps, buf, light);
        Cadena c = e.cadena();
        if (c == null || c.isRemoved()) {
            return;
        }
        Vec3 yo = new Vec3(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()), Mth.lerp(pt, e.zo, e.getZ()));
        Vec3 punta = new Vec3(Mth.lerp(pt, c.xo, c.getX()), Mth.lerp(pt, c.yo, c.getY()), Mth.lerp(pt, c.zo, c.getZ())).subtract(yo).add(0, 1.0, 0);
        Vec3 a = new Vec3(collar.x, collar.y, collar.z);
        Draw d = new Draw(buf);
        VB v = d.cutout(CADENA);
        cadena(ps, v, camino(a, punta, c, yo, e.tickCount + pt), light, !c.fija());
        d.flush();
    }

    /** Los puntos por donde pasa la cadena. */
    private static List<Vec3> camino(Vec3 a, Vec3 b, Cadena c, Vec3 yo, float t) {
        List<Vec3> l = new ArrayList<>();
        double lejos = a.distanceTo(b), floja = c.fija() ? 0 : Math.max(0, Math.min(3.0, (14 - lejos) * 0.35)) * Math.min(1, Math.hypot(b.x - a.x, b.z - a.z) / 5);
        Vec3 lado = new Vec3(-(b.z - a.z), 0, b.x - a.x).normalize();
        int n = 24;
        for (int i = 0; i <= n; i++) {
            double k = i / (double) n, m = 4 * k * (1 - k);
            l.add(a.lerp(b, k).add(lado.scale(c.fija() ? 0 : Math.sin(t * 0.16 + k * 5) * 0.16 * m)).add(0, -floja * m, 0));
        }
        BlockPos p = c.torre();
        if (p != null) {
            // dos vueltas y media alrededor de la torre
            Vec3 o = new Vec3(p.getX() + 0.5, 0, p.getZ() + 0.5).subtract(yo.x, 0, yo.z);
            double r = p.getY() + 0.75, g = Math.atan2(b.z - o.z, b.x - o.x);
            for (int i = 1; i <= 70; i++) {
                double x = g + i * Math.PI * 5 / 70;
                l.add(new Vec3(o.x + Math.cos(x) * r, b.y - i * 0.034, o.z + Math.sin(x) * r));
            }
        }
        return l;
    }

    private static void cadena(PoseStack ps, VB v, List<Vec3> l, int light, boolean anillo) {
        double falta = 0;
        int i = 0;
        for (int k = 1; k < l.size(); k++) {
            Vec3 a = l.get(k - 1), b = l.get(k), d = b.subtract(a);
            double largo = d.length();
            if (largo < 1.0E-4) {
                continue;
            }
            Vec3 u = d.scale(1 / largo);
            for (; falta < largo; falta += PASO) {
                eslabon(ps, v, a.add(u.scale(falta)), u, i++ % 2 == 0, light);
            }
            falta -= largo;
        }
        if (anillo && l.size() > 1) {
            anillo(ps, v, l.get(l.size() - 1), l.get(l.size() - 1).subtract(l.get(l.size() - 2)).normalize());
        }
    }

    private static void girar(PoseStack ps, Vec3 p, Vec3 u, boolean cuarto) {
        ps.translate(p.x, p.y, p.z);
        ps.mulPose(new Quaternionf().rotationTo(0, -1, 0, (float) u.x, (float) u.y, (float) u.z));
        ps.mulPose(new Quaternionf().rotationY(cuarto ? (float) Math.PI / 2 : 0));
    }

    /** Un eslabón: dos barras largas y dos cortas. */
    private static void eslabon(PoseStack ps, VB v, Vec3 p, Vec3 u, boolean cuarto, int light) {
        ps.pushPose();
        girar(ps, p, u, cuarto);
        float g = 0.10F, w = 0.29F, h = 0.56F;
        caja(ps, v, -w, -h, -g, -w + 2 * g, h, g, 0F, light);
        caja(ps, v, w - 2 * g, -h, -g, w, h, g, 0F, light);
        caja(ps, v, -w + 2 * g, -h, -g, w - 2 * g, -h + 2 * g, g, 0F, light);
        caja(ps, v, -w + 2 * g, h - 2 * g, -g, w - 2 * g, h, g, 0F, light);
        ps.popPose();
    }

    /** El anillo de la punta, que brilla: de ahí se agarra uno. */
    private static void anillo(PoseStack ps, VB v, Vec3 p, Vec3 u) {
        ps.pushPose();
        girar(ps, p, u, false);
        ps.translate(0, -1.25, 0);
        for (int i = 0; i < 8; i++) {
            ps.pushPose();
            ps.mulPose(new Quaternionf().rotationZ((float) Math.PI * i / 4));
            caja(ps, v, -0.42F, 0.86F, -0.17F, 0.42F, 1.18F, 0.17F, 0.5F, 0xF000F0);
            ps.popPose();
        }
        ps.popPose();
    }

    private static void caja(PoseStack ps, VB v, float x0, float y0, float z0, float x1, float y1, float z1, float u, int light) {
        PoseStack.Pose m = ps.last();
        float U = u + 0.5F;
        q(m, v, light, u, U, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        q(m, v, light, u, U, 0, 0, -1, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        q(m, v, light, u, U, 1, 0, 0, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        q(m, v, light, u, U, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        q(m, v, light, u, U, 0, 1, 0, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        q(m, v, light, u, U, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
    }

    private static void q(PoseStack.Pose m, VB v, int light, float u0, float u1, float nx, float ny, float nz, float... p) {
        float[] us = {u0, u1, u1, u0}, vs = {1, 1, 0, 0};
        for (int i = 0; i < 4; i++) {
            v.v(m, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], 255, 255, 255, 255, us[i], vs[i], OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
        }
    }
}
