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

/**
 * (Cliente) El juego de las paladas, la libreta de dibujos, el palo que dibuja en la arena (y cómo se ve), las ayuditas al pasar el ratón
 * por la cubeta, la concha y el palo, y la prueba con fotos del CI.
 */
//#if MC >= 26.1
//$$ @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "dia_de_playa", value = net.minecraftforge.api.distmarker.Dist.CLIENT)
//#endif
public final class Cliente {
    private Cliente() {
    }

    //#if MC >= 26.1
    //$$ public static void init(BusGroup bus) {
    //$$     net.minecraftforge.event.TickEvent.ClientTickEvent.Post.BUS.addListener(e -> Palo.tick());
    //$$     Fotos.empezar();
    //$$ }
    //$$
    //$$ @SubscribeEvent
    //$$ public static void dibujantes(net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers e) {
    //$$     e.registerBlockEntityRenderer(Registro.DIBUJO_BE.get(), ctx -> new DibujoRender());
    //$$ }
    //$$
    //$$ @SubscribeEvent
    //$$ public static void tooltip(ItemTooltipEvent e) {
    //$$     ayuda(e.getItemStack(), e.getToolTip());
    //$$ }
    //#else
    public static void init(IEventBus bus) {
        MinecraftForge.EVENT_BUS.addListener((ItemTooltipEvent e) -> ayuda(e.getItemStack(), e.getToolTip()));
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent e) -> {
            if (e.phase == net.minecraftforge.event.TickEvent.Phase.END) {
                Palo.tick();
            }
        });
        bus.addListener((net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(Registro.DIBUJO_BE.get(), DibujoRender::new));
        Fotos.empezar();
    }
    //#endif

    /** Clic en la arena con la cubeta vacía: el juego de las paladas. */
    public static void paladas(net.minecraft.core.BlockPos pos) {
        abrir(new PantallaPaladas(pos));
    }

    /** Clic con la cubeta de arena: la libreta de dibujos. */
    public static void libreta(net.minecraft.core.BlockPos pos, net.minecraft.core.Direction cara, net.minecraft.core.Direction frente) {
        abrir(new PantallaLibreta(pos, cara, frente));
    }

    /** Abre una pantalla (en 26.2+ las pantallas viven en gui). */
    public static void abrir(net.minecraft.client.gui.screens.Screen s) {
        //#if MC >= 26.2
        //$$ net.minecraft.client.Minecraft.getInstance().gui.setScreen(s);
        //#else
        net.minecraft.client.Minecraft.getInstance().setScreen(s);
        //#endif
    }

    /** La pantalla abierta ahora (o null). */
    public static net.minecraft.client.gui.screens.Screen pantalla() {
        //#if MC >= 26.2
        //$$ return net.minecraft.client.Minecraft.getInstance().gui.screen();
        //#else
        return net.minecraft.client.Minecraft.getInstance().screen;
        //#endif
    }

    /** Sin el evento como parámetro: en 26.x una clase con @EventBusSubscriber no puede tener métodos que reciban un evento sin @SubscribeEvent. */
    private static void ayuda(ItemStack st, java.util.List<Component> tip) {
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
            tip.add(Component.translatable(DiaDePlaya.MODID + ".ayuda." + clave).withStyle(ChatFormatting.GRAY));
        }
    }
}
