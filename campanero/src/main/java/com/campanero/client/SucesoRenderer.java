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
        if (t == Suceso.CRISTAL) {
            cristal(s, pt, ps, buf, luz);
            return;
        }
        if (t != Suceso.PENDULO && t != Suceso.GRAN_CAMPANA && t != Suceso.SECTORES && t != Suceso.ENGRANE && t != Suceso.SENTENCIA) {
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
            parar(m, Suceso.CAMPANA_ESCALA * s.a());
            l.deshecho = Math.max(1 - suave(2, 20, e), suave(dura - 28, dura - 2, e));
            l.fuego = 0.8F + 2.0F * (float) Math.exp(-k * 0.16F);
        } else if (t == Suceso.SECTORES) {
            cual = "aguja";
            // da vueltas entre tanda y tanda, y al final señala el único lugar seguro
            float a = 30 * ((int) s.b() + 1), g;
            float u1 = suave(0, Suceso.SECTOR_EN[0], e), u2 = suave(Suceso.SECTOR_EN[0] + 2, Suceso.SECTOR_EN[1], e), u3 = suave(Suceso.SECTOR_EN[1] + 2, Suceso.SECTOR_EN[1] + 14, e);
            g = a - 720 + u1 * 360 + u2 * 180 + u3 * 180;
            m.translate(0, 13.5F + Mth.sin(e * 0.08F) * 0.3F, 0).rotateY((float) Math.toRadians(-g)).translate(0, 0, -21.2F).rotateX((float) Math.toRadians(90)).rotateY((float) Math.toRadians(90));
            parar(m, 3.97F);
            l.deshecho = Math.max(1 - suave(0, 14, e), suave(dura - 18, dura - 2, e));
            l.fuego = 2.2F;
        } else if (t == Suceso.SENTENCIA) {
            cual = "aguja";
            // nace parada en la orilla, se echa tantito para atrás y se desploma; rebota apenas y se va deshaciendo clavada en la arena
            float nace = suave(0, 14, e), u = Mth.clamp((e - 15) / (Suceso.SENTENCIA_CAE - 15), 0, 1), q = e - Suceso.SENTENCIA_CAE;
            float g = q < 0 ? -7 * suave(4, 15, e) * (1 - u) + 90 * (float) Math.pow(u, 2.7) : 90 - 2.6F * (float) Math.exp(-q * 0.28F) * Math.abs(Mth.sin(q * 0.55F));
            Vec3 f = Combate.adelante(s.giro());
            m.translate(0, (1 - nace) * -16 + (q < 0 ? 0 : 0.35F), 0).rotateY((float) Math.atan2(-f.z, f.x)).rotateZ((float) Math.toRadians(-g));
            m.rotateY(Mth.sin(e * 0.9F) * 0.02F * (1 - u));
            m.scale(1, 1, 0.68F).translate(0, Suceso.SENTENCIA_LARGO, 0).rotateZ((float) Math.PI);       // con la punta hacia arriba: es la que cae
            parar(m, Suceso.SENTENCIA_LARGO / 6.19F);
            l.deshecho = Math.max(1 - nace, suave(Suceso.SENTENCIA_CAE + 8, Suceso.SENTENCIA_REVIENTA - 4, e));
            l.fuego = 1.3F + 1.2F * u + 2.2F * (q < 0 ? 0 : (float) Math.exp(-q * 0.2F));
        } else {
            cual = "engrane";
            float d = Suceso.rodado(e), sale = suave(0, Suceso.ENGRANE_SALE - 4, e), mete = suave(dura - 16, dura, e), R = Suceso.ENGRANE_RADIO;
            Vec3 f = Combate.adelante(s.giro());
            float tr = e < Suceso.ENGRANE_SALE ? Mth.sin(e * 3.1F) * 0.06F * sale : 0;
            m.translate((float) (f.x * d) + tr, Mth.lerp(sale * (1 - mete), -R - 0.6F, R - 0.25F), (float) (f.z * d)).rotateY((float) Math.atan2(-f.z, f.x)).rotateZ(-d / R - (1 - sale) * 2.2F);
            m.rotateX(Mth.sin(e * 0.5F) * 0.02F);
            parar(m, 3.81F);
            l.fuego = 1.6F;
            l.deshecho = suave(dura - 14, dura, e) * 0.8F;
        }
        if (l.deshecho < 0.98F) {
            Malla.de(cual).dibujar(uno, l, buf);
        }
    }

    private static final ResourceLocation VIDRIO = new ResourceLocation(CampaneroMod.MODID, "textures/epocas/cristal.png"), VIDRIO_LUZ = new ResourceLocation(CampaneroMod.MODID, "textures/epocas/cristal_luz.png");
    private final Matrix4f[] piezas = new Matrix4f[20];

    /** A qué altura flota la campana de cristal (baja del cielo al aparecer). */
    static float flota(Suceso s, float e) {
        float k = 1 - suave(s.a() * 2.5F, 20 + s.a() * 2.5F, e);
        return 0.75F + k * k * 26 + Mth.sin(e * 0.07F + s.a() * 2) * 0.10F;
    }

    /** Una campana de cristal: cada golpe le arranca seis pedazos. */
    private void cristal(Suceso s, float pt, PoseStack ps, MultiBufferSource buf, int luz) {
        float e = s.tickCount + pt;
        boolean roto = (s.estado() & Suceso.ROTO) != 0, lista = s.prendio >= 0 && (s.estado() & Suceso.PRENDIDO) != 0;
        Malla.Luces l = luces(ps, luz);
        l.color = VIDRIO;
        l.brillo = VIDRIO_LUZ;
        float ult = -1;
        for (int c : s.cuando) {
            ult = Math.max(ult, c);
        }
        float q = ult < 0 ? 99 : e - ult;
        l.fuego = roto ? 1.6F : lista ? 1.5F + 0.5F * Mth.sin(e * 0.35F) + 2.4F * (float) Math.exp(-q * 0.3F) : 0.30F;
        l.golpe = ult < 0 ? 0 : 0.7F * (float) Math.exp(-q * 0.45F);
        if (lista || roto) {
            // la que toca brilla en oro: en el mundo de plata es lo único con color
            l.r = 1.5F;
            l.g = 1.0F;
            l.b = 0.42F;
        } else {
            l.r = 0.55F;
            l.g = 0.7F;
        }
        float fin = (s.estado() & Suceso.APAGADO) != 0 ? 1 : 0;
        Matrix4f base = new Matrix4f(ps.last().pose()).translate(0, flota(s, e), 0).rotateY((float) Math.toRadians(-s.giro() + e * 0.4F));
        float me = (float) Math.exp(-q * 0.10F) * Mth.sin(q * 0.55F) * 0.22F + Mth.sin(e * 0.06F + s.a()) * 0.03F;
        base.translate(0, 3.3F, 0).rotateX(me).translate(0, -3.3F, 0);
        parar(base, 2.25F);
        for (int i = 0; i < 20; i++) {
            Matrix4f m = piezas[i] == null ? piezas[i] = new Matrix4f() : piezas[i];
            m.set(base);
            if (i < 2) {
                // el marco y la luz de adentro: se van al final
                float k = roto ? Mth.clamp((e - s.cuando[2]) / 16F, 0, 1) : 0;
                if (i == 1) {
                    m.translate(0, 1, 0).scale(Math.max(0.001F, (lista ? 1.0F + 0.14F * Mth.sin(e * 0.5F) : 0.55F) * (roto ? 1 + 2.5F * k : 1) * (k >= 0.6F ? 0.001F : 1))).translate(0, -1, 0);
                } else if (k > 0) {
                    m.translate(0, 1, 0).rotateZ(k * 1.3F).scale(Math.max(0.001F, 1 - k * k)).translate(0, -1, 0);
                }
                continue;
            }
            int j = i - 2, tanda = (j * 7 % 18) / 6;
            if (s.cuando[tanda] < 0) {
                continue;
            }
            float u = e - s.cuando[tanda], a = (float) ((j / 2 + 0.5) / 9 * Math.PI * 2), y = 1.5F - (j % 2 == 0 ? 13.5F : 5F) / 16F, r = 7.5F / 16F;
            float x = Mth.sin(a), z = -Mth.cos(a), v = 0.055F + 0.02F * (j % 5), g = u * u * 0.0032F;
            float esc = Math.max(0.001F, 1 - Mth.clamp((u - 12) / 16F, 0, 1));
            m.translate(x * (r + v * u), y - u * 0.035F + g, z * (r + v * u)).rotateY(u * 0.10F * (j % 3 - 1)).rotateX(u * (0.12F + 0.03F * (j % 4))).scale(esc).translate(-x * r, -y, -z * r);
        }
        if (fin > 0 && !roto) {
            l.deshecho = suave(0, 20, apagada(s, e));
        }
        if (l.deshecho < 0.98F) {
            Malla.de("cristal").dibujar(piezas, l, buf);
        }
    }

    private static final java.util.Map<Suceso, Float> APAGADAS = new java.util.WeakHashMap<>();

    /** Hace cuánto se apagó. */
    private static float apagada(Suceso s, float e) {
        return e - APAGADAS.computeIfAbsent(s, k -> e);
    }

    @Override
    public ResourceLocation getTextureLocation(Suceso e) {
        return COLOR;
    }
}
