package com.spiritlings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.spiritlings.espiritu.Espiritin;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * El jinete se mueve CON su dragón: cuando el adulto se ladea en una curva, apunta la nariz al subir o en picada, o sube y baja con cada
 * aletazo, el jugador que va en la silla se ladea, se inclina y rebota igual (girando alrededor de su asiento). Sin esto el jugador
 * se quedaba tieso y derecho mientras el dragón se movía debajo: parecía pegado con cinta. Los números los deja el propio dragón cada
 * cuadro ({@link Espiritin#jineteCabecea} y compañía); aquí solo se aplican al dibujar al jugador.
 */
public final class JineteCliente {
    private JineteCliente() {
    }

    /** A quiénes se les empujó el dibujo (para sacarlo después, y solo a ellos). */
    private static final Set<Integer> MOVIDOS = ConcurrentHashMap.newKeySet();

    public static void init() {
        //#if MC >= 26.1
        //$$ net.minecraftforge.client.event.RenderAvatarEvent.Pre.BUS.addListener(JineteCliente::antes26);
        //$$ net.minecraftforge.client.event.RenderAvatarEvent.Post.BUS.addListener(JineteCliente::despues26);
        //#else
        // al final de todos y sin los cancelados (si otro mod cancela el dibujo del jugador, no llega el "después")
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, false,
                net.minecraftforge.client.event.RenderPlayerEvent.Pre.class, e -> antes(e.getEntity().getId(), e.getPoseStack()));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, false,
                net.minecraftforge.client.event.RenderPlayerEvent.Post.class, e -> despues(e.getEntity().getId(), e.getPoseStack()));
        //#endif
    }

    //#if MC >= 26.1
    //$$ private static void antes26(net.minecraftforge.client.event.RenderAvatarEvent.Pre e) {
    //$$     antes(e.getState().id, e.getPoseStack());
    //$$ }
    //$$
    //$$ private static void despues26(net.minecraftforge.client.event.RenderAvatarEvent.Post e) {
    //$$     despues(e.getState().id, e.getPoseStack());
    //$$ }
    //#endif

    private static void antes(int id, PoseStack ps) {
        var nivel = Minecraft.getInstance().level;
        Entity j = nivel == null ? null : nivel.getEntity(id);
        if (j == null || !(j.getVehicle() instanceof Espiritin d) || !d.mayor()) {
            return;
        }
        float cab = d.jineteCabecea, lad = d.jineteInclina;
        double sube = d.jineteSube, adelante = d.jineteAdelante;
        if (Math.abs(cab) < 0.05F && Math.abs(lad) < 0.05F && Math.abs(sube) < 1e-3 && Math.abs(adelante) < 1e-3) {
            return;
        }
        float yaw = (float) Math.toRadians(d.yBodyRot);
        float fx = (float) -Math.sin(yaw), fz = (float) Math.cos(yaw);
        ps.pushPose();
        MOVIDOS.add(id);
        // (el dibujo está en los pies del jugador, sin girar todavía) rebota y se corre con la silla
        ps.translate(fx * adelante, sube, fz * adelante);
        // gira alrededor del asiento (más o menos a la cadera del jugador sentado)
        final float ASIENTO = 0.62F;
        ps.translate(0, ASIENTO, 0);
        // la nariz abajo (+) inclina al jinete hacia adelante; el ladeo (+) lo echa hacia su derecha, como al dragón
        ps.mulPose(new org.joml.Quaternionf().rotationAxis((float) Math.toRadians(cab), fz, 0F, -fx));
        ps.mulPose(new org.joml.Quaternionf().rotationAxis((float) Math.toRadians(lad), fx, 0F, fz));
        ps.translate(0, -ASIENTO, 0);
    }

    private static void despues(int id, PoseStack ps) {
        if (MOVIDOS.remove(id)) {
            ps.popPose();
        }
    }
}
