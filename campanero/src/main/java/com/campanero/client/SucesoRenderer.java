package com.campanero.client;

import com.axeliscore.combat.Combate;
import com.campanero.CampaneroMod;
import com.campanero.Suceso;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Las piezas enormes de la pelea (esculpidas en Blender): la Gran Campana, el péndulo, los engranes y la aguja del cielo. */
public class SucesoRenderer extends EntityRenderer<Suceso> {
    static final ResourceLocation COLOR = new ResourceLocation(CampaneroMod.MODID, "textures/entity/enseres.png"), BRILLO = new ResourceLocation(CampaneroMod.MODID, "textures/entity/enseres_luz.png");
    private final Matrix4f[] uno = {new Matrix4f()};

    public SucesoRenderer(EntityRendererProvider.Context c) {
        super(c);
    }

    @Override
    public boolean shouldRender(Suceso e, Frustum f, double x, double y, double z) {
        return true;
    }

    private static float suave(float a, float b, float x) {
        float k = Mth.clamp((x - a) / (b - a), 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** Del modelo (en bloques, como viene de Blender) a su lugar: derecho y a esa escala. */
    static Matrix4f parar(Matrix4f m, float escala) {
        return m.scale(-escala, -escala, escala).translate(0, -1.5F, 0);
    }

    static Malla.Luces luces(PoseStack ps, int luz) {
        Malla.Luces l = new Malla.Luces();
        int b = luz & 0xFFFF, s = luz >> 16 & 0xFFFF;
        l.luz = Math.max(b, 11 << 4) | Math.max(s, 4 << 4) << 16;
        l.color = COLOR;
        l.brillo = BRILLO;
        new Matrix4f(ps.last().pose()).transformDirection(l.arriba.set(0, 1, 0)).normalize();
        return l;
    }

    @Override
    public void render(Suceso s, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int luz) {
        int t = s.tipo();
        if (t != Suceso.PENDULO && t != Suceso.GRAN_CAMPANA && t != Suceso.SECTORES && t != Suceso.ENGRANE) {
            return;
        }
        float e = s.tickCount + pt, dura = s.dura();
        Malla.Luces l = luces(ps, luz);
        Matrix4f m = uno[0].set(ps.last().pose());
        String cual;
        if (t == Suceso.PENDULO) {
            cual = "pendulo";
            float fin = Suceso.PENDULO_BAJA + Suceso.PENDULO_PASO * Suceso.PENDULO_PASES, baja = suave(8, Suceso.PENDULO_BAJA - 4, e);
            Vec3 f = Combate.adelante(s.planoPendulo(e));
            m.translate(0, Suceso.EJE + (1 - baja) * 26, 0).rotateY((float) Math.atan2(-f.z, f.x)).rotateZ((float) Math.toRadians(Suceso.anguloPendulo(e)));
            parar(m, Suceso.BRAZO / 7.875F);
            l.deshecho = Math.max(1 - suave(6, 24, e), suave(fin, dura - 2, e));
            l.fuego = 1.5F + 0.4F * Mth.sin(e * 0.3F);
        } else if (t == Suceso.GRAN_CAMPANA) {
            cual = "gran_campana";
            float u = Mth.clamp((e - Suceso.CAMPANA_FIJA) / (Suceso.CAMPANA_CAE - Suceso.CAMPANA_FIJA), 0, 1), q = e - Suceso.CAMPANA_CAE, k = q < 0 ? 99 : q % Suceso.CAMPANA_TOCA;
            float tiembla = q < 0 ? 0 : (float) Math.exp(-k * 0.13F);
            m.translate(0, (1 - u * u) * 30 + 0.15F + (q > dura - Suceso.CAMPANA_CAE - 30 ? (float) Math.pow((q - (dura - Suceso.CAMPANA_CAE - 30)) / 30, 2) * 4 : 0), 0).rotateY((float) Math.toRadians(s.giro() + e * 0.15F))
                    .rotateX(Mth.sin(k * 0.9F) * 0.035F * tiembla).rotateZ(Mth.cos(k * 1.1F) * 0.03F * tiembla);
            float ap = q >= 0 && q < 7 ? 1 - 0.10F * Mth.sin(q / 7 * Mth.PI) : 1, ancho = 1 + Mth.sin(k * 2.2F) * 0.02F * tiembla;
            m.scale(ancho * (2 - ap), ap, ancho * (2 - ap));
            parar(m, Suceso.CAMPANA_ESCALA);
            l.deshecho = Math.max(1 - suave(2, 20, e), suave(dura - 28, dura - 2, e));
            l.fuego = 1.1F + 3.2F * (float) Math.exp(-k * 0.16F);
        } else if (t == Suceso.SECTORES) {
            cual = "aguja";
            // da vueltas entre tanda y tanda, y al final señala el único lugar seguro
            float a = 30 * ((int) s.b() + 1), g;
            float u1 = suave(0, Suceso.SECTOR_EN[0], e), u2 = suave(Suceso.SECTOR_EN[0] + 2, Suceso.SECTOR_EN[1], e), u3 = suave(Suceso.SECTOR_EN[1] + 2, Suceso.SECTOR_EN[1] + 14, e);
            g = a - 720 + u1 * 360 + u2 * 180 + u3 * 180;
            m.translate(0, 13.5F + Mth.sin(e * 0.08F) * 0.3F, 0).rotateY((float) Math.toRadians(-g)).translate(0, 0, -18.2F).rotateX((float) Math.toRadians(90)).rotateY((float) Math.toRadians(90));
            parar(m, 3.4F);
            l.deshecho = Math.max(1 - suave(0, 14, e), suave(dura - 18, dura - 2, e));
            l.fuego = 2.2F;
        } else {
            cual = "engrane";
            float d = Suceso.rodado(e), sale = suave(0, Suceso.ENGRANE_SALE - 4, e), mete = suave(dura - 16, dura, e), R = Suceso.ENGRANE_RADIO;
            Vec3 f = Combate.adelante(s.giro());
            float tr = e < Suceso.ENGRANE_SALE ? Mth.sin(e * 3.1F) * 0.06F * sale : 0;
            m.translate((float) (f.x * d) + tr, Mth.lerp(sale * (1 - mete), -R - 0.6F, R - 0.25F), (float) (f.z * d)).rotateY((float) Math.atan2(-f.z, f.x)).rotateZ(-d / R - (1 - sale) * 2.2F);
            m.rotateX(Mth.sin(e * 0.5F) * 0.02F);
            parar(m, 3.2F);
            l.fuego = 1.6F;
            l.deshecho = suave(dura - 14, dura, e) * 0.8F;
        }
        if (l.deshecho < 0.98F) {
            Malla.de(cual).dibujar(uno, l, buf);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(Suceso e) {
        return COLOR;
    }
}
