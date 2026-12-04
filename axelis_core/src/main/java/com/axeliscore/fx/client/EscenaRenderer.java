package com.axeliscore.fx.client;

import com.axeliscore.fx.Escena;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.CoreEntityRenderer;
import com.axeliscore.plat.client.Draw;
import com.axeliscore.plat.client.VB;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Dibuja lo que arma {@link Brillos}: las luces se suman (brillan en la oscuridad) y el humo es transparente con la luz del lugar. */
public class EscenaRenderer extends CoreEntityRenderer<Escena, Brillos.Foto> {
    static final ResourceLocation LUZ = Ids.core("textures/fx/luz.png");
    static final ResourceLocation CHISPA = Ids.core("textures/fx/chispa.png");
    static final ResourceLocation DESTELLO = Ids.core("textures/fx/destello.png");
    static final ResourceLocation ONDA = Ids.core("textures/fx/onda.png");
    static final ResourceLocation RAYO = Ids.core("textures/fx/rayo.png");
    static final ResourceLocation HUMO = Ids.core("textures/fx/humo.png");

    public EscenaRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    protected Brillos.Foto snap(Escena e, float partial) {
        return Brillos.foto(e, partial);
    }

    @Override
    protected void draw(Brillos.Foto f, PoseStack ps, Draw d, int light) {
        // un pincel por textura (cada uno se termina antes de pedir el siguiente); el humo al final
        luz(d, LUZ, f.luz, ps);
        luz(d, CHISPA, f.chispa, ps);
        luz(d, DESTELLO, f.destello, ps);
        luz(d, ONDA, f.onda, ps);
        luz(d, RAYO, f.rayo, ps);
        if (f.humo.n > 0) {
            emitir(d.translucent(HUMO), f.humo, ps, false);
        }
    }

    private static void luz(Draw d, ResourceLocation tex, Brillos.Capa c, PoseStack ps) {
        if (c.n > 0) {
            emitir(d.luz(tex), c, ps, true);
        }
    }

    private static void emitir(VB vb, Brillos.Capa c, PoseStack ps, boolean suma) {
        PoseStack.Pose p = ps.last();
        float[] v = c.v;
        int ov = OverlayTexture.NO_OVERLAY;
        for (int q = 0; q + 40 <= c.n; q += 40) {
            for (int k = 0; k < 4; k++) {
                put(vb, p, v, q + k * 10, ov, suma);
            }
            // también por detrás (si el pincel no dibuja las caras de atrás)
            if (!suma || !Draw.LUZ_DOS_CARAS) {
                for (int k = 3; k >= 0; k--) {
                    put(vb, p, v, q + k * 10, ov, suma);
                }
            }
        }
    }

    private static void put(VB vb, PoseStack.Pose p, float[] v, int o, int ov, boolean suma) {
        int a = suma ? 255 : Math.round(v[o + 8] * 255);
        vb.v(p, v[o], v[o + 1], v[o + 2], Math.round(v[o + 5] * 255), Math.round(v[o + 6] * 255), Math.round(v[o + 7] * 255), a, v[o + 3],
                v[o + 4], ov, (int) v[o + 9], 0, 1, 0);
    }
}
