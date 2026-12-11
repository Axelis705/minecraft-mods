package com.spiritlings.client;

import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Nbt;
import com.axeliscore.ui.Teclas;
import com.spiritlings.Spiritlings;
import com.spiritlings.espiritu.Elemento;
import com.spiritlings.espiritu.Espiritin;
import com.spiritlings.espiritu.Espiritus;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Lo del cliente: el dibujante del espiritín, su brillito, la ventana, el HUD y el escenario de la prueba con fotos. */
@Mod.EventBusSubscriber(modid = Spiritlings.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ModClient {
    private static final ResourceLocation[] RETRATOS = new ResourceLocation[Elemento.values().length * 2];
    private static final Vec3 ARRIBA = new Vec3(0, 1, 0);

    static {
        for (Elemento e : Elemento.values()) {
            for (int f = 0; f < 2; f++) {
                RETRATOS[e.ordinal() * 2 + f] = Ids.rl(Spiritlings.MODID, "textures/gui/retrato/" + e.id + "_" + f + ".png");
            }
        }
    }

    private ModClient() {
    }

    /** El retrato (96x96) de ese espiritín, de cría o evolucionado. */
    public static ResourceLocation retrato(Elemento e, boolean evo) {
        return RETRATOS[e.ordinal() * 2 + (evo ? 1 : 0)];
    }

    /** El nombre que le puso el jugador, o el de fábrica. */
    public static String nombre(CompoundTag t, Elemento e) {
        String n = Nbt.s(t, e.id + ".nombre");
        return n.isEmpty() ? Component.translatable(e.nombre()).getString() : n;
    }

    /** Una tecla tal como la tiene puesta el jugador. */
    public static String tecla(Teclas.Tecla t, String porDefecto) {
        if (t != null && t.mapping instanceof net.minecraft.client.KeyMapping k) {
            String s = k.getTranslatedKeyMessage().getString();
            return s.length() == 1 ? s.toUpperCase(java.util.Locale.ROOT) : s;
        }
        return porDefecto;
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(com.spiritlings.registry.ModRegistry.ESPIRITIN.get(), EspiritinRenderer::new);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent e) {
        com.axeliscore.ui.ScreenRegistry.register(Espiritus.PANTALLA, EspirituScreen::new);
        com.axeliscore.fx.client.Hud.add(HudEspiritu::dibujar);
        // solo se le puede hacer clic agachado (o con una golosina o una etiqueta en la mano): así no estorba al picar ni al pelear
        Espiritin.tocable = () -> {
            var yo = Minecraft.getInstance().player;
            return yo != null && (yo.isShiftKeyDown() || yo.getMainHandItem().getItem() == com.spiritlings.registry.ModRegistry.GOLOSINA.get()
                    || "minecraft:name_tag".equals(com.axeliscore.plat.Plat.itemId(yo.getMainHandItem().getItem())));
        };
        // el brillito que va soltando (más seguido el evolucionado)
        Espiritin.aura = ent -> {
            if (ent.tickCount % (ent.evolucionado() ? 5 : 8) == 0) {
                com.axeliscore.fx.client.EfectosCliente.lanzar(Spiritlings.MODID + ":aura_" + ent.elemento().id, ent.position().add(0, 0.3, 0), ARRIBA,
                        ent.evolucionado() ? 1.25F : 1F);
            }
        };
        Escenario.registrar();
        //#if MC < 1.20.5
        VideoEspiritus.registrar();
        //#endif
    }
}
