package com.celular.fab;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;

public final class RegisterKeyMappingsEvent {
    public void register(KeyMapping k) {
        KeyBindingHelper.registerKeyBinding(k);
    }
}
