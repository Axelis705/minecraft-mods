package com.celular.fab;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;

public final class RegisterCommandsEvent {
    private final CommandDispatcher<CommandSourceStack> d;

    public RegisterCommandsEvent(CommandDispatcher<CommandSourceStack> d) {
        this.d = d;
    }

    public CommandDispatcher<CommandSourceStack> getDispatcher() {
        return d;
    }
}
