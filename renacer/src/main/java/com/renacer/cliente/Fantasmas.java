package com.renacer.cliente;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.client.event.RenderPlayerEvent;

/**
 * (Cliente) Las almas (jugadores muertos, en espectador) se ven para todos como fantasmas: su piel transparente y azulada, flotando y
 * desvaneciéndose hacia los pies, con su nombre. A los espectadores normales (administradores) no se les dibuja nada distinto.
 */
public final class Fantasmas {
    private Fantasmas() {
    }

    public static void antes(RenderPlayerEvent.Pre e) {
        PlayerEntity p = e.getPlayer();
        if (!p.isSpectator() || !DatosCliente.esAlma(p.getUUID())) {
            return;
        }
        e.setCanceled(true);
        float parcial = e.getPartialRenderTick();
        MatrixStack ms = e.getMatrixStack();
        IRenderTypeBuffer buf = e.getBuffers();
        float t = p.tickCount + parcial;
        float cuerpo = MathHelper.rotLerp(parcial, p.yBodyRotO, p.yBodyRot);
        float cabeza = MathHelper.rotLerp(parcial, p.yHeadRotO, p.yHeadRot);
        float mira = MathHelper.lerp(parcial, p.xRotO, p.xRot);
        float flota = 0.22F + MathHelper.sin(t * 0.06F) * 0.09F;
        ms.pushPose();
        ms.translate(0, flota, 0);
        ms.mulPose(Vector3f.YP.rotationDegrees(180F - cuerpo));
        float titila = 0.9F + 0.1F * MathHelper.sin(t * 0.21F) * MathHelper.sin(t * 0.13F);
        ModeloJugador.dibujar(ms, buf, Pieles.piel(p.getUUID(), p.getScoreboardName(), ""), Pieles.delgada(p.getUUID()), ModeloJugador.Postura.FANTASMA, t, 0,
                (float) Math.toRadians(MathHelper.wrapDegrees(cabeza - cuerpo)), (float) Math.toRadians(mira), e.getLight(), 0.62F, 0.88F, 1.0F,
                0.42F * titila, 0.3F, 0.13F * titila, 0.35F, 0.8F, 1.0F);
        ms.popPose();
        // su nombre
        Minecraft mc = Minecraft.getInstance();
        if (p != mc.player && p.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) < 32 * 32) {
            ms.pushPose();
            ms.translate(0, 2.25 + flota, 0);
            ms.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
            ms.scale(-0.022F, -0.022F, 0.022F);
            Matrix4f m = ms.last().pose();
            String n = new TranslationTextComponent("renacer.fantasma.nombre", p.getScoreboardName()).getString();
            float x = -mc.font.width(n) / 2F;
            mc.font.drawInBatch(n, x, 0, 0x3088E0F0, false, m, buf, true, 0, e.getLight());
            mc.font.drawInBatch(n, x, 0, 0xC0A8F4FF, false, m, buf, false, 0, Pincel.LUZ);
            ms.popPose();
        }
        if (!mc.isPaused() && p.level.random.nextFloat() < 0.12F) {
            p.level.addParticle(ParticleTypes.SOUL, p.getX() + (p.level.random.nextDouble() - 0.5) * 0.6, p.getY() + 0.2 + p.level.random.nextDouble() * 1.4,
                    p.getZ() + (p.level.random.nextDouble() - 0.5) * 0.6, 0, 0.01, 0);
        }
    }
}
