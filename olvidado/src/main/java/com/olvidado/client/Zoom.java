package com.olvidado.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ViewportEvent;

/**
 * Zoom: mientras mantienes la tecla (C, se cambia en Controles) la vista se acerca de a poco; con la rueda del mouse acercas o alejas
 * más. Mientras haces zoom la cámara se mueve suave (como en las películas), así no tiembla.
 */
public final class Zoom {
    static KeyMapping tecla;
    /** Cuánto acerca ahora (1 = nada) y cuánto quiere acercar. */
    static double factor = 1.0, objetivo = 4.0;
    /** Para la prueba con fotos: hace zoom sin la tecla. */
    static boolean forzado;
    private static boolean activo, suaveAntes;
    private static long ultimo;

    private Zoom() {
    }

    static void registrar(RegisterKeyMappingsEvent e) {
        //#if MC >= 26.1
        //$$ tecla = new KeyMapping("key.olvidado.zoom", InputConstants.KEY_C,
        //$$         KeyMapping.Category.register(com.olvidado.plat.Ids.rl("olvidado", "main")));
        //#else
        tecla = new KeyMapping("key.olvidado.zoom", InputConstants.KEY_C, "key.categories.olvidado");
        //#endif
        e.register(tecla);
    }

    static boolean quiere() {
        Minecraft mc = Minecraft.getInstance();
        return forzado || (!com.olvidado.Olvidado.coreLoTrae() && tecla != null && tecla.isDown() && mc.mouseHandler.isMouseGrabbed() && mc.player != null);
    }

    static void fov(ViewportEvent.ComputeFov e) {
        boolean q = quiere();
        long ahora = System.nanoTime();
        double dt = ultimo == 0 ? 0.016 : Math.min(0.1, (ahora - ultimo) / 1e9);
        ultimo = ahora;
        double meta = q ? objetivo : 1.0;
        factor += (meta - factor) * Math.min(1.0, dt * 14.0);
        if (Math.abs(factor - meta) < 0.002) {
            factor = meta;
        }
        if (factor > 1.0001) {
            e.setFOV((float) (e.getFOV() / factor));
        }
        if (q != activo) {
            activo = q;
            Minecraft mc = Minecraft.getInstance();
            if (q) {
                suaveAntes = mc.options.smoothCamera;
                mc.options.smoothCamera = true;
            } else {
                mc.options.smoothCamera = suaveAntes;
                objetivo = 4.0;
            }
        }
    }

    /** La rueda mientras haces zoom acerca o aleja (y no cambia el objeto de la mano). */
    static boolean rueda(InputEvent.MouseScrollingEvent e) {
        if (!activo) {
            return false;
        }
        //#if MC >= 1.20.2
        //$$ double d = e.getDeltaY();
        //#else
        double d = e.getScrollDelta();
        //#endif
        objetivo = Math.max(1.5, Math.min(40.0, objetivo * (d > 0 ? 1.25 : 0.8)));
        return true;
    }
}
