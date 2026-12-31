package noppes.npcs.client.gui.player.tabs;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Imitación de las pestañas de CustomNPCs para la prueba (mismo nombre de clase y mismo lugar). */
public abstract class AbstractTab extends Button {
    protected AbstractTab(int id, Screen s) {
        super((s.width - 176) / 2 + id * 28, (s.height - 166) / 2 - 28, 28, 28, Component.literal("gris " + id), b -> {
        }, DEFAULT_NARRATION);
    }
}
