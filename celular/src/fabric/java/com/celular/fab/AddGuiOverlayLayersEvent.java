package com.celular.fab;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.resources.ResourceLocation;

public final class AddGuiOverlayLayersEvent {
    public static final class Capas {
        public void add(ResourceLocation id, LayeredDraw.Layer capa) {
            HudRenderCallback.EVENT.register(capa::render);
        }
    }

    public Capas getLayeredDraw() {
        return new Capas();
    }
}
