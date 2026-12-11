package com.axeliscore.cofre.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/**
 * (Cliente) La cajita de buscar que sale arriba de un cofre. Es la caja de texto de Minecraft, con un cambio: mientras se escribe en
 * ella se queda con todas las teclas (si no, la E cerraría el cofre y los números moverían objetos a la barra). Esc cierra el cofre
 * como siempre y Enter deja de escribir.
 */
final class Buscador extends EditBox {
    Buscador(Font f, int x, int y, int w, int h) {
        super(f, x, y, w, h, Component.translatable("axelis_core.cofres.buscar"));
        setMaxLength(40);
        setHint(Component.translatable("axelis_core.cofres.buscar").withStyle(ChatFormatting.DARK_GRAY));
    }

    private boolean tecla(int glfw, boolean hecho) {
        if (!isFocused()) {
            return hecho;
        }
        if (glfw == 257 || glfw == 335) {
            setFocused(false);
            return true;
        }
        return hecho || glfw != 256;
    }

    //#if MC >= 26.1
    //$$ @Override
    //$$ public boolean keyPressed(net.minecraft.client.input.KeyEvent e) {
    //$$     boolean enfocado = isFocused();
    //$$     boolean hecho = super.keyPressed(e);
    //#if MC >= 26.3
    //$$     int glfw = com.axeliscore.plat.client.Keys.glfw(e.key());
    //#else
    //$$     int glfw = e.key();
    //#endif
    //$$     return enfocado ? tecla(glfw, hecho) : hecho;
    //$$ }
    //#else
    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        boolean enfocado = isFocused();
        boolean hecho = super.keyPressed(key, scan, mods);
        return enfocado ? tecla(key, hecho) : hecho;
    }
    //#endif
}
