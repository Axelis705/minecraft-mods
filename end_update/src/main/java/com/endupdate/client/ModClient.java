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
import net.minecraftforge.common.MinecraftForge;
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
        e.registerEntityRenderer(EndUpdate.CADENA.get(), c -> new EntityRenderer<Cadena>(c) {
            @Override
            public ResourceLocation getTextureLocation(Cadena x) {
                return null;
            }
        });
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent e) {
        CamaraColgado.init();
        MinecraftForge.EVENT_BUS.addListener(ModClient::barraVieja);
        Escenario.registrar();
    }

    /** La barra del dragón de Minecraft no se dibuja mientras está el nuevo, que trae la suya. */
    private static void barraVieja(CustomizeGuiOverlayEvent.BossEventProgress e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null && e.getBossEvent().getName().getContents() instanceof TranslatableContents t
                && t.getKey().equals("entity.minecraft.ender_dragon")
                && !mc.level.getEntitiesOfClass(Guardian.class, mc.player.getBoundingBox().inflate(250)).isEmpty()) {
            e.setIncrement(0);
            e.setCanceled(true);
        }
    }
}
