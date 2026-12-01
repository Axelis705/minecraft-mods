package com.axeliscocktails.item;

import com.axeliscore.item.CoreItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Algo que se toma (botella, botellita o bebida servida): se mantiene el clic derecho con la animación de beber y al terminar se llama
 * {@link #alTomar}. Aquí se conecta con la forma de cada versión.
 */
public abstract class Tomable extends CoreItem {
    protected Tomable(Properties props) {
        super(props);
    }

    /** Ticks que tarda en tomarse. */
    protected int duracion(ItemStack st) {
        return 32;
    }

    /** ¿Se puede tomar ahora? (por ejemplo, la botella vacía no). */
    protected boolean puedeTomar(ItemStack st, Player p) {
        return true;
    }

    /** Se terminó de tomar (en los dos lados): devuelve lo que queda en la mano. */
    protected abstract ItemStack alTomar(ItemStack st, Level level, LivingEntity quien);

    //#if MC >= 1.21.2
    //$$ @Override
    //$$ public net.minecraft.world.InteractionResult use(Level level, Player player, InteractionHand hand) {
    //$$     ItemStack st = player.getItemInHand(hand);
    //$$     if (!puedeTomar(st, player)) {
    //$$         return net.minecraft.world.InteractionResult.PASS;
    //$$     }
    //$$     player.startUsingItem(hand);
    //$$     return net.minecraft.world.InteractionResult.CONSUME;
    //$$ }
    //$$
    //$$ @Override
    //$$ public net.minecraft.world.item.ItemUseAnimation getUseAnimation(ItemStack st) {
    //$$     return net.minecraft.world.item.ItemUseAnimation.DRINK;
    //$$ }
    //#else
    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack st = player.getItemInHand(hand);
        if (!puedeTomar(st, player)) {
            return net.minecraft.world.InteractionResultHolder.pass(st);
        }
        player.startUsingItem(hand);
        return net.minecraft.world.InteractionResultHolder.consume(st);
    }

    @Override
    public net.minecraft.world.item.UseAnim getUseAnimation(ItemStack st) {
        return net.minecraft.world.item.UseAnim.DRINK;
    }
    //#endif

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ public int getUseDuration(ItemStack st, LivingEntity e) {
    //$$     return duracion(st);
    //$$ }
    //#else
    @Override
    public int getUseDuration(ItemStack st) {
        return duracion(st);
    }
    //#endif

    @Override
    public ItemStack finishUsingItem(ItemStack st, Level level, LivingEntity quien) {
        return alTomar(st, level, quien);
    }
}
