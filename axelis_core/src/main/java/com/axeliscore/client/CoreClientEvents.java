package com.axeliscore.client;

import com.axeliscore.fx.client.FxClient;
import net.minecraftforge.client.event.ViewportEvent;

/** Eventos del juego en el cliente (se registran a mano en {@link CoreClient}, igual en todas las versiones). */
public final class CoreClientEvents {
    private CoreClientEvents() {
    }

    static void register() {
        com.axeliscore.ui.client.Tooltips.init();
        com.axeliscore.cofre.client.CofresCliente.init();
        com.axeliscore.vida.client.VidaCliente.init();
        //#if MC >= 26.1
        //$$ ViewportEvent.ComputeCameraAngles.BUS.addListener(CoreClientEvents::onCamera);
        //$$ ViewportEvent.ComputeFov.BUS.addListener(CoreClientEvents::onFov);
        //$$ net.minecraftforge.event.TickEvent.ClientTickEvent.Post.BUS.addListener(e -> tickCliente());
        //#elif MC >= 1.21
        //$$ net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(com.axeliscore.shaders.client.Sombreado::alDibujar);
        //$$ net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CoreClientEvents::onCamera);
        //$$ net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CoreClientEvents::onFov);
        //$$ net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
        //$$         (net.minecraftforge.event.TickEvent.ClientTickEvent.Post e) -> tickCliente());
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(com.axeliscore.shaders.client.Sombreado::alDibujar);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CoreClientEvents::onCamera);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CoreClientEvents::onFov);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent e) -> {
            if (e.phase == net.minecraftforge.event.TickEvent.Phase.END) {
                tickCliente();
            }
        });
        //#endif
    }

    /**
     * Cada tick del cliente: los efectos (sus capas salen poco a poco), la música de los jefes y las partículas que brillan. Antes iban
     * con el dibujo de la interfaz, y en 1.20.1 con la interfaz escondida (F1) los efectos dejaban de salir.
     */
    static void tickCliente() {
        ModoPantalla.tick();
        com.axeliscore.rendimiento.client.RendimientoCliente.tick();
        com.axeliscore.vida.client.VidaCliente.tick();
        EscalaInterfaz.tick();
        com.axeliscore.fx.client.EfectosCliente.tick();
        com.axeliscore.combat.client.MusicaJefe.tick();
        com.axeliscore.fx.client.Brillos.tick();
    }

    /** El campo de visión de este cuadro (para pasar puntos del mundo a la pantalla: barras de vida y números de daño). */
    public static void onFov(ViewportEvent.ComputeFov e) {
        com.axeliscore.fx.client.MareoCliente.fov(e);
        com.axeliscore.vida.client.VidaCliente.fov(e);
        if (e.usedConfiguredFov()) {
            com.axeliscore.combat.client.Proyeccion.fov(e.getFOV(), (float) e.getPartialTick());
        }
    }

    /** El temblor de cámara de {@link com.axeliscore.fx.Fx#shake}. */
    public static void onCamera(ViewportEvent.ComputeCameraAngles e) {
        com.axeliscore.rendimiento.client.RendimientoCliente.cuadro();
        com.axeliscore.shaders.client.Pantalla26.cuadro();
        float[] s = FxClient.cameraShake();
        if (s != null) {
            e.setYaw(e.getYaw() + s[0]);
            e.setPitch(e.getPitch() + s[1]);
            e.setRoll(e.getRoll() + s[2]);
        }
        com.axeliscore.fx.client.MareoCliente.camara(e);
        com.axeliscore.cine.client.CamaraCine.angulos(e);
        com.axeliscore.combat.client.Proyeccion.angulos(e.getYaw(), e.getPitch());
    }
}
