package com.axelismon.client.mixin;

import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

@Mixin(Screen.class)
public interface PantallaAccesor {
    @Accessor("renderables")
    List<Renderable> axelismon$dibujables();

    @Accessor("children")
    List<GuiEventListener> axelismon$hijos();

    @Accessor("narratables")
    List<NarratableEntry> axelismon$narrables();

    @Invoker("addRenderableWidget")
    <T extends GuiEventListener & Renderable & NarratableEntry> T axelismon$agregar(T w);
}
