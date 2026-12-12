package com.sesientereal.client;

import net.minecraft.client.Minecraft;

/** (Cliente) Lo que se dibuja encima del juego: los bordes oscuros del vértigo, tu vaho en el frío y la escarcha de la nieve. */
final class Pantalla {
    private Pantalla() {
    }

    static void render(G g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (Vertigo.nivel() <= 0.02F && mc.player != null && Nieve.de(mc.player.getUUID()) <= 0.3F && !Aliento.hay()) {
            return;
        }
        //#if MC < 26.1
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        //#endif
        Vertigo.pantalla(g, w, h);
        Aliento.pantalla(g, w, h);
        Nieve.pantalla(g, w, h);
    }
}
