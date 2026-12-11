package com.harvestcrops.client;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.client.GeoEntityRenderer;
import com.axeliscore.plat.Ids;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.enemigo.Senuelo;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** (Cliente) Los señuelos: el modelo del Espantapájaros Maldito más chico, con su propia textura (paja deslavada, brasa roja en la cara). */
public class SenueloRenderer extends GeoEntityRenderer<Senuelo> {
    private static final float ESCALA = 0.72F;
    private static final ResourceLocation TEX = Ids.rl(HarvestCrops.MODID, "textures/entity/senuelo.png");

    public SenueloRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, Ids.rl(HarvestCrops.MODID, "geo/espantajo.geo.json"), 0.5F, Ids.rl(HarvestCrops.MODID, "animations/espantajo.animation.json"));
    }

    @Override
    protected ResourceLocation texture(Senuelo e) {
        return TEX;
    }

    @Override
    protected float modelScale(Senuelo e) {
        return ESCALA;
    }

    @Override
    protected void fill(Senuelo e, float pt, GeoEntityRenderer.Snap s) {
        super.fill(e, pt, s);
        // una brasa en la cara que suelta chispitas
        if (e.isAlive() && Math.random() < 0.2) {
            double a = Math.toRadians(e.yBodyRot);
            double x = e.getX() - Math.sin(a) * 0.3, z = e.getZ() + Math.cos(a) * 0.3;
            com.axeliscore.fx.client.Brillos.add(com.axeliscore.fx.client.Brillos.LUZ, x, e.getY() + 3.1 * ESCALA, z, 0, 0.015, 0, 0xFF3020,
                    0xFF9030, 0.08F, 0.02F, 16, 0, 0.95F, 0.9F);
        }
    }

    @Override
    protected void setupLayers(AnimHost h) {
        h.animator().layer("base");
        h.animator().layer("action");
    }
}
