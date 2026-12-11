package com.aldeanosvivos;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
//#if MC < 26.1
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
//#endif

/** La corona de flores que te regalan los niños cuando los encuentras a todos: se pone en la cabeza (clic derecho). */
//#if MC >= 26.1
//$$ public class Corona extends Item {
//#else
public class Corona extends Item implements Equipable {
//#endif
    public Corona(Properties p) {
        super(p);
    }

    public static Properties props(Properties p) {
        //#if MC >= 26.1
        //$$ return p.stacksTo(1).equippable(EquipmentSlot.HEAD);
        //#else
        return p.stacksTo(1);
        //#endif
    }

    //#if MC < 26.1
    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        return this.swapWithEquipmentSlot(this, level, p, hand);
    }
    //#endif
}
