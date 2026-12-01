package com.axeliscocktails.item;

import com.axeliscore.item.CoreItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.function.Consumer;

/** La coctelera del bartender: para lucirse con el show de flair (tecla V) sin arriesgar una botella. */
public class CocteleraItem extends CoreItem {
    public CocteleraItem(Properties props) {
        super(props);
    }

    @Override
    protected void tooltip(ItemStack stack, Consumer<Component> add) {
        add.accept(Component.translatable("item.axelis_cocktails.coctelera.desc").withStyle(ChatFormatting.GRAY));
    }
}
