package com.spiritlings.client;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.client.GeoEntityRenderer;
import com.axeliscore.plat.Ids;
import com.spiritlings.Spiritlings;
import com.spiritlings.espiritu.Elemento;
import com.spiritlings.espiritu.Espiritin;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Dibuja al espiritín: un modelo y una textura por elemento y forma (cría, evolucionado y forma final); todos comparten animaciones. */
public class EspiritinRenderer extends GeoEntityRenderer<Espiritin> {
    private static final ResourceLocation[] GEO = new ResourceLocation[Elemento.values().length * Elemento.FORMAS], TEX = new ResourceLocation[GEO.length];

    static {
        for (Elemento e : Elemento.values()) {
            for (int f = 0; f < Elemento.FORMAS; f++) {
                String n = "spiritling_" + e.id + "_" + f;
                GEO[e.variante(f)] = Ids.rl(Spiritlings.MODID, "geo/" + n + ".geo.json");
                TEX[e.variante(f)] = Ids.rl(Spiritlings.MODID, "textures/entity/" + n + ".png");
            }
        }
    }

    public EspiritinRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, GEO[0], 0.22F, Ids.rl(Spiritlings.MODID, "animations/spiritling.animation.json"));
    }

    private static int forma(Espiritin e) {
        return Math.max(0, Math.min(GEO.length - 1, e.variant()));
    }

    @Override
    protected ResourceLocation geoDe(Espiritin e) {
        return GEO[forma(e)];
    }

    @Override
    protected ResourceLocation texture(Espiritin e) {
        return TEX[forma(e)];
    }

    @Override
    protected float modelScale(Espiritin e) {
        // los modelos ya son de tamaños muy distintos (bebé, joven, adulto): esto solo los afina
        // de adulto, si lo montas, se hace grande para cargarte
        return e.mayor() ? (e.isVehicle() ? 2.2F : 1.0F) : e.evolucionado() ? 0.9F : 0.8F;
    }

    /** Es un espíritu: tiene luz propia, así que de noche no se ve oscuro (y el de fuego y el de luz, más). */
    @Override
    protected int getBlockLightLevel(Espiritin e, net.minecraft.core.BlockPos pos) {
        return Math.max(12 + e.forma(), super.getBlockLightLevel(e, pos));
    }

    /** Lo que lleva en la manita: de frente y derechito, a su lado (como quien enseña una flor), no tumbado como en una mano humana. */
    @Override
    protected void drawExtra(Snap s, com.axeliscore.anim.Geo geo, com.axeliscore.anim.client.GeoRenderer.Frame f, com.mojang.blaze3d.vertex.PoseStack ps,
            com.axeliscore.plat.client.Draw d) {
        if (s.mainHand.isEmpty() || s.invisible) {
            return;
        }
        int b = geo.bone("objeto");
        if (b < 0) {
            return;
        }
        ps.pushPose();
        atBone(f, b, ps);
        // el modelo se dibuja de cabeza (como todos los de Minecraft): se endereza, y se achica al tamaño del espiritín
        ps.mulPose(new org.joml.Quaternionf().rotationZ((float) Math.PI));
        ps.scale(0.42F, 0.42F, 0.42F);
        d.item(s.mainHand, net.minecraft.world.item.ItemDisplayContext.FIXED, ps, s.light, net.minecraft.client.Minecraft.getInstance().level, 0);
        ps.popPose();
    }

    @Override
    protected void setupLayers(AnimHost h) {
        h.animator().layer("base");
        h.animator().layer("action");
    }
}
