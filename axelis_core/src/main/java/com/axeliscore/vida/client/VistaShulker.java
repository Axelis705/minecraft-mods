package com.axeliscore.vida.client;

import com.axeliscore.plat.client.G;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraftforge.client.event.ContainerScreenEvent;

/**
 * Ver la shulker sin ponerla: al pasar el mouse por una caja de shulker con cosas (en cualquier inventario), se dibujan sus 27
 * espacios a la izquierda del cursor, con sus cantidades. Se apaga en F8 → Comodidades. Solo cliente.
 */
public final class VistaShulker {
    private static final int ANCHO = 9 * 18 + 6, ALTO = 3 * 18 + 6;
    /** (Pruebas) Si no es null, se dibuja esta caja como si el mouse estuviera encima; y cuántas veces se ha dibujado la vista. */
    public static ItemStack forzada;
    public static int vistas;

    private VistaShulker() {
    }

    static void init() {
        //#if MC >= 26.1
        //$$ ContainerScreenEvent.Render.Foreground.BUS.addListener(VistaShulker::alDibujar);
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(VistaShulker::alDibujar);
        //#endif
    }

    /** Lo que guarda esa caja de shulker (27 espacios), o null si no es una caja de shulker o está vacía. */
    public static NonNullList<ItemStack> contenido(ItemStack st) {
        if (st.isEmpty() || !(Block.byItem(st.getItem()) instanceof ShulkerBoxBlock)) {
            return null;
        }
        NonNullList<ItemStack> l = NonNullList.withSize(27, ItemStack.EMPTY);
        //#if MC >= 1.20.5
        //$$ net.minecraft.world.item.component.ItemContainerContents c = st.get(net.minecraft.core.component.DataComponents.CONTAINER);
        //$$ if (c == null) {
        //$$     return null;
        //$$ }
        //$$ c.copyInto(l);
        //#else
        net.minecraft.nbt.CompoundTag t = net.minecraft.world.item.BlockItem.getBlockEntityData(st);
        if (t == null || !t.contains("Items", 9)) {
            return null;
        }
        net.minecraft.world.ContainerHelper.loadAllItems(t, l);
        //#endif
        for (ItemStack x : l) {
            if (!x.isEmpty()) {
                return l;
            }
        }
        return null;
    }

    private static void alDibujar(ContainerScreenEvent.Render.Foreground e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !VidaCliente.prendida("shulker")) {
            return;
        }
        AbstractContainerScreen<?> s = e.getContainerScreen();
        ItemStack st = forzada;
        int mx = e.getMouseX() - s.getGuiLeft(), my = e.getMouseY() - s.getGuiTop();
        if (st == null) {
            Slot sl = s.getSlotUnderMouse();
            if (sl == null || !sl.hasItem() || !s.getMenu().getCarried().isEmpty()) {
                return;
            }
            st = sl.getItem();
        } else {
            mx = s.getXSize() / 2 + 60;
            my = s.getYSize() / 2;
        }
        NonNullList<ItemStack> cosas = contenido(st);
        if (cosas == null) {
            return;
        }
        // a la izquierda del cursor (la ayuda del juego sale a la derecha); si no cabe, arriba
        int x = mx - 14 - ANCHO, y = my - 14;
        if (x + s.getGuiLeft() < 4) {
            x = mx + 10;
            y = my - 22 - ALTO;
        }
        y = Math.max(4 - s.getGuiTop(), Math.min(y, mc.getWindow().getGuiScaledHeight() - s.getGuiTop() - ALTO - 4));
        G g = new G(e.getGuiGraphics());
        g.push();
        g.translate(0, 0, 400);
        g.fill(x, y, x + ANCHO, y + ALTO, 0xF0100A1A);
        g.fill(x, y, x + ANCHO, y + 1, 0xFF7C5CC4);
        g.fill(x, y + ALTO - 1, x + ANCHO, y + ALTO, 0xFF7C5CC4);
        g.fill(x, y, x + 1, y + ALTO, 0xFF7C5CC4);
        g.fill(x + ANCHO - 1, y, x + ANCHO, y + ALTO, 0xFF7C5CC4);
        for (int i = 0; i < 27; i++) {
            int ix = x + 4 + (i % 9) * 18, iy = y + 4 + (i / 9) * 18;
            g.fill(ix, iy, ix + 16, iy + 16, 0x30FFFFFF);
            ItemStack it = cosas.get(i);
            if (!it.isEmpty()) {
                g.renderItem(it, ix, iy);
                g.renderItemDecorations(mc.font, it, ix, iy);
            }
        }
        g.pop();
        vistas++;
    }
}
