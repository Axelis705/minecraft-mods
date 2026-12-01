package com.axeliscocktails.item;

import com.axeliscocktails.bebida.Calidad;
import com.axeliscore.item.CoreItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.function.Consumer;

/** Fruta o ingrediente suelto (uvas, limón, menta, hielo...). Las uvas llevan calidad. */
public class IngredienteItem extends CoreItem {
    public IngredienteItem(Properties props) {
        super(props);
    }

    @Override
    protected void tooltip(ItemStack stack, Consumer<Component> add) {
        int c = Calidad.de(stack);
        if (c > 0) {
            add.accept(Calidad.linea(c));
        }
        add.accept(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }
}
