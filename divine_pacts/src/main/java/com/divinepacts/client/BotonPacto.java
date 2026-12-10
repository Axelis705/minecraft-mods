package com.divinepacts.client;

import com.divinepacts.pacto.Pactos;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.ScreenEvent;

/**
 * Un botoncito en el inventario que abre la ventana del pacto (favor, don, carga...). En el de supervivencia va debajo, a la derecha
 * (ahí no estorba ni con el libro de recetas abierto); en el de creativo, a la derecha del panel.
 *
 * <p>Va en su propia clase y NO en {@link ModClient}: en 26.3, una clase con {@code @Mod.EventBusSubscriber} no puede tener métodos
 * que reciban un evento sin {@code @SubscribeEvent} (el juego no arranca).
 */
public final class BotonPacto {
    /** Lo que hace el botón: abrir la ventana del pacto. */
    public static final Runnable ABRIR = () -> com.axeliscore.ui.ScreenRegistry.open(Pactos.PANTALLA);
    /** (Pruebas) El último botón que se puso en un inventario. */
    public static Button ultimo;

    private BotonPacto() {
    }

    static void registrar() {
        //#if MC >= 26.1
        //$$ ScreenEvent.Init.Post.BUS.addListener(BotonPacto::alAbrir);
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(BotonPacto::alAbrir);
        //#endif
    }

    private static void alAbrir(ScreenEvent.Init.Post e) {
        Screen s = e.getScreen();
        boolean creativo = s instanceof CreativeModeInventoryScreen;
        if (!creativo && !(s instanceof InventoryScreen)) {
            return;
        }
        int x = creativo ? s.width / 2 + 102 : s.width / 2 + 68, y = creativo ? (s.height - 136) / 2 : (s.height - 166) / 2 + 169;
        ultimo = Button.builder(Component.literal("\u263C").withStyle(ChatFormatting.GOLD), b -> ABRIR.run()).bounds(x, y, 20, 20)
                .tooltip(Tooltip.create(Component.translatable("divine_pacts.boton"))).build();
        e.addListener(ultimo);
    }
}
