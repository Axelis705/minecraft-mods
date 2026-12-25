package com.endupdate.client;

import com.endupdate.EndUpdate;
import com.endupdate.dragon.Cadena;
import com.endupdate.dragon.Guardian;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
//#if MC < 26.1
import net.minecraftforge.common.MinecraftForge;
//#endif
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = EndUpdate.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ModClient {
    private ModClient() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(EndUpdate.GUARDIAN.get(), GuardianRenderer::new);
        // la cadena la dibuja el dragón (sale de su collar)
        //#if MC >= 26.1
        //$$ e.registerEntityRenderer(EndUpdate.CADENA.get(), c -> new EntityRenderer<Cadena, net.minecraft.client.renderer.entity.state.EntityRenderState>(c) {
        //$$     @Override
        //$$     public net.minecraft.client.renderer.entity.state.EntityRenderState createRenderState() {
        //$$         return new net.minecraft.client.renderer.entity.state.EntityRenderState();
        //$$     }
        //$$ });
        //#else
        e.registerEntityRenderer(EndUpdate.CADENA.get(), c -> new EntityRenderer<Cadena>(c) {
            @Override
            public ResourceLocation getTextureLocation(Cadena x) {
                return null;
            }
        });
        //#endif
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent e) {
        CamaraColgado.init();
        CamaraEntrada.init();
        //#if MC >= 26.1
        //$$ CustomizeGuiOverlayEvent.BossEventProgress.BUS.addListener((java.util.function.Predicate<CustomizeGuiOverlayEvent.BossEventProgress>) ModClient::barraVieja);
        //$$ net.minecraftforge.client.event.ViewportEvent.RenderFog.BUS.addListener(
        //$$         (java.util.function.Predicate<net.minecraftforge.client.event.ViewportEvent.RenderFog>) ModClient::niebla);
        //#else
        MinecraftForge.EVENT_BUS.addListener((CustomizeGuiOverlayEvent.BossEventProgress x) -> {
            if (barraVieja(x)) {
                x.setCanceled(true);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.ViewportEvent.RenderFog x) -> {
            if (x.getMode() == net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN && niebla(x)) {
                x.setCanceled(true);
            }
        });
        //#endif
        Escenario.registrar();
    }

    /** ¿Hay un dragón nuevo cerca? (se revisa una vez por tick) */
    private static boolean hayDragon() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return false;
        }
        long t = mc.level.getGameTime();
        if (t != visto) {
            visto = t;
            hay = !mc.level.getEntitiesOfClass(Guardian.class, mc.player.getBoundingBox().inflate(250)).isEmpty();
        }
        return hay;
    }

    private static long visto = -1;
    private static boolean hay;

    /** En la pelea Minecraft cierra la niebla y a lo lejos el dragón no se vería venir: aquí se abre hasta donde alcance la vista. */
    private static boolean niebla(net.minecraftforge.client.event.ViewportEvent.RenderFog e) {
        if (e.getType() != net.minecraft.world.level.material.FogType.NONE || !hayDragon()) {
            return false;
        }
        float lejos = Math.max(e.getFarPlaneDistance(), Math.min(192F, Minecraft.getInstance().options.getEffectiveRenderDistance() * 16F));
        e.setFarPlaneDistance(lejos);
        e.setNearPlaneDistance(lejos * 0.55F);
        return true;
    }

    /** La barra del dragón de Minecraft no se dibuja mientras está el nuevo, que trae la suya. */
    private static boolean barraVieja(CustomizeGuiOverlayEvent.BossEventProgress e) {
        if (e.getBossEvent().getName().getContents() instanceof TranslatableContents t && t.getKey().equals("entity.minecraft.ender_dragon") && hayDragon()) {
            e.setIncrement(0);
            return true;
        }
        return false;
    }
}
