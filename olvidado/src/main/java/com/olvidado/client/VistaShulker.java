package com.olvidado.client;

import com.mojang.datafixers.util.Either;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraftforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
//#if MC >= 26.1
//$$ import net.minecraft.client.gui.GuiGraphicsExtractor;
//$$ import net.minecraft.core.component.DataComponents;
//$$ import net.minecraft.world.item.component.ItemContainerContents;
//#else
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.BlockItem;
//#endif

import java.util.List;
import java.util.Set;

/**
 * Ver la caja de shulker: al pasar el mouse sobre una caja de shulker se ve lo que trae adentro, con sus objetos y cantidades en una
 * cuadrícula del color de la caja (en vez de la lista de texto de Minecraft).
 */
public final class VistaShulker {
    /** Las líneas de texto con las que Minecraft lista lo de adentro (1.20.1 y 26.x): se quitan porque ya se ven en la cuadrícula. */
    private static final Set<String> LINEAS = Set.of("container.shulkerBox.itemCount", "container.shulkerBox.more", "item.container.item_count",
            "item.container.more_items");

    private VistaShulker() {
    }

    /** Lo que se dibuja dentro del cuadro de información. */
    public record Contenido(NonNullList<ItemStack> cosas, int color) implements TooltipComponent {
    }

    static NonNullList<ItemStack> cosas(ItemStack st) {
        if (!(Block.byItem(st.getItem()) instanceof ShulkerBoxBlock)) {
            return null;
        }
        NonNullList<ItemStack> l = NonNullList.withSize(27, ItemStack.EMPTY);
        //#if MC >= 26.1
        //$$ ItemContainerContents c = st.get(DataComponents.CONTAINER);
        //$$ if (c == null) {
        //$$     return null;
        //$$ }
        //$$ c.copyInto(l);
        //#else
        CompoundTag t = BlockItem.getBlockEntityData(st);
        if (t == null || !t.contains("Items", 9)) {
            return null;
        }
        ContainerHelper.loadAllItems(t, l);
        //#endif
        return l.stream().allMatch(ItemStack::isEmpty) ? null : l;
    }

    static void registrar(RegisterClientTooltipComponentFactoriesEvent e) {
        e.register(Contenido.class, Imagen::new);
    }

    /** Agrega la cuadrícula al cuadro de información. */
    static void juntar(RenderTooltipEvent.GatherComponents e) {
        if (com.olvidado.Olvidado.coreLoTrae()) {
            return;
        }
        NonNullList<ItemStack> l = cosas(e.getItemStack());
        if (l == null) {
            return;
        }
        DyeColor c = Block.byItem(e.getItemStack().getItem()) instanceof ShulkerBoxBlock sb ? sb.getColor() : null;
        int color = c == null ? 0x8B6B9A : c.getTextColor();
        var el = e.getTooltipElements();
        el.add(Math.min(1, el.size()), Either.right(new Contenido(l, color)));
    }

    /** Quita la lista de texto que pone Minecraft (ya se ve en la cuadrícula). */
    static void quitarTexto(ItemStack st, List<Component> lineas) {
        NonNullList<ItemStack> l = cosas(st);
        if (l == null) {
            return;
        }
        // en 1.20.1 cada renglón es "nombre x cantidad" armado a mano (sin clave): se reconocen por su texto
        java.util.Set<String> textos = new java.util.HashSet<>();
        for (ItemStack s : l) {
            if (!s.isEmpty()) {
                textos.add(s.getHoverName().getString() + " x" + s.getCount());
            }
        }
        lineas.removeIf(c -> textos.contains(c.getString()) || c.getContents() instanceof TranslatableContents t && LINEAS.contains(t.getKey()));
    }

    static final class Imagen implements ClientTooltipComponent {
        private final Contenido c;

        Imagen(Contenido c) {
            this.c = c;
        }

        //#if MC >= 26.1
        //$$ @Override
        //$$ public int getHeight(Font font) {
        //$$     return 3 * 18 + 6;
        //$$ }
        //$$
        //$$ @Override
        //$$ public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
        //$$     dibujar(new G(g), font, x, y);
        //$$ }
        //#else
        @Override
        public int getHeight() {
            return 3 * 18 + 6;
        }

        @Override
        public void renderImage(Font font, int x, int y, GuiGraphics g) {
            dibujar(new G(g), font, x, y);
        }
        //#endif

        @Override
        public int getWidth(Font font) {
            return 9 * 18 + 4;
        }

        private void dibujar(G g, Font font, int x, int y) {
            int borde = 0xFF000000 | c.color;
            int fondo = 0xFF000000 | mezcla(c.color, 0x1A1A1A, 0.75);
            int hueco = 0xFF000000 | mezcla(c.color, 0x000000, 0.55);
            g.fill(x, y, x + 9 * 18 + 2, y + 3 * 18 + 2, borde);
            g.fill(x + 1, y + 1, x + 9 * 18 + 1, y + 3 * 18 + 1, fondo);
            for (int i = 0; i < 27; i++) {
                int sx = x + 1 + (i % 9) * 18, sy = y + 1 + (i / 9) * 18;
                g.fill(sx + 1, sy + 1, sx + 17, sy + 17, hueco);
                ItemStack s = c.cosas.get(i);
                if (!s.isEmpty()) {
                    g.renderItem(s, sx + 1, sy + 1);
                    g.renderItemDecorations(font, s, sx + 1, sy + 1);
                }
            }
        }

        private static int mezcla(int a, int b, double t) {
            int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
            int gg = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
            int bb = (int) ((a & 255) * (1 - t) + (b & 255) * t);
            return r << 16 | gg << 8 | bb;
        }
    }
}
