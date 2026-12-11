package com.spiritlings.objeto;

import com.axeliscore.item.CoreItem;
import com.spiritlings.espiritu.Espiritin;
import com.spiritlings.espiritu.Espiritus;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Golosina de espíritu: clic derecho (a donde sea) y tu compañero se la come. Da mucho lazo de un bocado. */
public class GolosinaItem extends CoreItem {
    public GolosinaItem(Properties props) {
        super(props);
    }

    @Override
    protected boolean onUse(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p) {
            Espiritin ent = Espiritus.afuera(p);
            if (ent == null || ent.evolucionando()) {
                return false;
            }
            Espiritus.golosina(p, ent, p.getItemInHand(hand));
        }
        return true;
    }

    @Override
    protected void tooltip(ItemStack stack, Consumer<Component> add) {
        add.accept(Component.translatable("item.spiritlings.golosina.ayuda").withStyle(ChatFormatting.GRAY));
    }
}
