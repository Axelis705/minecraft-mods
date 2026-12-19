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
    private static final ResourceLocation[] RETRATOS = new ResourceLocation[Elemento.values().length * Elemento.FORMAS];
    private static final Vec3 ARRIBA = new Vec3(0, 1, 0);

    static {
        for (Elemento e : Elemento.values()) {
            for (int f = 0; f < Elemento.FORMAS; f++) {
                RETRATOS[e.variante(f)] = Ids.rl(Spiritlings.MODID, "textures/gui/retrato/" + e.id + "_" + f + ".png");
            }
        }
    }

    private ModClient() {
    }

    /** El retrato (96x96) de ese espiritín en esa forma (0 cría, 1 evolucionado, 2 forma final). */
    public static ResourceLocation retrato(Elemento e, int forma) {
        return RETRATOS[e.variante(forma)];
    }

    /** La forma de ese espiritín según los datos del jugador. */
    public static int forma(CompoundTag t, Elemento e) {
        return forma(t, e.id);
    }

    public static int forma(CompoundTag t, String id) {
        return Nbt.b(t, id + ".mayor") ? 2 : Nbt.b(t, id + ".evo") ? 1 : 0;
    }

    /** El nombre que le puso el jugador, o el de fábrica (con su número si hay otro igual). */
    public static String nombre(CompoundTag t, Elemento e) {
        return nombre(t, e.id);
    }

    public static String nombre(CompoundTag t, String id) {
        return Espiritus.nombre(t, id).getString();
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
        // se le hace clic agachado, con una golosina o una etiqueta en la mano, o cuando te espera quieto delante de ti y no traes
        // una herramienta ni un arma: así no estorba al picar ni al pelear
        CamaraJinete.init();
        JineteCliente.init();
        Espiritin.primeraPersona = ent -> {
            var yo = Minecraft.getInstance().player;
            return yo != null && ent.hasPassenger(yo) && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        };
        Espiritin.tocable = ent -> {
            var yo = Minecraft.getInstance().player;
            if (yo == null) {
                return false;
            }
            if (ent.hasPassenger(yo)) {
                return false; // lo vas montando: tus clics van a lo que tienes enfrente, no a él
            }
            var mano = yo.getMainHandItem();
            if (ent.mayor() && mano.isEmpty()) {
                return true; // al adulto se le hace clic con la mano vacía para montarlo
            }
            if (yo.isShiftKeyDown() || mano.getItem() == com.spiritlings.registry.ModRegistry.GOLOSINA.get()
                    || "minecraft:name_tag".equals(com.axeliscore.plat.Plat.itemId(mano.getItem()))) {
                return true;
            }
            boolean quieto = ent.position().distanceToSqr(ent.xo, ent.yo, ent.zo) < 0.0004 && yo.getDeltaMovement().horizontalDistanceSqr() < 0.001;
            net.minecraft.world.phys.Vec3 hacia = ent.position().add(0, ent.getBbHeight() * 0.5, 0).subtract(yo.getEyePosition());
            boolean delante = hacia.lengthSqr() < 36 && hacia.normalize().dot(yo.getLookAngle()) > 0.6;
            return quieto && delante && !mano.isDamageableItem();
        };
        // montándolo: salto para subir, correr para ir rápido
        Espiritin.subir = () -> Minecraft.getInstance().options.keyJump.isDown();
        Espiritin.turbo = () -> Minecraft.getInstance().options.keySprint.isDown();
        // el brillito que va soltando (más seguido el evolucionado)
        Espiritin.aura = ent -> {
            if (ent.tickCount % (ent.mayor() ? 3 : ent.evolucionado() ? 5 : 8) == 0) {
                com.axeliscore.fx.client.EfectosCliente.lanzar(Spiritlings.MODID + ":aura_" + ent.elemento().id, ent.position().add(0, 0.3, 0), ARRIBA,
                        ent.mayor() ? 1.5F : ent.evolucionado() ? 1.25F : 1F);
            }
        };
        Escenario.registrar();
        //#if MC < 1.20.5
        VideoEspiritus.registrar();
        Recetas.registrar();
        //#endif
    }
}
