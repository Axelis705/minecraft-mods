package com.axeliscocktails.item;

import com.axeliscocktails.bar.PuestoBlock;
import com.axeliscocktails.bebida.Tragos;
import com.axeliscore.item.CoreItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

import java.util.function.Consumer;

/** Una copa o vaso vacío: se pone en la barra de coctelería para servir, o de adorno en una mesa (Shift + clic). */
public class VasoItem extends CoreItem {
    public final String vaso;

    public VasoItem(Properties props, String vaso) {
        super(props);
        this.vaso = vaso;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown()) {
            return PuestoBlock.poner(ctx);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void tooltip(ItemStack stack, Consumer<Component> add) {
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (Tragos.Trago t : Tragos.todos()) {
            if (vaso.equals(t.vaso()) && !t.id().equals(Tragos.RARA)) {
                if (n > 0) {
                    b.append(", ");
                }
                if (n == 4) {
                    b.append("…");
                    break;
                }
                b.append(Component.translatable("item.axelis_cocktails." + t.id()).getString());
                n++;
            }
        }
        if (n > 0) {
            add.accept(Component.translatable("axelis_cocktails.tip.para", b.toString()).withStyle(ChatFormatting.GRAY));
        }
    }
}
