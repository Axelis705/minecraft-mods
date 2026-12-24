package com.celular.client;

import com.celular.HazEntity;
import com.celular.plat.Ids;
import com.celular.plat.client.Draw;
import com.celular.plat.client.MundoRenderer;
import com.celular.plat.client.VB;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Dibuja el haz de las linternas que arma {@link Haz} (luz que se suma: brilla en la oscuridad y no tapa nada). */
public class HazRenderer extends MundoRenderer<HazEntity, Haz.Foto> {
    static final ResourceLocation SPOT = Ids.mod("textures/misc/linterna_spot.png");
    static final ResourceLocation HAZ = Ids.mod("textures/misc/linterna_haz.png");
    static final ResourceLocation MOTA = Ids.mod("textures/misc/linterna_mota.png");
    static final ResourceLocation HALO = Ids.mod("textures/misc/linterna_halo.png");

    public HazRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    protected Haz.Foto snap(HazEntity e, float partial) {
        return Haz.foto(e, partial);
    }

    @Override
    protected void draw(Haz.Foto f, PoseStack ps, Draw d) {
        if (com.celular.plat.client.Shaders.sombra()) {
            return;                          // la luz y las letras no hacen sombra
        }
        // un pincel por textura, y cada uno se termina antes de pedir el siguiente
        boolean sh = com.celular.plat.client.Shaders.enUso();        // los shaders multiplican la luz que se suma: mucho menos
        if (!com.celular.plat.client.Shaders.quema()) {
            capa(d, SPOT, f.spot, ps, sh ? 0.4F : 1F);
            capa(d, HAZ, f.cono, ps, sh ? 0.12F : 1F);
            capa(d, MOTA, f.motas, ps, sh ? 0.5F : 1F);
            capa(d, HALO, f.halo, ps, sh ? 0.4F : 1F);
        }
        for (LetrasMundo.Lote l : f.letras) {
            VB vb = l.tipo == 1 ? d.pieza(l.tex) : l.tipo == 3 ? d.glow(l.tex) : d.texto(l.tex, l.encima, l.tipo == 4);
            int caras = l.tipo == 3 && !Draw.LUZ_DOS_CARAS ? 8 : 4;
            PoseStack.Pose p = ps.last();
            for (int i = 0; i < l.n; i++) {
                for (int m = 0; m < caras; m++) {
                    int k = m < 4 ? m : 7 - m;
                    int c = l.c[i * 4 + k];
                    if (sh && l.tipo == 3) {
                        c = c & 0xFF000000 | c >> 1 & 0x7F7F7F;
                    }
                    int o = i * 20 + k * 5;
                    vb.v(p, l.v[o], l.v[o + 1], l.v[o + 2], c >> 16 & 255, c >> 8 & 255, c & 255, c >>> 24, l.v[o + 3], l.v[o + 4], OverlayTexture.NO_OVERLAY,
                            l.tipo == 1 ? l.luz : 0xF000F0, l.nor[i * 3], l.nor[i * 3 + 1], l.nor[i * 3 + 2]);
                }
            }
        }
    }

    private static void capa(Draw d, ResourceLocation tex, Haz.Capa c, PoseStack ps, float k0) {
        if (c.n == 0) {
            return;
        }
        VB vb = d.glow(tex);
        PoseStack.Pose p = ps.last();
        float[] v = c.v;
        int light = 0xF000F0, ov = OverlayTexture.NO_OVERLAY;
        for (int q = 0; q + 32 <= c.n; q += 32) {
            // de los dos lados (el pincel de luz no dibuja las caras de atrás)
            for (int k = 0; k < 4; k++) {
                put(vb, p, v, q + k * 8, light, ov, k0);
            }
            if (!Draw.LUZ_DOS_CARAS) {
                for (int k = 3; k >= 0; k--) {
                    put(vb, p, v, q + k * 8, light, ov, k0);
                }
            }
        }
    }

    private static void put(VB vb, PoseStack.Pose p, float[] v, int o, int light, int ov, float k) {
        vb.v(p, v[o], v[o + 1], v[o + 2], Math.round(v[o + 5] * 255 * k), Math.round(v[o + 6] * 255 * k), Math.round(v[o + 7] * 255 * k), 255, v[o + 3],
                v[o + 4], ov, light, 0, 1, 0);
    }
}
