package com.dulcessuenos.client;

//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//$$ import net.minecraftforge.eventbus.api.SubscribeEvent;
//$$ import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
//#else
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
//#endif
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;

/** (Cliente) Las ovejitas al dormir, las camas con volumen, el gesto de la cámara al bostezar y la prueba con fotos. */
//#if MC >= 26.1
//$$ @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "dulces_suenos", value = net.minecraftforge.api.distmarker.Dist.CLIENT)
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
    //$$ public static void capas(AddGuiOverlayLayersEvent e) {
    //$$     e.getLayeredDraw().add(com.dulcessuenos.plat.Ids.rl("dulces_suenos", "ovejas"),
    //$$             (gg, delta) -> Ovejas.render(new G(gg), gg.guiWidth(), gg.guiHeight()));
    //$$ }
    //$$
    //$$ @SubscribeEvent
    //$$ public static void dibujantes(net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers e) {
    //$$     e.registerBlockEntityRenderer(net.minecraft.world.level.block.entity.BlockEntityType.BED, ctx -> new CamaBonita());
    //$$ }
    //$$
    //$$ @SubscribeEvent
    //$$ public static void sonido(PlaySoundEvent e) {
    //$$     Camara.sonido(e);
    //$$ }
    //$$
    //$$ @SubscribeEvent
    //$$ public static void angulos(ViewportEvent.ComputeCameraAngles e) {
    //$$     Camara.angulos(e);
    //$$ }
    //#else
    public static void init(IEventBus bus) {
        bus.addListener((RegisterGuiOverlaysEvent e) -> e.registerAboveAll("ovejas", (gui, gg, pt, w, h) -> Ovejas.render(new G(gg), w, h)));
        // las camas con volumen (el mismo dibujante de Minecraft, más la almohada y la cobija)
        bus.addListener((net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(net.minecraft.world.level.block.entity.BlockEntityType.BED, CamaBonita::new));
        MinecraftForge.EVENT_BUS.addListener(Camara::sonido);
        MinecraftForge.EVENT_BUS.addListener(Camara::angulos);
        Fotos.empezar();
    }
    //#endif
}
