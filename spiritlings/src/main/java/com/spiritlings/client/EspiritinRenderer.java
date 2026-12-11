package com.spiritlings.client;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.client.GeoEntityRenderer;
import com.axeliscore.plat.Ids;
import com.spiritlings.Spiritlings;
import com.spiritlings.espiritu.Elemento;
import com.spiritlings.espiritu.Espiritin;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Dibuja al espiritín: un modelo y una textura por elemento y forma (cría o evolucionado); todos comparten animaciones. */
public class EspiritinRenderer extends GeoEntityRenderer<Espiritin> {
    private static final ResourceLocation[] GEO = new ResourceLocation[Elemento.values().length * 2], TEX = new ResourceLocation[GEO.length];

    static {
        for (Elemento e : Elemento.values()) {
            for (int f = 0; f < 2; f++) {
                String n = "spiritling_" + e.id + "_" + f;
                GEO[e.ordinal() * 2 + f] = Ids.rl(Spiritlings.MODID, "geo/" + n + ".geo.json");
                TEX[e.ordinal() * 2 + f] = Ids.rl(Spiritlings.MODID, "textures/entity/" + n + ".png");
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
        return e.evolucionado() ? 1.4F : 1.05F;
    }

    /** Es un espíritu: tiene luz propia, así que de noche no se ve oscuro (y el de fuego y el de luz, más). */
    @Override
    protected int getBlockLightLevel(Espiritin e, net.minecraft.core.BlockPos pos) {
        return Math.max(e.evolucionado() ? 13 : 12, super.getBlockLightLevel(e, pos));
    }

    @Override
    protected void setupLayers(AnimHost h) {
        h.animator().layer("base");
        h.animator().layer("action");
    }
}
