package com.spiritlings.objeto;

import com.axeliscore.item.CoreItem;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Montura de espíritu: se le pone a tu espiritín adulto (agáchate y dale clic con la mano vacía) para poder montarlo. Con dos
 * monturas cabe alguien más detrás de ti. También sirve la montura normal de Minecraft.
 */
public class MonturaItem extends CoreItem {
    public MonturaItem(Properties props) {
        super(props);
    }

    @Override
    protected void tooltip(ItemStack stack, Consumer<Component> add) {
        add.accept(Component.translatable("item.spiritlings.montura.ayuda").withStyle(ChatFormatting.GRAY));
    }
}
