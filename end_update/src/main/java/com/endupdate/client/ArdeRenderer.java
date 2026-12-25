package com.endupdate.client;

import com.axeliscore.anim.Animated;
import com.axeliscore.anim.Geo;
import com.axeliscore.anim.client.GeoAssets;
import com.axeliscore.anim.client.GeoRenderer;
import com.axeliscore.client.SimpleGeoRenderer;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.Draw;
import com.endupdate.EndUpdate;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.function.ToIntFunction;

/** Un modelo de End Update con su segunda textura: lo que arde (letras, cristales), que se suma encima a plena luz. */
public class ArdeRenderer<T extends Entity & Animated> extends SimpleGeoRenderer<T> {
    private final ResourceLocation geo, tex;
    private final ToIntFunction<T> color;

    public ArdeRenderer(EntityRendererProvider.Context c, String nombre, float sombra, float escala, ToIntFunction<T> color) {
        super(c, EndUpdate.MODID, nombre, sombra, escala);
        this.geo = Ids.rl(EndUpdate.MODID, "geo/" + nombre + "_brillo.geo.json");
        this.tex = Ids.rl(EndUpdate.MODID, "textures/entity/" + nombre + "_brillo.png");
        this.color = color;
    }

    @Override
    protected void fill(T e, float pt, Snap s) {
        super.fill(e, pt, s);
        s.host.data.put("brillo", color.applyAsInt(e));
    }

    @Override
    protected void drawExtra(Snap s, Geo g, GeoRenderer.Frame f, PoseStack ps, Draw d) {
        arde(s, g, f, d, geo, tex);
    }

    static void arde(Snap s, Geo g, GeoRenderer.Frame f, Draw d, ResourceLocation geo, ResourceLocation tex) {
        Geo a = GeoAssets.geo(geo);
        if (!s.invisible && a != null && a.bones.length == g.bones.length) {
            GeoRenderer.draw(a, s.host.pose(), f, d.luz(tex), GeoRenderer.Pass.ALL, 0xF000F0, OverlayTexture.NO_OVERLAY, s.host.data.get("brillo") instanceof Integer c ? c : 0xFFFFFFFF);
        }
    }
}
