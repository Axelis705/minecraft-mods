package com.cajitamusical.client;

import com.cajitamusical.Regalo;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Quaternionf;

import static com.cajitamusical.client.Malla.*;

/** La cajita: madera oscura tallada, cantos dorados, terciopelo adentro y la pareja bailando sobre un disco. Atrás (bisagra) = +Z. */
final class CajaModelo {
    private CajaModelo() {
    }

    static final float AN = 5.6F, FO = 4.4F, ALTO = 6.2F;

    /** @param tapa 0 cerrada a 1 abierta; {@code giro} del disco en grados; {@code calor} 0..1 = luz de adentro */
    static void dibujar(PoseStack ps, MultiBufferSource buf, int luz, float tapa, float giro, float calor, float t) {
        Malla m = new Malla(buf.getBuffer(tipo()), ps, luz);
        // patitas
        for (int i = 0; i < 4; i++) {
            float x = (i & 1) == 0 ? -AN + 0.9F : AN - 0.9F, z = (i & 2) == 0 ? -FO + 0.9F : FO - 0.9F;
            m.cubo(ORO, x - 0.65F, 0, z - 0.65F, x + 0.65F, 0.5F, z + 0.65F);
            m.cubo(ORO, x - 0.45F, 0.5F, z - 0.45F, x + 0.45F, 0.95F, z + 0.45F);
        }
        // zócalo en escalones
        m.cubo(MADERA, -AN - 0.35F, 0.8F, -FO - 0.35F, AN + 0.35F, 1.35F, FO + 0.35F);
        m.cubo(ORO, -AN - 0.18F, 1.35F, -FO - 0.18F, AN + 0.18F, 1.55F, FO + 0.18F);
        // paredes
        float g = 0.6F, y0 = 1.55F, y1 = ALTO - 0.35F;
        m.lleno(TALLADA, -AN, y0, -FO, AN, y1, -FO + g);
        m.lleno(TALLADA, -AN, y0, FO - g, AN, y1, FO);
        m.lleno(TALLADA, -AN, y0, -FO + g, -AN + g, y1, FO - g);
        m.lleno(TALLADA, AN - g, y0, -FO + g, AN, y1, FO - g);
        // marquitos dorados alrededor de cada panel y columnas en las esquinas
        for (int s = -1; s <= 1; s += 2) {
            float z = s * (FO + 0.02F);
            m.cubo(ORO, -AN + 1.0F, y0 + 0.35F, z - 0.07F, AN - 1.0F, y0 + 0.52F, z + 0.07F);
            m.cubo(ORO, -AN + 1.0F, y1 - 0.52F, z - 0.07F, AN - 1.0F, y1 - 0.35F, z + 0.07F);
            m.cubo(ORO, -AN + 0.95F, y0 + 0.35F, z - 0.07F, -AN + 1.12F, y1 - 0.35F, z + 0.07F);
            m.cubo(ORO, AN - 1.12F, y0 + 0.35F, z - 0.07F, AN - 0.95F, y1 - 0.35F, z + 0.07F);
            float x = s * (AN + 0.02F);
            m.cubo(ORO, x - 0.07F, y0 + 0.35F, -FO + 1.0F, x + 0.07F, y0 + 0.52F, FO - 1.0F);
            m.cubo(ORO, x - 0.07F, y1 - 0.52F, -FO + 1.0F, x + 0.07F, y1 - 0.35F, FO - 1.0F);
        }
        for (int i = 0; i < 4; i++) {
            float x = (i & 1) == 0 ? -AN : AN, z = (i & 2) == 0 ? -FO : FO;
            m.cubo(ORO, x - 0.38F, y0, z - 0.38F, x + 0.38F, y0 + 0.5F, z + 0.38F);
            m.cubo(ORO, x - 0.24F, y0 + 0.5F, z - 0.24F, x + 0.24F, y1 - 0.4F, z + 0.24F);
            m.cubo(ORO, x - 0.38F, y1 - 0.4F, z - 0.38F, x + 0.38F, y1, z + 0.38F);
        }
        // el borde de arriba, dorado (hueco)
        float o = 0.22F;
        m.cubo(ORO, -AN - o, y1, -FO - o, AN + o, ALTO, -FO + g);
        m.cubo(ORO, -AN - o, y1, FO - g, AN + o, ALTO, FO + o);
        m.cubo(ORO, -AN - o, y1, -FO + g, -AN + g, ALTO, FO - g);
        m.cubo(ORO, AN - g, y1, -FO + g, AN + o, ALTO, FO - g);
        corazon(m, 0, 4.15F, -FO - 0.32F, 0.34F, 0.34F);
        // la manivela, a un lado
        ps.pushPose();
        ps.translate((AN + 0.1F) / 16, 3.7F / 16, 0);
        m.cubo(ORO, 0, -0.55F, -0.55F, 0.25F, 0.55F, 0.55F);
        ps.mulPose(new Quaternionf().rotationX((float) Math.toRadians(-giro * 2)));
        m.cubo(ORO, 0.2F, -0.2F, -0.2F, 1.1F, 0.2F, 0.2F);
        m.cubo(ORO, 0.85F, -0.2F, -0.2F, 1.15F, 1.9F, 0.2F);
        m.cubo(CREMA, 1.0F, 1.45F, -0.32F, 2.1F, 2.05F, 0.32F);
        ps.popPose();

        if (tapa > 0.001F) {
            // adentro alumbra: del terciopelo y del disco
            int dentro = LightTexture.pack(Math.max(LightTexture.block(luz), Math.round(4 + 10 * calor)), LightTexture.sky(luz));
            m.luz = dentro;
            float f = 3.0F;
            m.lleno(TERCIOPELO, -AN + g, f - 0.2F, -FO + g, AN - g, f, FO - g);
            m.cubo(TERCIOPELO, -AN + g, f, -FO + g, AN - g, y1, -FO + g + 0.08F);
            m.cubo(TERCIOPELO, -AN + g, f, FO - g - 0.08F, AN - g, y1, FO - g);
            m.cubo(TERCIOPELO, -AN + g, f, -FO + g, -AN + g + 0.08F, y1, FO - g);
            m.cubo(TERCIOPELO, AN - g - 0.08F, f, -FO + g, AN - g, y1, FO - g);
            // el disco sube un poco al abrirse
            float d = f + 0.3F + 2.3F * com.cajitamusical.Tiempos.suave(0.25F, 1F, tapa);
            m.cubo(ORO, -0.6F, f, -0.6F, 0.6F, d, 0.6F);
            ps.pushPose();
            ps.mulPose(new Quaternionf().rotationY((float) Math.toRadians(giro)));
            for (int i = 0; i < 4; i++) {
                // un disco hecho de cuatro barras cruzadas
                ps.pushPose();
                ps.mulPose(new Quaternionf().rotationY((float) Math.toRadians(i * 45)));
                float e = i * 0.004F;
                m.cubo(ORO, -3.15F, d, -1.31F, 3.15F, d + 0.34F + e, 1.31F);
                m.cubo(CREMA, -2.8F, d + 0.34F, -1.16F, 2.8F, d + 0.46F + e, 1.16F);
                ps.popPose();
            }
            ps.translate(0, (d + 0.46F) / 16, 0);
            pareja(ps, buf, LightTexture.pack(Math.max(LightTexture.block(luz), Math.round(6 + 9 * calor)), LightTexture.sky(luz)), t);
            ps.popPose();
        }

        // la tapa, con la bisagra atrás
        m = new Malla(buf.getBuffer(tipo()), ps, luz);
        ps.pushPose();
        ps.translate(0, ALTO / 16, (FO + 0.1F) / 16);
        ps.mulPose(new Quaternionf().rotationX((float) Math.toRadians(106 * tapa)));
        float D = 2 * FO + 0.1F, L = AN + o;
        m.cubo(ORO, -L, 0.02F, -D - o, L, 0.32F, o - 0.1F);
        m.lleno(TALLADA, -AN, 0.32F, -D, AN, 1.25F, -0.1F);
        m.cubo(ORO, -AN - 0.08F, 1.2F, -D - 0.08F, AN + 0.08F, 1.38F, 0);
        m.cubo(MADERA, -AN + 0.45F, 1.38F, -D + 0.45F, AN - 0.45F, 1.95F, -0.55F);
        m.lleno(FILIGRANA, -AN + 1.0F, 1.95F, -D + 0.95F, AN - 1.0F, 2.3F, -1.05F);
        for (int i = 0; i < 4; i++) {
            float x = (i & 1) == 0 ? -AN : AN, z = (i & 2) == 0 ? -D : -0.1F;
            m.cubo(ORO, x - 0.34F, 0.3F, z - 0.34F, x + 0.34F, 1.42F, z + 0.34F);
        }
        corazonAcostado(m, 0, 2.3F, -D / 2 - 0.05F, 0.40F);
        // por dentro: marco, espejo y la fecha
        m.luz = LightTexture.pack(Math.max(LightTexture.block(luz), Math.round(12 * calor * tapa)), LightTexture.sky(luz));
        m.lleno(TERCIOPELO, -AN + 0.5F, -0.03F, -D + 0.5F, AN - 0.5F, 0.02F, -0.6F);
        m.cubo(ORO, -3.9F, -0.12F, -D + 2.35F, 3.9F, -0.03F, -1.3F);
        m.lleno(ESPEJO, -3.7F, -0.15F, -D + 2.55F, 3.7F, -0.12F, -1.5F);
        String fecha = Regalo.fecha();
        if (tapa > 0.05F && !fecha.isEmpty()) {
            Font fu = Minecraft.getInstance().font;
            ps.pushPose();
            ps.translate(0, -0.05F / 16, (-D + 1.45F) / 16);
            ps.mulPose(new Quaternionf().rotationX((float) Math.toRadians(-90)));
            float e = Math.min(0.0075F, 0.42F / Math.max(1, fu.width(fecha)));
            ps.scale(-e, -e, e);
            ps.mulPose(new Quaternionf().rotationZ((float) Math.PI));
            ps.mulPose(new Quaternionf().rotationY((float) Math.PI));
            fu.drawInBatch(fecha, -fu.width(fecha) / 2F, -4, 0xFFE7C176, false, ps.last().pose(), buf, Font.DisplayMode.POLYGON_OFFSET, 0, m.luz);
            ps.popPose();
        }
        ps.popPose();
    }

    /** Un corazón de cubitos dorados, de pie (mira hacia -Z). */
    private static void corazon(Malla m, float x, float y, float z, float c, float f) {
        String[] d = {".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."};
        for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 7; j++) {
                if (d[i].charAt(j) == '#') {
                    float a = x + (j - 3.5F) * c, b = y + (2.5F - i) * c;
                    m.cubo(ORO, a, b, z, a + c, b + c, z + f);
                }
            }
        }
    }

    private static void corazonAcostado(Malla m, float x, float y, float z, float c) {
        String[] d = {".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."};
        for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 7; j++) {
                if (d[i].charAt(j) == '#') {
                    float a = x + (j - 3.5F) * c, b = z + (2.5F - i) * c;
                    m.cubo(ORO, a, y, b, a + c, y + 0.28F, b + c);
                }
            }
        }
    }

    /** Los dos bailando: frente a frente, una mano en la cintura o el hombro y la otra unida a un lado, con un vaivén. */
    static void pareja(PoseStack ps, MultiBufferSource buf, int luz, float t) {
        float e = 0.168F, v = (float) Math.sin(t * 1.9F);
        for (int i = 0; i < 2; i++) {
            Postura p = Postura.quieta();
            float s = i == 0 ? 1 : -1;
            p.cabezaX = i == 0 ? -9 : 9;
            p.cabezaZ = 5 * v * s;
            p.troncoZ = 3.5F * v * s;
            p.lado = 0.5F * v * s;
            // la mano unida: la derecha de ella con la izquierda de él
            if (i == 0) {
                p.bdX = 62;
                p.bdZ = 48;
                p.codoD = 12;
                p.biX = 74;
                p.biZ = -6;
                p.codoI = 22;
                p.piX = -10 - 5 * v;
                p.rodI = 16;
            } else {
                p.biX = 62;
                p.biZ = 48;
                p.codoI = 12;
                p.bdX = 50;
                p.bdZ = -12;
                p.codoD = 40;
                p.pdX = 6 + 4 * v;
                p.rodD = 8;
            }
            ps.pushPose();
            ps.mulPose(new Quaternionf().rotationY(i == 0 ? 0 : (float) Math.PI));
            ps.translate(0, 0, -0.074F);
            float a = i == 0 ? e * 0.95F : e;
            ps.scale(a, a, a);
            Imagenes.persona(i).dibujar(ps, buf, p, luz);
            ps.popPose();
        }
    }
}
