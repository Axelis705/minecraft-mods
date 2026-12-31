package com.celular.fab;

import com.celular.client.ClientModEvents;
import net.fabricmc.api.ClientModInitializer;

/** Arranque del lado del cliente: teclas, colores de las fundas, el dibujo de luces y letras, y lo que sale en pantalla. */
public final class Cliente implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientModEvents.onKeys(new RegisterKeyMappingsEvent());
        ClientModEvents.onRenderers(new EntityRenderersEvent.RegisterRenderers());
        ClientModEvents.onColors(new RegisterColorHandlersEvent.Item());
        ClientModEvents.onOverlays(new AddGuiOverlayLayersEvent());
    }
}
