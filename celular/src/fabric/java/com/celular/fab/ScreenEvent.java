package com.celular.fab;

import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;

public final class ScreenEvent {
    public static final class Init {
        public record Post(Screen s) {
            public Screen getScreen() {
                return s;
            }

            public <T extends GuiEventListener & Renderable & NarratableEntry> void addListener(T w) {
                s.addRenderableWidget(w);
            }
        }
    }
}
