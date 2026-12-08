package com.harvestcrops.client;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.client.GeoEntityRenderer;
import com.axeliscore.plat.Ids;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.enemigo.Cuervo;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

/**
 * (Cliente) Los cuervos: un solo modelo con sus animaciones (volar, planear, picotear, graznar, dolor y caída) y una textura por tipo (el
 * ladrón con antifaz, el blindado con su casco y pechera de hierro, el cuervito más chico y pardo).
 */
public class CuervoRenderer extends GeoEntityRenderer<Cuervo> {
    private final ResourceLocation tex;
    private final float escala;

    public CuervoRenderer(EntityRendererProvider.Context ctx, Cuervo.Tipo tipo) {
        super(ctx, Ids.rl(HarvestCrops.MODID, "geo/cuervo.geo.json"), 0.35F * tipo.escala, Ids.rl(HarvestCrops.MODID,
                "animations/cuervo.animation.json"));
        String n = switch (tipo) {
            case COMUN -> "cuervo";
            case CUERVITO -> "cuervito";
            default -> "cuervo_" + tipo.name().toLowerCase(Locale.ROOT);
        };
        this.tex = Ids.rl(HarvestCrops.MODID, "textures/entity/" + n + ".png");
        this.escala = tipo.escala;
    }

    @Override
    protected ResourceLocation texture(Cuervo e) {
        return tex;
    }

    @Override
    protected float modelScale(Cuervo e) {
        return escala * (e.furioso() ? 1.25F : 1F);
    }

    @Override
    protected int tint(Cuervo e) {
        return e.furioso() ? 0xFFFF9C8C : 0xFFFFFFFF;
    }

    @Override
    protected void fill(Cuervo e, float pt, GeoEntityRenderer.Snap s) {
        super.fill(e, pt, s);
        // el furioso suelta chispitas rojas (que se note de lejos)
        if (e.furioso() && e.isAlive() && Math.random() < 0.25) {
            double a = Math.random() * Math.PI * 2, r = 0.4 * escala;
            com.axeliscore.fx.client.Brillos.add(com.axeliscore.fx.client.Brillos.LUZ, e.getX() + Math.cos(a) * r, e.getY() + 0.3 + Math.random() * 0.5,
                    e.getZ() + Math.sin(a) * r, 0, 0.01, 0, 0xFF4030, 0xFF9020, 0.1F, 0.02F, 14, 0, 0.95F, 0.9F);
        }
    }

    @Override
    protected void setupLayers(AnimHost h) {
        h.animator().layer("base");
        h.animator().layer("action");
    }
}
