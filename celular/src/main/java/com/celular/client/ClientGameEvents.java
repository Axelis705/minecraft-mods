package com.celular.client;

import com.celular.Celular;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Eventos del juego del lado del cliente: el zoom de la cámara del celular (achica el campo de visión mientras está abierta). */
@Mod.EventBusSubscriber(modid = Celular.MODID, value = Dist.CLIENT)
public final class ClientGameEvents {
    private ClientGameEvents() {
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov e) {
        float z = CameraScreen.zoomActual;
        if (z <= 1.001F || !e.usedConfiguredFov() || !(ClientHooks.screen() instanceof CameraScreen)) {
            return;
        }
        // (getFOV / setFOV usan double hasta 1.21.1 y float desde 1.21.4: así sirve para las dos)
        double f = Math.toRadians(e.getFOV());
        e.setFOV((float) Math.toDegrees(2 * Math.atan(Math.tan(f / 2) / z)));
    }
}
