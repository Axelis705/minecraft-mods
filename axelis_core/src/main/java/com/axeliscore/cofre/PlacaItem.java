package com.axeliscore.cofre;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Una placa de refuerzo (hierro, oro, diamante o netherita): con clic derecho sobre un cofre normal lo vuelve reforzado, con más
 * espacio y sin vaciarlo ({@link Refuerzo}). Sobre un cofre ya reforzado con una placa peor, la cambia y devuelve la anterior.
 */
public class PlacaItem extends Item {
    public final int nivel;

    public PlacaItem(Properties props, int nivel) {
        super(props);
        this.nivel = nivel;
    }

    /** Antes de que el cofre se abra: la placa se pone. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        return Refuerzo.usar(ctx.getPlayer(), ctx.getLevel(), ctx.getClickedPos(), stack, nivel);
    }

    /** Lo que dice la placa: cuántas filas deja el cofre (para el cuadro de ayuda). */
    public Component ayuda() {
        return Component.translatable("item.axelis_core.placa.ayuda", CofreReforzadoBlock.filas(nivel), CofreReforzadoBlock.filas(nivel) * 2)
                .withStyle(ChatFormatting.GRAY);
    }
}
