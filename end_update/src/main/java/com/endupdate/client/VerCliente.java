package com.endupdate.client;

import net.minecraft.client.Minecraft;

/** (Cliente) Lo que cambia entre versiones. */
final class VerCliente {
    private VerCliente() {
    }

    static void cadaTick(Runnable r) {
        //#if MC >= 26.1
        //$$ net.minecraftforge.event.TickEvent.ClientTickEvent.Post.BUS.addListener(e -> r.run());
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent e) -> {
            if (e.phase == net.minecraftforge.event.TickEvent.Phase.END) {
                r.run();
            }
        });
        //#endif
    }

    static float parcial(Minecraft mc) {
        //#if MC >= 26.1
        //$$ return mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        //#elif MC >= 1.21
        //$$ return mc.getTimer().getGameTimeDeltaPartialTick(true);
        //#else
        return mc.getFrameTime();
        //#endif
    }
}
