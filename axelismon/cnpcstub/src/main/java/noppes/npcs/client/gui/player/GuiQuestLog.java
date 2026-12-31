package noppes.npcs.client.gui.player;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import noppes.npcs.client.gui.player.tabs.InventoryTabFactions;
import noppes.npcs.client.gui.player.tabs.InventoryTabQuests;
import noppes.npcs.client.gui.player.tabs.InventoryTabVanilla;

/** Imitación del libro de misiones de CustomNPCs para la prueba. */
public class GuiQuestLog extends Screen {
    public GuiQuestLog(Player p) {
        super(Component.literal("Misiones"));
    }

    @Override
    protected void init() {
        addRenderableWidget(new InventoryTabVanilla(this));
        addRenderableWidget(new InventoryTabFactions(this));
        addRenderableWidget(new InventoryTabQuests(this));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g, mx, my, pt);
        int x = (width - 280) / 2;
        int y = (height - 180) / 2;
        ResourceLocation r = ResourceLocation.fromNamespaceAndPath("customnpcs", "textures/gui/standardbg.png");
        g.blit(r, x, y, 0, 0, 252, 195);
        g.blit(r, x + 252, y, 188, 0, 67, 195);
        g.drawString(font, "No hay misiones activas", x + 80, y + 80, 0x404040, false);
        for (var w : children()) {
            if (w instanceof net.minecraft.client.gui.components.Renderable q) {
                q.render(g, mx, my, pt);
            }
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        renderTransparentBackground(g);
    }
}
