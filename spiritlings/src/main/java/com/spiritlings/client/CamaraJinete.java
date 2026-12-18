package com.spiritlings.client;

import com.spiritlings.espiritu.Espiritin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.world.phys.Vec3;

/**
 * La cámara de jinete: montando al adulto en tercera persona (de espaldas), la cámara de Minecraft queda pegada a 4 bloques y, si miras
 * hacia arriba, se mete por debajo del dragón: su cuerpo te tapa y parece que desapareces. Aquí se aleja (para que quepa el dragón
 * entero) y nunca baja de la altura del lomo, así siempre te ves sentado encima. Solo mueve dónde está la cámara: hacia dónde ves (y
 * apuntas) sigue igual. Si algo estorba (una pared, el suelo), se acerca para no atravesarlo.
 */
public final class CamaraJinete {
    private CamaraJinete() {
    }

    private static java.lang.reflect.Method ponerPos;
    private static boolean roto;

    public static void init() {
        //#if MC >= 26.1
        //$$ net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles.BUS.addListener(CamaraJinete::camara);
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CamaraJinete::camara);
        //#endif
    }

    private static void camara(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles e) {
        Minecraft mc = Minecraft.getInstance();
        var yo = mc.player;
        if (roto || yo == null || !(yo.getVehicle() instanceof Espiritin ent) || !ent.mayor() || mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK
                || mc.getCameraEntity() != yo || com.axeliscore.cine.client.CamaraCine.activa()) {
            return;
        }
        //#if MC < 1.20.5
        if (com.axeliscore.video.client.Grabadora.grabando()) {
            return; // la grabadora pone su propia cámara
        }
        //#endif
        float pt = (float) e.getPartialTick();
        Vec3 ojo = yo.getEyePosition(pt);
        // para ubicarla no se usa lo que miras hacia arriba (se iría debajo del dragón): como mucho, casi de frente
        // (con lo que mira el jugador, no con lo que trae el evento: en 26.x ese giro viene con otra convención)
        float giro = yo.getViewYRot(pt), cabeceo = Math.max(-4F, Math.min(55F, yo.getViewXRot(pt)));
        Vec3 atras = Vec3.directionFromRotation(cabeceo, giro).scale(-1);
        double lejos = 10.0;
        Vec3 quiere = ojo.add(atras.scale(lejos)).add(0, 1.8, 0);
        // que no atraviese paredes ni el suelo
        var choque = yo.level().clip(new net.minecraft.world.level.ClipContext(ojo, quiere, net.minecraft.world.level.ClipContext.Block.VISUAL,
                net.minecraft.world.level.ClipContext.Fluid.NONE, yo));
        if (choque.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
            Vec3 hacia = quiere.subtract(ojo).normalize();
            quiere = choque.getLocation().subtract(hacia.scale(0.3));
        }
        // y mira un poquito hacia abajo, hacia ti y tu dragón (si mirabas muy arriba, el dragón se salía de la pantalla)
        e.setYaw(giro);
        e.setPitch(Math.max(cabeceo, 6F));
        try {
            if (ponerPos == null) {
                // Camera.setPosition(Vec3) es protegido (y en el juego de verdad no se llama así): el único método void con un Vec3
                for (java.lang.reflect.Method m : net.minecraft.client.Camera.class.getDeclaredMethods()) {
                    if (m.getReturnType() == void.class && m.getParameterCount() == 1 && m.getParameterTypes()[0] == Vec3.class) {
                        m.setAccessible(true);
                        ponerPos = m;
                        break;
                    }
                }
                if (ponerPos == null) {
                    throw new NoSuchMethodException("Camera.setPosition(Vec3)");
                }
            }
            ponerPos.invoke(e.getCamera(), quiere);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            com.spiritlings.Spiritlings.LOGGER.warn("Spiritlings: no se pudo mover la cámara de jinete: {}", ex.toString());
            roto = true;
        }
    }
}
