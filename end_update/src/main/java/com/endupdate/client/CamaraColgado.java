package com.endupdate.client;

import com.axeliscore.data.Config;
import com.endupdate.EndUpdate;
import com.endupdate.dragon.Cadena;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ViewportEvent;

/**
 * Colgado de la cadena, la cámara pasa sola a tercera persona y se aleja: así se ve la cadena balanceándose y las torres. Al soltarse
 * vuelve a como la traía el jugador (si él la cambió mientras tanto, se queda como él quiso). Se apaga en config/end_update.json.
 */
public final class CamaraColgado {
    private static java.lang.reflect.Method poner;
    private static boolean roto, colgado;
    private static CameraType antes;

    private CamaraColgado() {
    }

    static void init() {
        VerCliente.cadaTick(CamaraColgado::tick);
        //#if MC >= 26.1
        //$$ ViewportEvent.ComputeCameraAngles.BUS.addListener(CamaraColgado::camara);
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CamaraColgado::camara);
        //#endif
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        boolean ahora = mc.player != null && mc.player.getVehicle() instanceof Cadena;
        if (ahora && !colgado) {
            antes = null;
            if (mc.options.getCameraType() == CameraType.FIRST_PERSON
                    && Config.of(EndUpdate.MODID).bool("camara_al_colgarse", true, "Al colgarse de la cadena, la cámara pasa a tercera persona")) {
                antes = CameraType.FIRST_PERSON;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
        } else if (!ahora && colgado && antes != null) {
            if (mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
                mc.options.setCameraType(antes);
            }
            antes = null;
        }
        colgado = ahora;
    }

    private static void camara(ViewportEvent.ComputeCameraAngles e) {
        Minecraft mc = Minecraft.getInstance();
        var yo = mc.player;
        if (roto || yo == null || !(yo.getVehicle() instanceof Cadena) || mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK || mc.getCameraEntity() != yo
                || com.axeliscore.cine.client.CamaraCine.activa()) {
            return;
        }
        //#if MC < 1.20.5
        if (com.axeliscore.video.client.Grabadora.grabando()) {
            return;
        }
        //#endif
        float pt = (float) e.getPartialTick();
        Vec3 ojo = yo.getEyePosition(pt);
        // atrás y un poco abajo: arriba va el dragón, y su panza taparía todo
        float cabeceo = Math.max(-25F, Math.min(18F, yo.getViewXRot(pt)));
        Vec3 quiere = ojo.add(Vec3.directionFromRotation(cabeceo, yo.getViewYRot(pt)).scale(-9.5)).add(0, -0.8, 0);
        var choque = yo.level().clip(new ClipContext(ojo, quiere, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, yo));
        if (choque.getType() != HitResult.Type.MISS) {
            quiere = choque.getLocation().subtract(quiere.subtract(ojo).normalize().scale(0.3));
        }
        try {
            if (poner == null) {
                // Camera.setPosition(Vec3) es protegido, y en el juego de verdad no se llama así: es el único void con un Vec3
                for (var m : net.minecraft.client.Camera.class.getDeclaredMethods()) {
                    if (m.getReturnType() == void.class && m.getParameterCount() == 1 && m.getParameterTypes()[0] == Vec3.class) {
                        m.setAccessible(true);
                        poner = m;
                        break;
                    }
                }
            }
            poner.invoke(e.getCamera(), quiere);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            EndUpdate.LOGGER.warn("End Update: no se pudo mover la cámara: {}", ex.toString());
            roto = true;
        }
    }
}
