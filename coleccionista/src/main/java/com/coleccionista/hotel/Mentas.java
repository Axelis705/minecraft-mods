package com.coleccionista.hotel;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Los caramelos de menta del hotel: se comen rápido y dan un poquito de velocidad unos segundos (dice cuánto al pasar el ratón). */
public class Mentas extends Item {
    /** Cuánto dura la velocidad (8 segundos, velocidad I: "muy poquito"). */
    public static final int TICKS = 160;

    public Mentas(Item.Properties p) {
        super(p);
    }

    @Override
    public void appendHoverText(ItemStack st, Level l, List<Component> tip, TooltipFlag f) {
        tip.add(Component.translatable("item.coleccionista.hotel_mentas.desc", TICKS / 20).withStyle(ChatFormatting.AQUA));
    }
}
