package com.divinepacts.client;

import com.divinepacts.DivinePacts;
import com.axeliscore.test.ClientTest;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Lo del cliente: renderizadores, pantallas y el escenario de la prueba con fotos. */
@Mod.EventBusSubscriber(modid = DivinePacts.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ModClient {
    private ModClient() {
    }

    /** La tecla del poder tal como la tiene puesta el jugador ("C" si no la cambió). */
    public static String teclaPoder() {
        if (DivinePacts.TECLA_PODER != null && DivinePacts.TECLA_PODER.mapping instanceof net.minecraft.client.KeyMapping k) {
            String s = k.getTranslatedKeyMessage().getString();
            return s.length() == 1 ? s.toUpperCase(java.util.Locale.ROOT) : s;
        }
        return "C";
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(com.divinepacts.registry.ModRegistry.APARICION.get(), AparicionRenderer::new);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent e) {
        com.axeliscore.ui.ScreenRegistry.register(com.divinepacts.pacto.Pactos.PANTALLA, PactoScreen::new);
        com.axeliscore.fx.client.Hud.add(HudPacto::dibujar);
        // las marcas: una prenda del Vestuario por dios y nivel (modelo sobre el cuerpo del jugador)
        for (com.divinepacts.pacto.Dios d : com.divinepacts.pacto.Dioses.TODOS) {
            for (int n = 1; n <= 3; n++) {
                String id = d.id + "_" + n;
                com.axeliscore.vestir.client.VestuarioCliente.registrar(com.axeliscore.plat.Ids.rl(DivinePacts.MODID, id),
                        com.axeliscore.vestir.client.Prenda.modelo(com.axeliscore.plat.Ids.rl(DivinePacts.MODID, "geo/marca/" + id + ".geo.json"),
                                com.axeliscore.plat.Ids.rl(DivinePacts.MODID, "textures/marca/" + id + ".png")).bajoArmadura());
            }
        }
        BotonPacto.registrar();
        Escenario.registrar();
        //#if MC < 1.20.5
        VideoPoderes.registrar();
        //#endif
    }
}
