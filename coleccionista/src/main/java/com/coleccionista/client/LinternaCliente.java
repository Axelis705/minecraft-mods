package com.coleccionista.client;

import com.coleccionista.registry.ModRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * (Cliente) El haz de la linterna del cuarto de las muñecas (9-dic-2026): un cono de luz tenue que sale de la linterna hacia donde ve quien
 * la lleva y se corta en la primera pared. Lo ven todos (los vendados no ven nada de todos modos: es para el guía y para quien mira o
 * graba). La luz de verdad (la que alumbra los bloques) la pone el servidor.
 */
public final class LinternaCliente {
    private static final ResourceLocation BLANCO = com.axeliscore.plat.client.Draw.BLANCO;
    private static final int LADOS = 16, TRAMOS = 7;
    private static final double LARGO = 7.5, BOCA = 0.07, ABRE = 0.19;

    private LinternaCliente() {
    }

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener(LinternaCliente::dibujar);
    }

    private static boolean trae(Player p) {
        return p.getMainHandItem().is(ModRegistry.LINTERNA.get()) || p.getOffhandItem().is(ModRegistry.LINTERNA.get());
    }

    private static void dibujar(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        float pt = e.getPartialTick();
        Vec3 cam = e.getCamera().getPosition();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        RenderType rt = null;
        VertexConsumer vc = null;
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        for (Player p : mc.level.players()) {
            if (p.isSpectator() || p.isInvisible() || !trae(p) || p.distanceToSqr(cam) > 64 * 64) {
                continue;
            }
            Vec3 dir = p.getViewVector(pt).normalize();
            Vec3 arriba = Math.abs(dir.y) > 0.97 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 der = dir.cross(arriba).normalize();
            Vec3 up = der.cross(dir).normalize();
            Vec3 o;
            boolean primera = p == mc.player && mc.options.getCameraType().isFirstPerson();
            int lado = p.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT ? -1 : 1;
            if (primera) {
                // en primera persona: del vidrio de la linterna (abajo a la derecha de la vista: ver el "display" en linterna.py)
                o = cam.add(dir.scale(0.66)).add(der.scale(0.26 * lado)).add(up.scale(-0.25));
            } else {
                // en tercera persona: del vidrio, con el brazo apuntando al frente (pose "linterna" de jugador_roles): a la altura del
                // pecho alto, casi un bloque al frente y un poquito hacia el lado de la mano que la lleva
                Vec3 pos = p.getPosition(pt);
                float yaw = (float) Math.toRadians(net.minecraft.util.Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot));
                Vec3 frente = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
                Vec3 derecha = frente.cross(new Vec3(0, 1, 0));
                o = pos.add(0, p.getBbHeight() * 0.667, 0).add(frente.scale(0.95)).add(derecha.scale(0.1 * lado));
            }
            // se corta en la primera pared
            var hit = mc.level.clip(new ClipContext(o, o.add(dir.scale(LARGO)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p));
            double largo = hit.getType() == HitResult.Type.MISS ? LARGO : Math.max(0.4, hit.getLocation().distanceTo(o));
            if (rt == null) {
                rt = RenderType.beaconBeam(BLANCO, true);
                vc = buf.getBuffer(rt);
            }
            cono(vc, ps, o, dir, der, up, largo, primera);
        }
        if (rt != null) {
            buf.endBatch(rt);
        }
        ps.popPose();
    }

    /** El cono: anillos del largo del haz, cada vez más anchos y más tenues (blanco cálido). */
    private static void cono(VertexConsumer vc, PoseStack ps, Vec3 o, Vec3 dir, Vec3 der, Vec3 up, double largo, boolean primera) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        double tiembla = 1 + Math.sin(System.currentTimeMillis() / 90.0) * 0.015;
        for (int t = 0; t < TRAMOS; t++) {
            double d0 = largo * t / TRAMOS, d1 = largo * (t + 1) / TRAMOS;
            double r0 = (BOCA + d0 * ABRE) * tiembla, r1 = (BOCA + d1 * ABRE) * tiembla;
            // más fuerte cerca de la linterna; en primera persona, más tenue (si no, tapa la vista)
            float f = primera ? 0.55F : 1F;
            int a0 = (int) (70 * f * Math.pow(1 - (double) t / TRAMOS, 1.6)), a1 = (int) (70 * f * Math.pow(1 - (double) (t + 1) / TRAMOS, 1.6));
            for (int k = 0; k < LADOS; k++) {
                double g0 = Math.PI * 2 * k / LADOS, g1 = Math.PI * 2 * (k + 1) / LADOS;
                Vec3 p00 = punto(o, dir, der, up, d0, r0, g0), p01 = punto(o, dir, der, up, d0, r0, g1);
                Vec3 p10 = punto(o, dir, der, up, d1, r1, g0), p11 = punto(o, dir, der, up, d1, r1, g1);
                // las dos caras (el haz se ve por dentro y por fuera)
                v(vc, m, n, p00, a0);
                v(vc, m, n, p10, a1);
                v(vc, m, n, p11, a1);
                v(vc, m, n, p01, a0);
                v(vc, m, n, p01, a0);
                v(vc, m, n, p11, a1);
                v(vc, m, n, p10, a1);
                v(vc, m, n, p00, a0);
            }
        }
    }

    private static Vec3 punto(Vec3 o, Vec3 dir, Vec3 der, Vec3 up, double d, double r, double g) {
        return o.add(dir.scale(d)).add(der.scale(Math.cos(g) * r)).add(up.scale(Math.sin(g) * r));
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 p, int a) {
        vc.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(255, 236, 190, Math.max(0, a)).uv(0.5F, 0.5F).uv2(0xF000F0)
                .normal(n, 0, 1, 0).endVertex();
    }
}
