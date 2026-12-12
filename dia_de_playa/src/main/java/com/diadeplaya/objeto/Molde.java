package com.diadeplaya.objeto;

import com.diadeplaya.DiaDePlaya;
import com.diadeplaya.bloque.Figura;
import com.diadeplaya.plat.Plat;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * (De la versión anterior) Un molde de playa. Ahora las figuras se hacen con la cubeta llena de arena, dibujándolas en la libreta: el
 * molde solo lo recuerda.
 */
public class Molde extends Item {
    private final Figura.Forma forma;

    public Molde(Properties p, Figura.Forma forma) {
        super(p);
        this.forma = forma;
    }

    public Figura.Forma forma() {
        return forma;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player p = ctx.getPlayer();
        if (!ctx.getLevel().isClientSide() && p != null) {
            Plat.msg(p, Component.translatable(DiaDePlaya.MODID + ".molde_viejo").withStyle(ChatFormatting.GOLD), true);
        }
        return InteractionResult.PASS;
    }
}
