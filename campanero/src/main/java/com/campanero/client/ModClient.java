package com.campanero.client;

import com.axeliscore.combat.client.JefeRenderer;
import com.campanero.Campanero;
import com.campanero.CampaneroMod;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.io.IOException;

@Mod.EventBusSubscriber(modid = CampaneroMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ModClient {
    /** Cuántas veces más grande que el modelo. */
    public static final float ESCALA = 1.45F;

    private ModClient() {
    }

    @SubscribeEvent
    public static void dibujantes(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(CampaneroMod.CAMPANERO.get(), c -> new JefeRenderer<Campanero>(c, CampaneroMod.MODID, "campanero", 1.6F, ESCALA, 3) {
            /** La luz de su campana lo alumbra: nunca se pelea contra una mancha negra. */
            @Override
            protected int getBlockLightLevel(Campanero e, BlockPos p) {
                return Math.max(super.getBlockLightLevel(e, p), e.dormido() ? 7 : 13);
            }
        });
        e.registerEntityRenderer(CampaneroMod.SUCESO.get(), NoopRenderer::new);
        e.registerEntityRenderer(CampaneroMod.ECO.get(), EcoRenderer::new);
    }

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent e) throws IOException {
        Magia.registrar(e);
    }

    @SubscribeEvent
    public static void alEmpezar(FMLClientSetupEvent e) {
        MinecraftForge.EVENT_BUS.addListener(Magia::dibujar);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, Magia::congelar);
        MinecraftForge.EVENT_BUS.addListener(Medidor::tick);
        Escenario.registrar();
    }
}
