package com.divinepacts.client;

import com.axeliscore.anim.client.GeoEntityRenderer;
import com.axeliscore.plat.Ids;
import com.divinepacts.DivinePacts;
import com.divinepacts.poder.Aparicion;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/** Dibuja una {@link Aparicion}: el modelo, la animación y la textura que diga su tipo. */
public class AparicionRenderer extends GeoEntityRenderer<Aparicion> {
    private static final String BASE = "poseidon";
    private final Map<String, ResourceLocation[]> archivos = new HashMap<>();

    public AparicionRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, Ids.rl(DivinePacts.MODID, "geo/poder/" + BASE + ".geo.json"), 0F, Ids.rl(DivinePacts.MODID, "animations/poder/" + BASE + ".animation.json"));
    }

    /** {geo, animación, textura} del tipo de esa aparición. */
    private ResourceLocation[] de(Aparicion e) {
        String t = e.tipo().isEmpty() ? BASE : e.tipo();
        return archivos.computeIfAbsent(t, k -> new ResourceLocation[] {Ids.rl(DivinePacts.MODID, "geo/poder/" + k + ".geo.json"),
                Ids.rl(DivinePacts.MODID, "animations/poder/" + k + ".animation.json"), Ids.rl(DivinePacts.MODID, "textures/poder/" + k + ".png")});
    }

    @Override
    protected ResourceLocation geoDe(Aparicion e) {
        return de(e)[0];
    }

    @Override
    protected ResourceLocation[] animsDe(Aparicion e) {
        return new ResourceLocation[] {de(e)[1]};
    }

    @Override
    protected ResourceLocation texture(Aparicion e) {
        return de(e)[2];
    }
}
