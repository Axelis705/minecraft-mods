package com.campanero.client;

import com.axeliscore.anim.Geo;
import com.axeliscore.anim.client.GeoRenderer;
import com.axeliscore.combat.client.JefeRenderer;
import com.axeliscore.plat.client.Draw;
import com.campanero.Campanero;
import com.campanero.CampaneroMod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Dibuja al Campanero: el esqueleto y las animaciones son del Core; el cuerpo es la escultura de Blender ({@link Malla}) y la capa, tela. */
public class CampaneroRenderer extends JefeRenderer<Campanero> {
    private static final ResourceLocation COLOR = new ResourceLocation(CampaneroMod.MODID, "textures/entity/campanero.png");
    private static final ResourceLocation[] LUZ = new ResourceLocation[3];
    private final Matrix4f base = new Matrix4f();
    private final Matrix4f[] m = new Matrix4f[76];
    private Campanero este;
    private MultiBufferSource buf;
    private float pt;

    static {
        for (int i = 0; i < 3; i++) {
            LUZ[i] = new ResourceLocation(CampaneroMod.MODID, "textures/entity/campanero_luz" + (i + 1) + ".png");
        }
    }

    public CampaneroRenderer(EntityRendererProvider.Context c) {
        super(c, CampaneroMod.MODID, "campanero", 1.7F, ModClient.ESCALA, 1);
        for (int i = 0; i < m.length; i++) {
            m[i] = new Matrix4f();
        }
    }

    /** La luz de su campana lo alumbra: nunca se pelea contra una mancha negra. */
    @Override
    protected int getBlockLightLevel(Campanero e, BlockPos p) {
        return Math.max(super.getBlockLightLevel(e, p), e.dormido() ? 12 : 11);
    }

    @Override
    protected ResourceLocation texture(Campanero e) {
        return COLOR;
    }

    @Override
    public boolean shouldRender(Campanero e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
        return e.deathTime > 0 || Trucos.manecilla >= 0 || super.shouldRender(e, f, x, y, z);
    }

    @Override
    public void render(Campanero e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        este = e;
        this.buf = buf;
        this.pt = pt;
        base.set(ps.last().pose());
        super.render(e, yaw, pt, ps, buf, light);
    }

    @Override
    protected void drawExtra(Snap s, Geo geo, GeoRenderer.Frame f, PoseStack ps, Draw d) {
        if (s.invisible || este == null) {
            return;
        }
        Medidor.empieza(Medidor.JEFE);
        Malla malla = Malla.de("campanero");
        boolean[] oculto = new boolean[geo.bones.length];
        for (int i = 0; i < oculto.length; i++) {
            int b = i;
            while (b >= 0 && !oculto[i]) {
                oculto[i] = s.host.pose().hidden[b];
                b = geo.bones[b].parent;
            }
        }
        // el Core acomoda los huesos a su manera: se buscan por su nombre
        for (int i = 0; i < malla.huesos.length && i < m.length; i++) {
            int b = geo.bone(malla.huesos[i]);
            if (b < 0 || oculto[b]) {
                m[i].scaling(0F);
            } else {
                Geo.Bone h = geo.bones[b];
                m[i].set(f.mundo(b)).translate(-h.px / 16F, -h.py / 16F, -h.pz / 16F);
            }
        }
        Malla.Luces l = new Malla.Luces();
        l.luz = s.light;
        l.color = COLOR;
        int fase = Mth.clamp(este.fase(), 0, 2);
        l.brillo = LUZ[fase];
        float t = este.tickCount + pt;
        l.golpe = este.hurtTime > 0 ? Math.max(0, (este.hurtTime - pt) / 10F) * 0.55F : 0;
        l.fuego = este.dormido() ? 0.12F : (0.85F + 0.18F * fase + Math.min(1.6F, este.brillo * Magia.tenue) * 1.3F + (este.detenido() ? 0.5F + 0.3F * Mth.sin(t * 0.45F) : 0)) * este.prende(pt);
        float q = Trucos.muerte(este, pt);
        if (q > 0) {
            l.fuego = q < 140 ? 1.2F + 0.9F * Math.max(0, Mth.sin(q * 0.5F)) * Mth.clamp((q - 60) / 70, 0, 1) : Math.max(0.25F, 2.4F - (q - 140) / 24F);
            l.deshecho = Trucos.deshecho(q);
        }
        new Matrix4f(base).transformDirection(l.arriba.set(0, 1, 0)).normalize();
        int luz = geo.bone("luz");
        if (luz >= 0 && !oculto[luz] && !este.dormido() && q < 140) {
            f.mundo(luz).transformPosition(l.sitioFarol.set(0, 0, 0));
            l.farol = (0.4F + 0.6F * Magia.tenue) * (1.0F + 0.5F * fase + Math.min(2F, este.brillo * Magia.tenue) * 2.2F) * (0.92F + 0.08F * Mth.sin(t * 0.7F)) * este.prende(pt);
        }
        l.farol *= Trucos.luz;
        l.fuego *= Trucos.luz;
        malla.dibujar(m, l, buf);
        int ca = geo.bone("capa");
        if (ca >= 0 && !oculto[ca]) {
            Geo.Bone h = geo.bones[ca];
            Fisica.de(este).capa(este, malla, new Matrix4f(f.mundo(ca)).translate(-h.px / 16F, -h.py / 16F, -h.pz / 16F), base, pt, l, buf, geo, f);
        }
        Medidor.acaba(Medidor.JEFE);
    }

    /** Un punto de un hueso en la vista de la cámara. */
    static Vector3f punto(Matrix4f m, float x, float y, float z) {
        return m.transformPosition(new Vector3f(x / 16F, (24 - y) / 16F, z / 16F));
    }
}
