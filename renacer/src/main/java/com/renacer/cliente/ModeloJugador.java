package com.renacer.cliente;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.model.PlayerModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/**
 * (Cliente) Un jugador dibujado a mano con su piel, en tres posturas: tendido (su cuerpo donde murió), fantasma (un alma que pasa) y
 * renaciendo (sale del altar con los brazos abiertos). Encima puede llevar una silueta de luz (el cuerpo "hecho de luz").
 */
public final class ModeloJugador {
    private ModeloJugador() {
    }

    public enum Postura {
        TENDIDO, FANTASMA, RENACE
    }

    private static PlayerModel<LivingEntity> normal, delgado;

    private static PlayerModel<LivingEntity> modelo(boolean slim) {
        if (normal == null) {
            normal = new PlayerModel<>(0.0F, false);
            delgado = new PlayerModel<>(0.0F, true);
        }
        return slim ? delgado : normal;
    }

    /**
     * Pone la postura. {@code t}: tiempo en ticks (para que se mueva), {@code k}: qué tanto (0..1) va la postura de renacer (brazos abiertos
     * a brazos abajo), {@code cabezaY/cabezaX}: a dónde mira (radianes).
     */
    private static void posar(PlayerModel<LivingEntity> m, boolean slim, Postura p, float t, float k, float cabezaY, float cabezaX) {
        ModelRenderer[] todas = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        for (ModelRenderer r : todas) {
            r.xRot = 0;
            r.yRot = 0;
            r.zRot = 0;
            r.visible = true;
        }
        m.head.setPos(0, 0, 0);
        m.body.setPos(0, 0, 0);
        m.rightArm.setPos(-5, slim ? 2.5F : 2F, 0);
        m.leftArm.setPos(5, slim ? 2.5F : 2F, 0);
        m.rightLeg.setPos(-1.9F, 12, 0);
        m.leftLeg.setPos(1.9F, 12, 0);
        switch (p) {
            case TENDIDO:
                m.head.yRot = 0.45F;
                m.head.xRot = -0.1F;
                m.rightArm.zRot = 0.32F;
                m.leftArm.zRot = -0.22F;
                m.leftArm.xRot = -0.15F;
                m.rightLeg.zRot = 0.07F;
                m.leftLeg.zRot = -0.1F;
                break;
            case FANTASMA: {
                float s = MathHelper.sin(t * 0.07F);
                m.head.yRot = cabezaY;
                m.head.xRot = cabezaX;
                m.rightArm.zRot = 0.18F + s * 0.05F;
                m.leftArm.zRot = -0.18F - s * 0.05F;
                m.rightArm.xRot = -0.08F + s * 0.08F;
                m.leftArm.xRot = -0.08F - s * 0.08F;
                m.rightLeg.xRot = 0.22F + s * 0.06F;
                m.leftLeg.xRot = 0.16F - s * 0.06F;
                m.rightLeg.zRot = 0.03F;
                m.leftLeg.zRot = -0.03F;
                break;
            }
            case RENACE: {
                // de brazos abiertos al cielo (k=0) a parado normal (k=1)
                float a = 1 - k;
                float s = MathHelper.sin(t * 0.15F) * 0.04F * a;
                m.head.xRot = -0.45F * a;
                m.rightArm.zRot = (1.15F + s) * a + 0.05F;
                m.leftArm.zRot = -(1.15F + s) * a - 0.05F;
                m.rightArm.xRot = -0.35F * a;
                m.leftArm.xRot = -0.35F * a;
                m.rightLeg.zRot = 0.04F * a;
                m.leftLeg.zRot = -0.04F * a;
                break;
            }
            default:
                break;
        }
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
    }

    /**
     * Dibuja el jugador. Antes de llamar, la matriz debe estar en los pies, ya girada a donde ve (como en {@code LivingRenderer}).
     *
     * @param alfa   transparencia de la piel (0 = no se dibuja la piel)
     * @param piernas transparencia de las piernas respecto al resto (los fantasmas se desvanecen hacia abajo)
     * @param brillo silueta de luz encima (0 = nada), de color (br, bg, bb)
     */
    public static void dibujar(MatrixStack ms, IRenderTypeBuffer buf, ResourceLocation piel, boolean slim, Postura p, float t, float k, float cabezaY,
            float cabezaX, int luz, float r, float g, float b, float alfa, float piernas, float brillo, float br, float bg, float bb) {
        PlayerModel<LivingEntity> m = modelo(slim);
        posar(m, slim, p, t, k, cabezaY, cabezaX);
        ms.pushPose();
        ms.scale(-1, -1, 1);
        ms.translate(0, -1.501, 0);
        ModelRenderer[] arriba = {m.head, m.hat, m.body, m.jacket, m.rightArm, m.leftArm, m.rightSleeve, m.leftSleeve};
        ModelRenderer[] abajo = {m.rightLeg, m.leftLeg, m.rightPants, m.leftPants};
        if (alfa > 0.01F) {
            IVertexBuilder vb = buf.getBuffer(RenderType.entityTranslucent(piel));
            for (ModelRenderer q : arriba) {
                q.render(ms, vb, luz, OverlayTexture.NO_OVERLAY, Pincel.c(r), Pincel.c(g), Pincel.c(b), Pincel.c(alfa));
            }
            for (ModelRenderer q : abajo) {
                q.render(ms, vb, luz, OverlayTexture.NO_OVERLAY, Pincel.c(r), Pincel.c(g), Pincel.c(b), Pincel.c(alfa * piernas));
            }
        }
        if (brillo > 0.01F) {
            IVertexBuilder vb = buf.getBuffer(RenderType.eyes(Pincel.BLANCO));
            for (ModelRenderer q : arriba) {
                q.render(ms, vb, Pincel.LUZ, OverlayTexture.NO_OVERLAY, Pincel.c(br * brillo), Pincel.c(bg * brillo), Pincel.c(bb * brillo), 1);
            }
            for (ModelRenderer q : abajo) {
                float f = brillo * piernas;
                q.render(ms, vb, Pincel.LUZ, OverlayTexture.NO_OVERLAY, Pincel.c(br * f), Pincel.c(bg * f), Pincel.c(bb * f), 1);
            }
        }
        ms.popPose();
    }
}
