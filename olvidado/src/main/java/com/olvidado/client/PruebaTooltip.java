package com.olvidado.client;

//#if MC < 26.1
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** (Solo la prueba con fotos) Una pantalla que muestra el cuadro de información de un objeto, como al pasar el mouse. */
final class PruebaTooltip extends Screen {
    private final ItemStack st;

    PruebaTooltip(ItemStack st) {
        super(Component.literal("prueba"));
        this.st = st;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.renderItem(st, width / 2 - 140, height / 2 - 60);
        g.renderTooltip(font, st, width / 2 - 120, height / 2 - 50);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    static ItemStack libro() {
        ItemStack b = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(Enchantments.MENDING, 1));
        EnchantedBookItem.addEnchantment(b, new EnchantmentInstance(Enchantments.SHARPNESS, 5));
        EnchantedBookItem.addEnchantment(b, new EnchantmentInstance(Enchantments.SWEEPING_EDGE, 3));
        return b;
    }

    static ItemStack espada() {
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
        s.enchant(Enchantments.FIRE_ASPECT, 2);
        s.enchant(Enchantments.UNBREAKING, 3);
        return s;
    }

    static ItemStack shulker() {
        ItemStack box = new ItemStack(Items.LIGHT_BLUE_SHULKER_BOX);
        NonNullList<ItemStack> l = NonNullList.withSize(27, ItemStack.EMPTY);
        ItemStack[] cosas = {new ItemStack(Items.DIAMOND, 12), new ItemStack(Items.GOLDEN_APPLE, 3), new ItemStack(Items.TORCH, 64),
                new ItemStack(Items.ENDER_PEARL, 16), new ItemStack(Items.OAK_LOG, 48), new ItemStack(Items.IRON_PICKAXE),
                new ItemStack(Items.BREAD, 20), new ItemStack(Items.REDSTONE, 37), new ItemStack(Items.EMERALD, 9)};
        for (int i = 0; i < cosas.length; i++) {
            l.set(i * 3 % 27, cosas[i]);
        }
        CompoundTag t = new CompoundTag();
        ContainerHelper.saveAllItems(t, l);
        BlockItem.setBlockEntityData(box, BlockEntityType.SHULKER_BOX, t);
        return box;
    }
}
//#else
//$$ import net.minecraft.client.gui.GuiGraphicsExtractor;
//$$ import net.minecraft.client.gui.screens.Screen;
//$$ import net.minecraft.network.chat.Component;
//$$ import net.minecraft.world.item.ItemStack;
//$$
//$$ /** (Solo la prueba con fotos) Una pantalla que muestra el cuadro de información de un objeto, como al pasar el mouse. */
//$$ final class PruebaTooltip extends Screen {
//$$     private final ItemStack st;
//$$
//$$     PruebaTooltip(ItemStack st) {
//$$         super(Component.literal("prueba"));
//$$         this.st = st;
//$$     }
//$$
//$$     @Override
//$$     public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
//$$         super.extractRenderState(g, mx, my, pt);
//$$         g.item(st, width / 2 - 140, height / 2 - 60);
//$$         g.setTooltipForNextFrame(font, st, width / 2 - 120, height / 2 - 50);
//$$     }
//$$
//$$     @Override
//$$     public boolean isPauseScreen() {
//$$         return false;
//$$     }
//$$ }
//#endif
