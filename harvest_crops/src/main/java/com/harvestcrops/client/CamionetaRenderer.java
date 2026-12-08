package com.harvestcrops.client;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.client.GeoEntityRenderer;
import com.axeliscore.plat.Ids;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.tienda.Camioneta;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** (Cliente) La camioneta de "???": su modelo con las llantas que giran, el toldo que sube y la compuerta que baja. */
public class CamionetaRenderer extends GeoEntityRenderer<Camioneta> {
    private static final ResourceLocation TEX = Ids.rl(HarvestCrops.MODID, "textures/entity/camioneta.png");

    public CamionetaRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, Ids.rl(HarvestCrops.MODID, "geo/camioneta.geo.json"), 1.8F, Ids.rl(HarvestCrops.MODID, "animations/camioneta.animation.json"));
    }

    @Override
    protected ResourceLocation texture(Camioneta e) {
        return TEX;
    }

    @Override
    protected void setupLayers(AnimHost h) {
        h.animator().layer("base");
        h.animator().layer("accion");
    }
}
