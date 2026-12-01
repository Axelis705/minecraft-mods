package com.axeliscocktails.item;

import com.axeliscocktails.Cocktails;
import com.axeliscore.item.CoreItem;
import com.axeliscore.ui.CoreScreens;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** El recetario del bartender: todas las bebidas, cómo se hacen, los cultivos y los procesos (palomita en lo que ya preparaste). */
public class RecetarioItem extends CoreItem {
    public static final String PANTALLA = Cocktails.MODID + ":recetario";

    public RecetarioItem(Properties props) {
        super(props);
    }

    @Override
    protected boolean onUse(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            CoreScreens.open(sp, PANTALLA);
        }
        return true;
    }

    @Override
    protected void tooltip(ItemStack stack, Consumer<Component> add) {
        add.accept(Component.translatable("item.axelis_cocktails.recetario.desc").withStyle(ChatFormatting.GRAY));
    }
}
