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

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers e) {
        // e.registerEntityRenderer(ModRegistry.ALGO.get(), c -> new com.axeliscore.client.SimpleGeoRenderer<>(c, DivinePacts.MODID, "algo", 0.5F, 1F));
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
        //#if MC >= 26.1
        //$$ net.minecraftforge.client.event.ScreenEvent.Init.Post.BUS.addListener(ModClient::alAbrirPantalla);
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(ModClient::alAbrirPantalla);
        //#endif
        Escenario.registrar();
    }

    /** Lo que hace el botón del inventario: abrir la ventana del pacto. */
    public static final Runnable ABRIR = () -> com.axeliscore.ui.ScreenRegistry.open(com.divinepacts.pacto.Pactos.PANTALLA);
    /** (Pruebas) El último botón del pacto que se puso en un inventario. */
    public static net.minecraft.client.gui.components.Button botonInventario;

    /**
     * Un botoncito en el inventario que abre la ventana del pacto (favor, don, carga...). En el de supervivencia va debajo, a la
     * derecha (ahí no estorba ni con el libro de recetas abierto); en el de creativo, a la derecha del panel.
     */
    private static void alAbrirPantalla(net.minecraftforge.client.event.ScreenEvent.Init.Post e) {
        net.minecraft.client.gui.screens.Screen s = e.getScreen();
        boolean creativo = s instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
        if (!creativo && !(s instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen)) {
            return;
        }
        int x = creativo ? s.width / 2 + 102 : s.width / 2 + 68, y = creativo ? (s.height - 136) / 2 : (s.height - 166) / 2 + 169;
        botonInventario = net.minecraft.client.gui.components.Button.builder(
                net.minecraft.network.chat.Component.literal("\u263C").withStyle(net.minecraft.ChatFormatting.GOLD),
                b -> ABRIR.run()).bounds(x, y, 20, 20)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(net.minecraft.network.chat.Component.translatable("divine_pacts.boton"))).build();
        e.addListener(botonInventario);
    }
}
