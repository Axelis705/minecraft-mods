package com.celular.fab;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;

import java.util.function.Consumer;

/** Solo hay un evento que el mod pide así: cuando se abre una pantalla (el lugar del celular en el inventario). */
public final class MinecraftForge {
    public static final Bus EVENT_BUS = new Bus();

    public static final class Bus {
        public void addListener(Consumer<ScreenEvent.Init.Post> c) {
            ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> c.accept(new ScreenEvent.Init.Post(s)));
        }
    }

    private MinecraftForge() {
    }
}
