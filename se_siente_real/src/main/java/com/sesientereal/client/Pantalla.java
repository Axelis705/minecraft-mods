package com.sesientereal.client;

/** (Cliente) Lo que se dibuja encima del juego: los bordes oscuros del vértigo y la escarcha de la nieve. */
final class Pantalla {
    private Pantalla() {
    }

    static void render(G g, int w, int h) {
        if (Vertigo.nivel() <= 0.02F && net.minecraft.client.Minecraft.getInstance().player != null
                && Nieve.de(net.minecraft.client.Minecraft.getInstance().player.getUUID()) <= 0.3F) {
            return;
        }
        //#if MC < 26.1
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        //#endif
        Vertigo.pantalla(g, w, h);
        Nieve.pantalla(g, w, h);
    }
}
