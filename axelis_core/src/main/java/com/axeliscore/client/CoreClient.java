package com.axeliscore.client;

import com.axeliscore.AxelisCore;
import com.axeliscore.registry.CoreEntities;
import net.minecraftforge.api.distmarker.Dist;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.G;
import net.minecraftforge.client.event.EntityRenderersEvent;
//#if MC >= 1.20.5
//$$ import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
//#else
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
//#endif
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Registro del lado del cliente: renderizadores y el reloj de las pruebas automáticas. */
@Mod.EventBusSubscriber(modid = AxelisCore.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CoreClient {
    private CoreClient() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers e) {
        String ns = AxelisCore.MODID;
        if (com.axeliscore.Ejemplos.activos()) {
            e.registerEntityRenderer(CoreEntities.PERSONA.get(), PersonaRenderer::new);
            e.registerEntityRenderer(CoreEntities.BESTIA.get(), c -> new SimpleGeoRenderer<>(c, ns, "bestia", 0.6F, 1F));
            e.registerEntityRenderer(CoreEntities.ALADO.get(), c -> new SimpleGeoRenderer<>(c, ns, "alado", 0.4F, 1F));
            e.registerEntityRenderer(CoreEntities.GELATINA.get(), c -> new SimpleGeoRenderer<>(c, ns, "gelatina", 0.5F, 1F));
            e.registerEntityRenderer(CoreEntities.COLOSO.get(), c -> new com.axeliscore.combat.client.JefeRenderer<>(c, ns, "coloso", 2.0F, 1.2F, 3));
            // el enemigo de muestra: el modelo y las animaciones de la bestia con su propia textura
            e.registerEntityRenderer(CoreEntities.ACECHADOR.get(), c -> new SimpleGeoRenderer<com.axeliscore.character.Acechador>(c, ns, "bestia", 0.6F, 1.1F) {
                private final net.minecraft.resources.ResourceLocation piel = com.axeliscore.plat.Ids.core("textures/entity/acechador.png");

                @Override
                protected net.minecraft.resources.ResourceLocation texture(com.axeliscore.character.Acechador a) {
                    return piel;
                }
            });
            e.registerEntityRenderer(CoreEntities.CHISPA.get(), c -> new SimpleGeoRenderer<>(c, ns, "chispa", 0.3F, 1F));
        }
        e.registerBlockEntityRenderer(com.axeliscore.registry.CoreBlocks.COFRE_REFORZADO_BE.get(), c -> new com.axeliscore.cofre.client.CofreRenderer());
        e.registerEntityRenderer(CoreEntities.NPC.get(), c -> new PersonaRenderer<com.axeliscore.npc.Npc>(c, com.axeliscore.npc.client.NpcCliente::piel)
                .conModelo(n -> n.def() == null ? null : n.def().modelo()));
        e.registerEntityRenderer(CoreEntities.AVISO.get(), com.axeliscore.combat.client.AvisoRenderer::new);
        e.registerEntityRenderer(CoreEntities.PROYECTIL.get(), com.axeliscore.combat.client.ProyectilRenderer::new);
        e.registerEntityRenderer(CoreEntities.ASIENTO.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        e.registerEntityRenderer(CoreEntities.ESCENA.get(), com.axeliscore.fx.client.EscenaRenderer::new);
    }

    /** La ropa del Vestuario encima de los dos modelos de jugador (brazos normales y delgados). */
    @SubscribeEvent
    public static void onLayers(EntityRenderersEvent.AddLayers e) {
        //#if MC >= 26.1
        //$$ for (net.minecraft.world.entity.player.PlayerModelType t : e.getModelTypes()) {
        //$$     net.minecraft.client.renderer.entity.player.AvatarRenderer<net.minecraft.client.player.AbstractClientPlayer> r = e.getPlayerRenderer(t);
        //$$     if (r != null) {
        //$$         r.addLayer(new com.axeliscore.vestir.client.CapaVestuario(r));
        //$$         r.addLayer(new com.axeliscore.anim.client.CapaExtras(r));
        //$$     }
        //$$ }
        //#elif MC >= 1.20.2
        //$$ for (net.minecraft.client.resources.PlayerSkin.Model t : e.getSkins()) {
        //$$     net.minecraft.client.renderer.entity.player.PlayerRenderer r = e.getPlayerSkin(t);
        //$$     if (r != null) {
        //$$         r.addLayer(new com.axeliscore.vestir.client.CapaVestuario(r));
        //$$         r.addLayer(new com.axeliscore.anim.client.CapaExtras(r));
        //$$     }
        //$$ }
        //#else
        for (String t : e.getSkins()) {
            net.minecraft.client.renderer.entity.player.PlayerRenderer r = e.getSkin(t);
            if (r != null) {
                r.addLayer(new com.axeliscore.vestir.client.CapaVestuario(r));
                r.addLayer(new com.axeliscore.anim.client.CapaExtras(r));
            }
        }
        //#endif
        for (String t : new String[] {"armor_stand", "zombie", "husk", "drowned", "skeleton", "stray", "wither_skeleton"}) {
            vestir(e, com.axeliscore.plat.Plat.tipo("minecraft:" + t));
        }
    }

    /** Los soportes para armadura y los monstruos con forma de persona también muestran lo que se viste ({@link com.axeliscore.vestir.SeViste}). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void vestir(EntityRenderersEvent.AddLayers e, net.minecraft.world.entity.EntityType<?> t) {
        //#if MC >= 26.1
        //$$ Object r = e.getEntityRenderer((net.minecraft.world.entity.EntityType) t);
        //#elif MC >= 1.21
        //$$ Object r = e.getEntityRenderer((net.minecraft.world.entity.EntityType) t);
        //#else
        Object r = e.getRenderer((net.minecraft.world.entity.EntityType) t);
        //#endif
        if (r instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer l && l.getModel() instanceof net.minecraft.client.model.HumanoidModel) {
            l.addLayer(new com.axeliscore.vestir.client.CapaPuesta(l));
        }
    }

    //#if MC < 1.21.2
    /** Los modelos ya están armados: las caras iguales comparten sus datos (menos memoria). */
    @SubscribeEvent
    public static void onModels(net.minecraftforge.client.event.ModelEvent.BakingCompleted e) {
        com.axeliscore.rendimiento.client.ModelosIguales.alCargarModelos(e);
    }

    /** Los shaders propios (F8, pestaña Shaders). */
    @SubscribeEvent
    public static void onShaders(net.minecraftforge.client.event.RegisterShadersEvent e) {
        com.axeliscore.shaders.client.Sombreado.alRegistrar(e);
    }
    //#endif

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent e) {
        com.axeliscore.vestir.client.VestuarioCliente.init();
        com.axeliscore.forma.client.FormasCliente.init();
        com.axeliscore.fx.client.MareoCliente.init();
        com.axeliscore.anim.client.PosesJugadorCliente.init();
        com.axeliscore.cine.client.CamaraCine.init();
        if (com.axeliscore.Ejemplos.activos()) {
            // prendas de muestra (para las pruebas y como ejemplo): un overol tipo piel con número y un sombrero de Blockbench
            com.axeliscore.vestir.client.VestuarioCliente.registrar(Ids.core("overol"), com.axeliscore.vestir.client.Prenda
                    .piel(Ids.core("textures/prenda/overol.png")).sin(com.axeliscore.vestir.client.Prenda.Parte.CABEZA,
                            com.axeliscore.vestir.client.Prenda.Parte.BRAZO_DER, com.axeliscore.vestir.client.Prenda.Parte.BRAZO_IZQ)
                    .decorar((c, l) -> {
                        String n = com.axeliscore.plat.Nbt.s(c.datos(), "numero");
                        if (!n.isEmpty()) {
                            l.texto(com.axeliscore.vestir.client.Prenda.Parte.CUERPO, n, 0F, 6.5F, -2F - l.inflado() - 0.03F, 0.3F, 0xFFEFE6C8,
                                    false);
                        }
                    }));
            com.axeliscore.vestir.client.VestuarioCliente.registrar(Ids.core("sombrero"), com.axeliscore.vestir.client.Prenda
                    .modelo(Ids.core("geo/sombrero.geo.json"), Ids.core("textures/prenda/sombrero.png")));
        }
        CoreClientEvents.register();
        com.axeliscore.rendimiento.client.RendimientoCliente.init();
        com.axeliscore.arma.client.ArmasCliente.init();
        com.axeliscore.combat.client.CombateHud.init();
        com.axeliscore.combat.client.BarraJefe.init();
        com.axeliscore.combat.client.MusicaJefe.init();
        com.axeliscore.npc.client.NpcCliente.init();
        com.axeliscore.fx.client.EfectosCliente.init();
        com.axeliscore.fx.client.Hud.add((g, w, h) -> com.axeliscore.anim.client.EstudioArchivos.revisar());
        com.axeliscore.fx.client.Hud.add(com.axeliscore.rendimiento.client.MostrarFps::dibujar);
        com.axeliscore.ui.ScreenRegistry.register(AxelisCore.MODID + ":demo", com.axeliscore.ui.DemoScreen::new);
        com.axeliscore.ui.ScreenRegistry.register(com.axeliscore.anim.mc.EstudioServidor.PANTALLA, com.axeliscore.anim.client.EstudioScreen::new);
        //#if MC < 1.20.5
        // grabar videos (tomas cuadro por cuadro, tercera persona, actores): solo con -Daxcore.grabar=si
        com.axeliscore.video.client.Grabadora.init();
        //#endif
        com.axeliscore.test.ClientTest.startIfEnabled();
    }

    /** Capa del Core encima de todo: destellos, viñetas, títulos grandes y avisos. */
    //#if MC >= 1.20.5
    //$$ @SubscribeEvent
    //$$ public static void onOverlays(AddGuiOverlayLayersEvent e) {
    //$$     e.getLayeredDraw().add(Ids.core("fx"), (gg, delta) -> com.axeliscore.fx.client.FxClient.render(new G(gg), gg.guiWidth(), gg.guiHeight()));
    //$$     // (API 16) con un arma en la mano no se dibuja la cruz de Minecraft (el arma dibuja la suya)
    //$$     try {
    //$$         var raiz = e.getLayeredDraw();
    //$$         var pila = raiz.locateStack(net.minecraftforge.client.gui.overlay.ForgeLayeredDraw.CROSSHAIR).orElse(raiz);
    //$$         pila.addConditionTo(net.minecraftforge.client.gui.overlay.ForgeLayeredDraw.CROSSHAIR,
    //$$                 () -> com.axeliscore.arma.client.ArmasCliente.enMano() == null);
    //$$     } catch (RuntimeException ex) {
    //$$         com.axeliscore.AxelisCore.LOGGER.warn("Axelis Core: no se pudo esconder la cruz con las armas", ex);
    //$$     }
    //$$ }
    //#else
    @SubscribeEvent
    public static void onOverlays(RegisterGuiOverlaysEvent e) {
        e.registerAboveAll("fx", (gui, gg, pt, w, h) -> com.axeliscore.fx.client.FxClient.render(new G(gg), w, h));
    }
    //#endif
}
