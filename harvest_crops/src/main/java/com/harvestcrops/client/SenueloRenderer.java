package com.harvestcrops.client;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.client.GeoEntityRenderer;
import com.axeliscore.fx.client.Brillos;
import com.axeliscore.plat.Ids;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.enemigo.Espantajo;
import com.harvestcrops.enemigo.Senuelo;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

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
        if (!e.isAlive()) {
            return;
        }
        // una brasa en la cara que suelta chispitas
        if (Math.random() < 0.2) {
            double a = Math.toRadians(e.yBodyRot);
            double x = e.getX() - Math.sin(a) * 0.3, z = e.getZ() + Math.cos(a) * 0.3;
            Brillos.add(Brillos.LUZ, x, e.getY() + 3.1 * ESCALA, z, 0, 0.015, 0, 0xFF3020, 0xFF9030, 0.08F, 0.02F, 16, 0, 0.95F, 0.9F);
        }
        // el hilo de luz hasta su jefe (lo protege mientras viva): rayitas que corren del señuelo al espantapájaros
        int id = e.jefeId();
        if (id > 0 && Math.random() < 0.45 && e.level().getEntity(id) instanceof Espantajo j && j.isAlive() && !j.isInvisible()) {
            boolean podrida = j.fase() >= 2;
            int c1 = podrida ? 0x7CFF4A : 0xFF8A2A, c2 = podrida ? 0xD8FF9A : 0xFFD27A;
            double ax = Mth.lerp(pt, e.xo, e.getX()), ay = Mth.lerp(pt, e.yo, e.getY()) + 1.9, az = Mth.lerp(pt, e.zo, e.getZ());
            double bx = Mth.lerp(pt, j.xo, j.getX()), by = Mth.lerp(pt, j.yo, j.getY()) + 2.4, bz = Mth.lerp(pt, j.zo, j.getZ());
            Brillos.add(Brillos.TRAZO, ax, ay, az, bx - ax, by - ay, bz - az, c1, c2, 0.06F, 1.4F, 14, 0, 1F, 1.3F);
            double k = Math.random();
            Brillos.add(Brillos.LUZ, ax + (bx - ax) * k, ay + (by - ay) * k, az + (bz - az) * k, 0, 0.004, 0, c1, c2, 0.14F, 0.04F, 12, 0, 0.95F,
                    1.1F);
        }
    }

    @Override
    protected void setupLayers(AnimHost h) {
        h.animator().layer("base");
        h.animator().layer("action");
    }
}
