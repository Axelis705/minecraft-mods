package com.renacer.cliente;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.renacer.red.MsgFantasmas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.TickEvent;

import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * (Cliente) Las almas (jugadores muertos, en espectador) se ven como fantasmas: su piel pintada de azul, transparente, flotando y
 * desvaneciéndose hacia los pies, con un brillo suave (se ven de noche) y su nombre encima.
 * <p>
 * Minecraft no le manda a los vivos los jugadores que están en espectador: a ellos el servidor les dice dónde anda cada alma
 * ({@link MsgFantasmas}, 10 veces por segundo) y aquí se dibujan al final del mundo ({@link #dibujar}), moviéndose suave entre un aviso y
 * otro. A otros espectadores sí les llega el jugador y se dibuja en su lugar ({@link #antes}). A los espectadores normales
 * (administradores) no se les dibuja nada distinto.
 */
public final class Fantasmas {
    private Fantasmas() {
    }

    /** Color de la piel (azul), cuánto se transparenta, cuánto se borran las piernas y el brillo de encima (y su color). */
    private static final float R = 0.42F, G = 0.7F, B = 1.0F, ALFA = 0.6F, PIERNAS = 0.3F, BRILLO = 0.2F, BR = 0.25F, BG = 0.55F, BB = 1.0F;
    /** Luz mínima (de bloque) con la que se dibujan: brillan un poco y se ven en lo oscuro. */
    private static final int LUZ_MIN = 10;

    /** Un alma que el servidor dijo que anda cerca. */
    private static final class Fantasma {
        UUID id, piel;
        String nombre = "";
        /** Dónde estaba el tick pasado, dónde está y a dónde va (lo último que dijo el servidor). */
        double x0, y0, z0, x1, y1, z1, tx, ty, tz;
        float giro0, giro1, tgiro, cuerpo0, cuerpo1, mira0, mira1, tmira;
        /** Aparece y se desvanece poco a poco. */
        float alfa0, alfa1;
        boolean fuera;
        int edad;
    }

    private static final Map<UUID, Fantasma> VISTOS = new LinkedHashMap<>();

    // ------------------------------------------------------------------ lo que manda el servidor

    public static void recibir(MsgFantasmas m) {
        Set<UUID> llegan = new HashSet<>();
        for (MsgFantasmas.Entrada e : m.lista) {
            llegan.add(e.id);
            Fantasma f = VISTOS.get(e.id);
            boolean nuevo = f == null || f.fuera && f.alfa1 <= 0.02F;
            if (f == null) {
                f = new Fantasma();
                f.id = e.id;
                VISTOS.put(e.id, f);
            }
            double lejos = (f.x1 - e.x) * (f.x1 - e.x) + (f.y1 - e.y) * (f.y1 - e.y) + (f.z1 - e.z) * (f.z1 - e.z);
            if (nuevo || lejos > 16 * 16) {
                // recién llega (o saltó lejos): aparece ahí mismo, sin cruzar volando
                f.x0 = f.x1 = e.x;
                f.y0 = f.y1 = e.y;
                f.z0 = f.z1 = e.z;
                f.giro0 = f.giro1 = f.cuerpo0 = f.cuerpo1 = e.giro;
                f.mira0 = f.mira1 = e.mira;
            }
            f.tx = e.x;
            f.ty = e.y;
            f.tz = e.z;
            f.tgiro = e.giro;
            f.tmira = e.mira;
            f.piel = e.piel;
            f.nombre = e.nombre;
            f.fuera = false;
        }
        for (Fantasma f : VISTOS.values()) {
            if (!llegan.contains(f.id)) {
                f.fuera = true;
            }
        }
    }

    public static void olvidar() {
        VISTOS.clear();
    }

    /** Cuántos fantasmas se ven ahora (para las pruebas). */
    public static int cuantos() {
        int n = 0;
        for (Fantasma f : VISTOS.values()) {
            n += f.fuera ? 0 : 1;
        }
        return n;
    }

    /** ¿Se está viendo el fantasma de este nombre? (para las pruebas). */
    public static boolean veo(String nombre) {
        for (Fantasma f : VISTOS.values()) {
            if (!f.fuera && f.alfa1 > 0.5F && f.nombre.equals(nombre)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ cada tick: se acercan a donde van

    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            VISTOS.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        Iterator<Fantasma> it = VISTOS.values().iterator();
        while (it.hasNext()) {
            Fantasma f = it.next();
            f.edad++;
            f.x0 = f.x1;
            f.y0 = f.y1;
            f.z0 = f.z1;
            f.x1 += (f.tx - f.x1) * 0.45;
            f.y1 += (f.ty - f.y1) * 0.45;
            f.z1 += (f.tz - f.z1) * 0.45;
            f.giro0 = f.giro1;
            f.giro1 += MathHelper.wrapDegrees(f.tgiro - f.giro1) * 0.45F;
            f.mira0 = f.mira1;
            f.mira1 += (f.tmira - f.mira1) * 0.45F;
            // el cuerpo sigue a la cabeza, como en los jugadores: nunca se queda más de 50° atrás
            f.cuerpo0 = f.cuerpo1;
            float dif = MathHelper.wrapDegrees(f.giro1 - f.cuerpo1);
            if (Math.abs(dif) > 50F) {
                f.cuerpo1 += dif - Math.signum(dif) * 50F;
            }
            f.cuerpo1 += MathHelper.wrapDegrees(f.giro1 - f.cuerpo1) * 0.08F;
            f.alfa0 = f.alfa1;
            f.alfa1 = MathHelper.clamp(f.alfa1 + (f.fuera ? -0.1F : 0.1F), 0F, 1F);
            if (f.fuera && f.alfa1 <= 0F) {
                it.remove();
                continue;
            }
            if (!f.fuera && mc.level.getPlayerByUUID(f.id) == null) {
                if (mc.level.random.nextFloat() < 0.3F) {
                    mc.level.addParticle(ParticleTypes.SOUL, f.x1 + (mc.level.random.nextDouble() - 0.5) * 0.6, f.y1 + 0.2 + mc.level.random.nextDouble() * 1.4,
                            f.z1 + (mc.level.random.nextDouble() - 0.5) * 0.6, 0, 0.01, 0);
                }
                // de cerca, de vez en cuando se oye un susurro (más o menos cada 8 segundos)
                if (mc.player != null && f.alfa1 > 0.5F && mc.player.distanceToSqr(f.x1, f.y1, f.z1) < 10 * 10 && mc.level.random.nextInt(160) == 0) {
                    mc.level.playLocalSound(f.x1, f.y1 + 1, f.z1, SoundEvents.SOUL_ESCAPE, SoundCategory.PLAYERS, 0.35F,
                            0.55F + mc.level.random.nextFloat() * 0.35F, false);
                }
            }
        }
    }

    // ------------------------------------------------------------------ dibujar

    /** Los fantasmas que mandó el servidor, al final del mundo (con el fondo ya dibujado: las paredes los tapan). */
    public static void dibujar(RenderWorldLastEvent e) {
        if (VISTOS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        float pt = e.getPartialTicks();
        Vector3d cam = mc.gameRenderer.getMainCamera().getPosition();
        IRenderTypeBuffer.Impl buf = mc.renderBuffers().bufferSource();
        MatrixStack ms = e.getMatrixStack();
        // la misma luz que usa el mundo para las criaturas (otro dibujo pudo cambiarla)
        if (mc.level.effects().constantAmbientLight()) {
            net.minecraft.client.renderer.RenderHelper.setupNetherLevel(ms.last().pose());
        } else {
            net.minecraft.client.renderer.RenderHelper.setupLevel(ms.last().pose());
        }
        boolean algo = false;
        for (Fantasma f : VISTOS.values()) {
            if (mc.level.getPlayerByUUID(f.id) != null) {
                // a este jugador sí lo tengo (soy espectador): se dibuja en antes()
                continue;
            }
            float alfa = MathHelper.lerp(pt, f.alfa0, f.alfa1);
            if (alfa <= 0.01F) {
                continue;
            }
            double x = MathHelper.lerp(pt, f.x0, f.x1), y = MathHelper.lerp(pt, f.y0, f.y1), z = MathHelper.lerp(pt, f.z0, f.z1);
            double d2 = (x - cam.x) * (x - cam.x) + (y - cam.y) * (y - cam.y) + (z - cam.z) * (z - cam.z);
            if (d2 > 128 * 128) {
                continue;
            }
            float giro = MathHelper.rotLerp(pt, f.giro0, f.giro1), cuerpo = MathHelper.rotLerp(pt, f.cuerpo0, f.cuerpo1);
            float mira = MathHelper.lerp(pt, f.mira0, f.mira1);
            int luz = WorldRenderer.getLightColor(mc.level, new BlockPos(x, y + 1, z));
            ms.pushPose();
            ms.translate(x - cam.x, y - cam.y, z - cam.z);
            figura(ms, buf, f.piel, f.nombre, f.edad + pt, cuerpo, giro, mira, luz, alfa, d2 < 32 * 32);
            ms.popPose();
            algo = true;
        }
        if (algo) {
            buf.endBatch();
        }
    }

    /** Un alma que sí me llega como jugador (porque yo también estoy en espectador, o soy yo en tercera persona). */
    public static void antes(RenderPlayerEvent.Pre e) {
        PlayerEntity p = e.getPlayer();
        if (!p.isSpectator() || !DatosCliente.esAlma(p.getUUID())) {
            return;
        }
        e.setCanceled(true);
        float parcial = e.getPartialRenderTick();
        float cuerpo = MathHelper.rotLerp(parcial, p.yBodyRotO, p.yBodyRot);
        float cabeza = MathHelper.rotLerp(parcial, p.yHeadRotO, p.yHeadRot);
        float mira = MathHelper.lerp(parcial, p.xRotO, p.xRot);
        Minecraft mc = Minecraft.getInstance();
        boolean nombre = p != mc.player && p.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) < 32 * 32;
        figura(e.getMatrixStack(), e.getBuffers(), p.getUUID(), p.getScoreboardName(), p.tickCount + parcial, cuerpo, cabeza, mira, e.getLight(), 1F, nombre);
        if (!mc.isPaused() && p.level.random.nextFloat() < 0.12F) {
            p.level.addParticle(ParticleTypes.SOUL, p.getX() + (p.level.random.nextDouble() - 0.5) * 0.6, p.getY() + 0.2 + p.level.random.nextDouble() * 1.4,
                    p.getZ() + (p.level.random.nextDouble() - 0.5) * 0.6, 0, 0.01, 0);
        }
    }

    /**
     * El fantasma, con la matriz en sus pies: flota subiendo y bajando, gira hacia donde va su cuerpo, su piel en azul que titila y, si
     * {@code conNombre}, "Alma de X" encima. {@code alfa}: qué tanto se ve (aparece y se desvanece).
     */
    private static void figura(MatrixStack ms, IRenderTypeBuffer buf, UUID piel, String nombre, float t, float cuerpo, float cabeza, float mira, int luz,
            float alfa, boolean conNombre) {
        float flota = 0.22F + MathHelper.sin(t * 0.06F) * 0.09F;
        float titila = 0.9F + 0.1F * MathHelper.sin(t * 0.21F) * MathHelper.sin(t * 0.13F);
        int brilla = LightTexture.pack(Math.max(LightTexture.block(luz), LUZ_MIN), LightTexture.sky(luz));
        ms.pushPose();
        ms.translate(0, flota, 0);
        ms.mulPose(Vector3f.YP.rotationDegrees(180F - cuerpo));
        ModeloJugador.dibujar(ms, buf, Pieles.piel(piel, nombre, ""), Pieles.delgada(piel), ModeloJugador.Postura.FANTASMA, t, 0,
                (float) Math.toRadians(MathHelper.wrapDegrees(cabeza - cuerpo)), (float) Math.toRadians(mira), brilla, R, G, B, ALFA * titila * alfa, PIERNAS,
                BRILLO * titila * alfa, BR, BG, BB);
        ms.popPose();
        if (!conNombre || nombre.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ms.pushPose();
        ms.translate(0, 2.25 + flota, 0);
        ms.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        ms.scale(-0.022F, -0.022F, 0.022F);
        Matrix4f m = ms.last().pose();
        String n = new TranslationTextComponent("renacer.fantasma.nombre", nombre).getString();
        float x = -mc.font.width(n) / 2F;
        int a1 = Math.max(4, (int) (0x30 * alfa)), a2 = Math.max(4, (int) (0xC0 * alfa));
        mc.font.drawInBatch(n, x, 0, (a1 << 24) | 0x88E0F0, false, m, buf, true, 0, brilla);
        mc.font.drawInBatch(n, x, 0, (a2 << 24) | 0xA8F4FF, false, m, buf, false, 0, Pincel.LUZ);
        ms.popPose();
    }
}
