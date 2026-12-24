package com.celular.client;

import com.celular.Bolsillo;
import com.celular.net.BolsilloNet;
import com.celular.plat.Net;
import com.celular.plat.client.G;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ScreenEvent;

/**
 * El lugar del celular en el inventario, arriba del de la mano izquierda (en creativo, a la derecha de la armadura). Se pone o se saca con
 * un clic, como cualquier objeto. Va en su propia clase, sin {@code @Mod.EventBusSubscriber} (en 26.3 no se vale mezclar).
 */
public final class BolsilloSlot implements GuiEventListener, Renderable, NarratableEntry {
    private final AbstractContainerScreen<?> s;
    private final boolean creativo;
    /** (Pruebas) el último que se puso. */
    static BolsilloSlot ultimo;

    private BolsilloSlot(AbstractContainerScreen<?> s) {
        this.s = s;
        this.creativo = s instanceof CreativeModeInventoryScreen;
    }

    static void registrar() {
        //#if MC >= 26.1
        //$$ ScreenEvent.Init.Post.BUS.addListener(BolsilloSlot::alAbrir);
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(BolsilloSlot::alAbrir);
        //#endif
    }

    private static void alAbrir(ScreenEvent.Init.Post e) {
        if (e.getScreen() instanceof InventoryScreen || e.getScreen() instanceof CreativeModeInventoryScreen) {
            ultimo = new BolsilloSlot((AbstractContainerScreen<?>) e.getScreen());
            e.addListener(ultimo);
        }
    }

    private boolean visible() {
        return !creativo || ((CreativeModeInventoryScreen) s).isInventoryOpen();
    }

    int x() {
        return s.getGuiLeft() + (creativo ? 127 : 77);
    }

    int y() {
        return s.getGuiTop() + (creativo ? 20 : 44);
    }

    @Override
    public boolean isMouseOver(double mx, double my) {
        return visible() && mx >= x() - 1 && mx < x() + 17 && my >= y() - 1 && my < y() + 17;
    }

    private void dibujar(G g, int mx, int my) {
        if (!visible()) {
            return;
        }
        int x = x(), y = y();
        // el mismo hueco que los demás lugares del inventario
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF8B8B8B);
        g.fill(x - 1, y - 1, x + 16, y, 0xFF373737);
        g.fill(x - 1, y - 1, x, y + 16, 0xFF373737);
        g.fill(x, y + 16, x + 17, y + 17, 0xFFFFFFFF);
        g.fill(x + 16, y, x + 17, y + 17, 0xFFFFFFFF);
        ItemStack c = Bolsillo.mio;
        if (c.isEmpty()) {
            // la silueta de un celular
            g.fill(x + 5, y + 2, x + 11, y + 14, 0xFF6B6B6B);
            g.fill(x + 4, y + 3, x + 12, y + 13, 0xFF6B6B6B);
            g.fill(x + 5, y + 4, x + 11, y + 11, 0xFF8B8B8B);
            g.fill(x + 7, y + 12, x + 9, y + 13, 0xFF8B8B8B);
        } else {
            g.renderItem(c, x, y);
        }
        if (isMouseOver(mx, my)) {
            g.fill(x, y, x + 16, y + 16, 0x60FFFFFF);
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.containerMenu.getCarried().isEmpty()) {
                g.renderTooltip(mc.font, java.util.List.of(c.isEmpty() ? Component.translatable("celular.pocket.empty") : c.getHoverName()), mx, my);
            }
        }
    }

    private boolean clic(double mx, double my) {
        Minecraft mc = Minecraft.getInstance();
        if (!isMouseOver(mx, my) || mc.player == null) {
            return false;
        }
        var menu = mc.player.containerMenu;
        ItemStack lleva = menu.getCarried();
        if (!lleva.isEmpty() && !Bolsillo.celular(lleva)) {
            return true;                               // ahí solo va el celular
        }
        if (lleva.isEmpty() && Bolsillo.mio.isEmpty()) {
            return true;
        }
        ItemStack antes = Bolsillo.mio;
        Bolsillo.mio = lleva.copy();
        menu.setCarried(antes);
        Net.toServer(new BolsilloNet.Pide(creativo, Bolsillo.mio));
        ClientHooks.tap();
        return true;
    }

    /** Para la prueba automática. */
    void prueba() {
        clic(x() + 5, y() + 5);
    }

    //#if MC >= 26.1
    //$$ @Override
    //$$ public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor gg, int mx, int my, float pt) {
    //$$     dibujar(new G(gg), mx, my);
    //$$ }
    //$$
    //$$ @Override
    //$$ public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent e, boolean dbl) {
    //$$     return clic(e.x(), e.y());
    //$$ }
    //#else
    @Override
    public void render(net.minecraft.client.gui.GuiGraphics gg, int mx, int my, float pt) {
        dibujar(new G(gg), mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        return clic(mx, my);
    }
    //#endif

    @Override
    public void setFocused(boolean f) {
    }

    @Override
    public boolean isFocused() {
        return false;
    }

    @Override
    public NarrationPriority narrationPriority() {
        return NarrationPriority.NONE;
    }

    @Override
    public void updateNarration(NarrationElementOutput o) {
    }
}
