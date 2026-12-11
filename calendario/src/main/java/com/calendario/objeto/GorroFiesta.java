package com.calendario.objeto;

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

/** El gorrito de fiesta: se pone en la cabeza (clic derecho) y se ve encima de la cabeza, con su pompón. */
//#if MC >= 26.1
//$$ public class GorroFiesta extends Item {
//#else
public class GorroFiesta extends Item implements Equipable {
//#endif
    public GorroFiesta(Properties p) {
        super(p);
    }

    /** Las propiedades: de a uno y (en 26.x) que vaya en la cabeza. */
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
