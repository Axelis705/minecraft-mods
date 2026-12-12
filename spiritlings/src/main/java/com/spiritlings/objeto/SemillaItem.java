package com.spiritlings.objeto;

import com.axeliscore.item.CoreItem;
import com.axeliscore.plat.Plat;
import com.spiritlings.espiritu.Elemento;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * La semilla de espíritu: se planta en una <b>maceta de espíritu</b> ({@link com.spiritlings.bloque.MacetaBlock}) y ahí se cultiva
 * al espiritín, regándola con lo suyo. Lo primero que le des decide de qué elemento será. Cada jugador puede tener uno de cada elemento.
 */
public class SemillaItem extends CoreItem {
    public SemillaItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level l = ctx.getLevel();
        // (sobre la maceta ya lo atendió la maceta; en cualquier otro lado, la pista)
        if (!l.isClientSide() && ctx.getPlayer() instanceof ServerPlayer p
                && !(l.getBlockState(ctx.getClickedPos()).getBlock() instanceof com.spiritlings.bloque.MacetaBlock)) {
            Plat.msg(p, Component.translatable("spiritlings.semilla.nada"), true);
        }
        return Plat.ok(l.isClientSide());
    }

    @Override
    protected void tooltip(ItemStack stack, Consumer<Component> add) {
        add.accept(Component.translatable("item.spiritlings.semilla.ayuda").withStyle(ChatFormatting.GRAY));
        for (Elemento e : Elemento.values()) {
            if (e.secreto()) {
                continue;
            }
            add.accept(Component.literal(" ").append(Component.translatable(e.clave()).withStyle(s -> s.withColor(e.color)))
                    .append(Component.literal(": ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.translatable("spiritlings.nace." + e.id).withStyle(ChatFormatting.GRAY)));
        }
    }
}
