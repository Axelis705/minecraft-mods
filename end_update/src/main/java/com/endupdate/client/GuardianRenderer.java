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
import com.endupdate.dragon.Vuelta;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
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
    private static final ResourceLocation[] PIEL = texturas(""), BRILLO = texturas("_brillo");
    /** Mientras más herido, otra textura: cortes, el ojo, las alas rotas. */
    private static final int HERIDAS = 4;
    private static final ResourceLocation GEO_BRILLO = Ids.rl(EndUpdate.MODID, "geo/dragon_end_brillo.geo.json");
    private static final float PASO = 0.80F;

    private static ResourceLocation[] texturas(String fin) {
        ResourceLocation[] r = new ResourceLocation[HERIDAS];
        for (int i = 0; i < HERIDAS; i++) {
            r[i] = Ids.rl(EndUpdate.MODID, "textures/entity/dragon_end" + fin + (i == 0 ? "" : "_" + i) + ".png");
        }
        return r;
    }

    @Override
    protected ResourceLocation texture(Guardian e) {
        return PIEL[e.herida()];
    }


    /** El eslabón del collar, contado desde los pies del dragón (en ejes del mundo). */
    private final Vector3f collar = new Vector3f();
    private Matrix4f base;

    public GuardianRenderer(EntityRendererProvider.Context c) {
        super(c, EndUpdate.MODID, "dragon_end", 3.5F, 2.0F, 1);
    }

    /** Mientras no sale de la grieta del cielo no se ve. */
    //#if MC >= 26.1
    //$$ @Override
    //$$ public boolean shouldRender(Guardian e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z, float pt) {
    //$$     return !e.oculto() && super.shouldRender(e, f, x, y, z, pt);
    //$$ }
    //#else
    @Override
    public boolean shouldRender(Guardian e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
        return !e.oculto() && super.shouldRender(e, f, x, y, z);
    }
    //#endif

    /** Al pegarle no se pinta de rosa entero (es enorme): solo un destello claro que se apaga. Y se anota cuánto le brilla lo que le arde. */
    @Override
    protected void fill(Guardian e, float pt, Snap s) {
        super.fill(e, pt, s);
        s.overlay = OverlayTexture.pack(OverlayTexture.u(e.deathTime > 0 ? 0F : 0.34F * Math.max(0, e.hurtTime - pt) / 10F), OverlayTexture.v(false));
        s.host.data.put("brillo", e.latido(pt));
        s.host.data.put("piel", e.herida());
    }

    @Override
    protected void drawExtra(Snap s, Geo geo, GeoRenderer.Frame f, PoseStack ps, Draw d) {
        // lo que arde (corazón, ojos, grietas, cristales, letras del collar) va encima, a plena luz
        ArdeRenderer.arde(s, geo, f, d, GEO_BRILLO, BRILLO[s.host.data.get("piel") instanceof Integer v ? v : 0]);
        anota(s, geo, f, "boca");
        for (int i = 0; i < Guardian.cristales(); i++) {
            anota(s, geo, f, NOMBRES[i]);
        }
        int b = geo.bone("cadena");
        if (base != null && b >= 0) {
            PoseStack h = new PoseStack();
            atBone(f, b, h);
            h.last().pose().getTranslation(collar);
            new Matrix4f(base).invert().transformPosition(collar);
        }
    }

    private static final String[] NOMBRES = {"d0", "d1", "d2", "d3", "d4", "d5", "d6", "d7"};

    /** Guarda dónde quedó ese hueso en este cuadro, contado desde los pies del dragón. */
    private void anota(Snap s, Geo geo, GeoRenderer.Frame f, String hueso) {
        int k = geo.bone(hueso);
        if (base != null && k >= 0) {
            PoseStack h = new PoseStack();
            atBone(f, k, h);
            Vector3f q = h.last().pose().getTranslation(new Vector3f());
            new Matrix4f(base).invert().transformPosition(q);
            s.host.data.put(hueso, new Vec3(q));
        }
    }

    /** En el End casi no hay luz y él es negro: siempre se alcanza a ver, como si las torres lo alumbraran. */
    private static int alumbrar(int light) {
        return LightTexture.pack(Math.max(9, LightTexture.block(light)), LightTexture.sky(light));
    }

    /** Lo que hace falta de la cadena para dibujarla en un cuadro (todo en el lugar del mundo donde está). */
    private record Colgante(Vec3 punta, BlockPos torre, double giro, float avance, int tensa, boolean suelta, Vec3 yo, float t) {
    }

    private static Colgante colgante(Guardian e, float pt) {
        Cadena c = e.cadena();
        if (c == null || c.isRemoved()) {
            return null;
        }
        Vec3 yo = new Vec3(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()), Mth.lerp(pt, e.zo, e.getZ()));
        var p = c.portador();
        Vec3 punta;
        if (p != null) {
            // sale de su mano; en primera persona, de la esquina donde se ve la mano
            var mc = net.minecraft.client.Minecraft.getInstance();
            Vec3 mira = Vec3.directionFromRotation(0, p.getViewYRot(pt)), lado = new Vec3(-mira.z, 0, mira.x);
            punta = p == mc.player && mc.options.getCameraType().isFirstPerson() ? p.getEyePosition(pt).add(mira.scale(0.55)).add(lado.scale(0.42)).add(0, -0.55, 0)
                    : p.getPosition(pt).add(0, 0.95, 0).add(mira.scale(0.35)).add(lado.scale(0.3));
        } else {
            punta = new Vec3(Mth.lerp(pt, c.xo, c.getX()), Mth.lerp(pt, c.yo, c.getY()), Mth.lerp(pt, c.zo, c.getZ())).add(0, c.fija() ? 0 : 1.0, 0);
        }
        return new Colgante(punta, c.torre(), c.giro(), c.avance(), c.tensa(), p == null && !c.fija(), yo, e.tickCount + pt);
    }

    private void colgar(Colgante c, PoseStack ps, Draw d, int light) {
        if (c == null) {
            return;
        }
        Vec3 a = c.punta, b = c.yo.add(collar.x, collar.y, collar.z);
        List<Vec3> l;
        if (c.torre != null) {
            BlockPos t = c.torre;
            l = new Vuelta(t.getX() + 0.5, t.getZ() + 0.5, t.getY() + 1.5).alDibujar(a, b, c.giro).camino(a, b);
        } else {
            l = floja(b, a, c.suelta, c.tensa > 0, c.t);
        }
        for (int i = 0; i < l.size(); i++) {
            l.set(i, l.get(i).subtract(c.yo));
        }
        ultima = new ArrayList<>(l);
        // antes de un tirón se pone al rojo; mientras más enredada, más dorada
        float rojo = c.tensa > 0 ? 0.55F + 0.45F * (float) Math.sin(c.t * 1.7F) : 0;
        verde = (int) (255 - 175 * rojo);
        azul = (int) (255 - 200 * rojo - 90 * c.avance * (1 - rojo));
        cadena(ps, d.cutout(CADENA), l, c.tensa > 0 || c.avance > 0 ? Math.max(light, 0xB000B0) : light, c.suelta);
        d.flush();
        verde = 255;
        azul = 255;
    }

    private static int verde = 255, azul = 255;

    /** Colgando libre, o de la mano de alguien: hace panza si está floja y se mece. */
    private static List<Vec3> floja(Vec3 a, Vec3 b, boolean suelta, boolean tensa, float t) {
        List<Vec3> l = new ArrayList<>();
        double lejos = a.distanceTo(b), panza = tensa ? 0 : Math.max(0, Math.min(3.0, ((suelta ? 14 : 24) - lejos) * 0.35)) * Math.min(1, Math.hypot(b.x - a.x, b.z - a.z) / 5);
        Vec3 lado = new Vec3(-(b.z - a.z), 0, b.x - a.x).normalize();
        int n = 24;
        for (int i = 0; i <= n; i++) {
            double k = i / (double) n, m = 4 * k * (1 - k);
            l.add(a.lerp(b, k).add(lado.scale(Math.sin(t * (tensa ? 2.6 : 0.16) + k * (tensa ? 14 : 5)) * (tensa ? 0.10 : 0.16) * m)).add(0, -panza * m, 0));
        }
        return l;
    }

    //#if MC >= 26.1
    //$$ private static final class Estado extends State {
    //$$     Colgante cadena;
    //$$ }
    //$$
    //$$ @Override
    //$$ public State createRenderState() {
    //$$     return new Estado();
    //$$ }
    //$$
    //$$ @Override
    //$$ protected boolean affectedByCulling(Guardian e) {
    //$$     return false;
    //$$ }
    //$$
    //$$ @Override
    //$$ public void extractRenderState(Guardian e, State s, float pt) {
    //$$     super.extractRenderState(e, s, pt);
    //$$     s.snap.light = alumbrar(s.lightCoords);
    //$$     ((Estado) s).cadena = colgante(e, pt);
    //$$ }
    //$$
    //$$ @Override
    //$$ public void submit(State s, PoseStack ps, net.minecraft.client.renderer.SubmitNodeCollector out,
    //$$         net.minecraft.client.renderer.state.level.CameraRenderState cam) {
    //$$     base = new Matrix4f(ps.last().pose());
    //$$     super.submit(s, ps, out, cam);
    //$$     colgar(((Estado) s).cadena, ps, new Draw(out), s.snap.light);
    //$$ }
    //#else
    @Override
    public void render(Guardian e, float yaw, float pt, PoseStack ps, net.minecraft.client.renderer.MultiBufferSource buf, int light) {
        light = alumbrar(light);
        base = new Matrix4f(ps.last().pose());
        super.render(e, yaw, pt, ps, buf, light);
        Colgante cg = colgante(e, pt);
        colgar(cg, ps, new Draw(buf), light);
        if (Guardian.videoLimpio && e.momento() == Guardian.SUELO) {
            volar(e, cg, ps, new Draw(buf), light, e.tickCount + pt);
        } else {
            ultima = null;
            sueltos.clear();
        }
    }

    /** (Video) Un eslabón que salió volando: de dónde, hacia dónde, cómo estaba y sobre qué gira. */
    private record Suelto(Vec3 de, Vec3 vel, Vec3 u, Vector3f eje, float rapido) {
    }

    private static List<Vec3> ultima;
    private static final List<Suelto> sueltos = new ArrayList<>();
    private static float desde;

    private static void volar(Guardian e, Colgante c, PoseStack ps, Draw d, int light, float t) {
        Vec3 yo = c != null ? c.yo : e.position();
        if (c != null) {
            sueltos.clear();
            return;
        }
        if (ultima != null) {
            java.util.Random a = new java.util.Random(7);
            desde = t;
            double falta = 0;
            for (int k = 1; k < ultima.size(); k++) {
                Vec3 p = ultima.get(k - 1), q = ultima.get(k), w = q.subtract(p);
                double largo = w.length();
                if (largo < 1.0E-4) {
                    continue;
                }
                Vec3 u = w.scale(1 / largo);
                for (; falta < largo; falta += PASO) {
                    double g = a.nextDouble() * Math.PI * 2, v = 0.06 + a.nextDouble() * 0.22;
                    sueltos.add(new Suelto(p.add(u.scale(falta)), new Vec3(Math.cos(g) * v, 0.28 + a.nextDouble() * 0.42, Math.sin(g) * v), u,
                            new Vector3f(a.nextFloat() - 0.5F, a.nextFloat() - 0.5F, a.nextFloat() - 0.5F).normalize(), 0.12F + a.nextFloat() * 0.25F));
                }
                falta -= largo;
            }
            ultima = null;
        }
        if (sueltos.isEmpty()) {
            return;
        }
        VB v = d.cutout(CADENA);
        double s = Math.max(0, t - desde);
        for (Suelto x : sueltos) {
            // sube, cae y se queda en el piso
            double alto = x.de.y - 0.15, cae = (x.vel.y + Math.sqrt(x.vel.y * x.vel.y + 4 * 0.035 * Math.max(0, alto))) / (2 * 0.035), k = Math.min(s, cae);
            Vec3 p = x.de.add(x.vel.x * k, x.vel.y * k - 0.035 * k * k, x.vel.z * k);
            ps.pushPose();
            ps.translate(p.x, Math.max(0.15, p.y), p.z);
            ps.mulPose(new Quaternionf().rotationAxis((float) k * x.rapido, x.eje));
            eslabon(ps, v, Vec3.ZERO, x.u, false, Math.max(light, 0xB000B0));
            ps.popPose();
        }
        d.flush();
    }
    //#endif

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
            v.v(m, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], 255, verde, azul, 255, us[i], vs[i], OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
        }
    }
}
