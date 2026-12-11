package com.diadeplaya.client;

import com.diadeplaya.DiaDePlaya;
import com.diadeplaya.Registro;
import com.diadeplaya.objeto.Molde;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.SubscribeEvent;
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
//#endif

/** (Cliente) Las ayuditas al pasar el ratón por la cubeta, los moldes, la concha y el palo, y la prueba con fotos del CI. */
//#if MC >= 26.1
//$$ @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "dia_de_playa", value = net.minecraftforge.api.distmarker.Dist.CLIENT)
//#endif
public final class Cliente {
    private Cliente() {
    }

    //#if MC >= 26.1
    //$$ public static void init(BusGroup bus) {
    //$$     Fotos.empezar();
    //$$ }
    //$$
    //$$ @SubscribeEvent
    //$$ public static void tooltip(ItemTooltipEvent e) {
    //$$     ayuda(e);
    //$$ }
    //#else
    public static void init(IEventBus bus) {
        MinecraftForge.EVENT_BUS.addListener(Cliente::ayuda);
        Fotos.empezar();
    }
    //#endif

    static void ayuda(ItemTooltipEvent e) {
        ItemStack st = e.getItemStack();
        String clave = null;
        if (st.is(Registro.CUBETA.get())) {
            clave = "cubeta_playa";
        } else if (st.is(Registro.CUBETA_AGUA.get())) {
            clave = "cubeta_playa_agua";
        } else if (st.is(Registro.CUBETA_ARENA.get())) {
            clave = "cubeta_playa_arena";
        } else if (st.getItem() instanceof Molde) {
            clave = "molde";
        } else if (st.is(Registro.CONCHA.get())) {
            clave = "concha";
        } else if (st.is(Items.STICK)) {
            clave = "palo";
        }
        if (clave != null) {
            e.getToolTip().add(Component.translatable(DiaDePlaya.MODID + ".ayuda." + clave).withStyle(ChatFormatting.GRAY));
        }
    }
}
