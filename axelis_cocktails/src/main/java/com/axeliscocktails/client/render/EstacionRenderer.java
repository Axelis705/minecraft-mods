package com.axeliscocktails.client.render;

import com.axeliscocktails.Cocktails;
import com.axeliscocktails.bar.EstacionBE;
import com.axeliscocktails.bar.Orientado;
import com.axeliscocktails.bebida.Ingredientes;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.CoreBER;
import com.axeliscore.plat.client.Draw;
import com.axeliscore.plat.client.VB;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * (Cliente) Lo que se ve en la barra de coctelería: la coctelera (tiembla al agitar), la copa o la bebida servida, los ingredientes que se
 * van echando (flotan sobre la barra, girando despacio, con su cantidad) y el chorro de color al servir.
 */
public class EstacionRenderer extends CoreBER<EstacionBE> {
    private static final ResourceLocation CHORRO = Ids.rl(Cocktails.MODID, "textures/entity/chorro.png");

    public EstacionRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    protected void draw(EstacionBE be, float partial, PoseStack ps, Draw d, int light, int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        long now = be.getLevel().getGameTime();
        float t = now + partial;
        Direction f = be.getBlockState().hasProperty(Orientado.FRENTE) ? be.getBlockState().getValue(Orientado.FRENTE) : Direction.NORTH;
        int seed = (int) be.getBlockPos().asLong();
        ps.pushPose();
        ps.translate(0.5, 1.0, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(-f.toYRot() + 180));
        // la coctelera, atrás a la izquierda (tiembla un segundo después de agitar)
        ps.pushPose();
        float ag = t - be.agitadoEn;
        float tiembla = ag >= 0 && ag < 20 ? (1 - ag / 20F) : 0;
        ps.translate(-0.28 + Math.sin(t * 3.1) * 0.02 * tiembla, 0.32, 0.22);
        ps.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(t * 2.3) * 12 * tiembla));
        ps.scale(0.6F, 0.6F, 0.6F);
        d.item(ModRegistry.stack("coctelera"), ItemDisplayContext.FIXED, ps, light, be.getLevel(), seed);
        ps.popPose();
        // la copa o la bebida, al frente al centro
        ItemStack copa = !be.servido.isEmpty() ? be.servido : be.vaso;
        if (!copa.isEmpty()) {
            ps.pushPose();
            float sv = t - be.servidoEn;
            float sube = !be.servido.isEmpty() && sv >= 0 && sv < 8 ? (1 - sv / 8F) : 0;
            ps.translate(0.05, 0.5 * 0.65 - sube * 0.08, -0.12);
            ps.mulPose(Axis.YP.rotationDegrees(180));
            ps.scale(0.65F, 0.65F, 0.65F);
            d.item(copa, ItemDisplayContext.FIXED, ps, light, be.getLevel(), seed + 1);
            ps.popPose();
        }
        // el chorro de color al servir (de arriba hacia la copa)
        float sv = t - be.servidoEn;
        if (sv >= 0 && sv < 14) {
            float a = sv < 10 ? 1 : 1 - (sv - 10) / 4F;
            chorro(ps, d, light, be.colorChorro, 0.05F, -0.12F, 0.95F, 0.3F, t, a);
        }
        // los ingredientes que van, flotando en fila atrás a la derecha
        int i = 0;
        for (var e : be.ingredientes.entrySet()) {
            ItemStack st = Ingredientes.muestra(e.getKey());
            if (st.isEmpty()) {
                continue;
            }
            int fila = i / 4, col = i % 4;
            ps.pushPose();
            ps.translate(0.0 + col * 0.13, 0.2 + fila * 0.16 + Math.sin(t * 0.08 + i) * 0.015, 0.3);
            ps.mulPose(Axis.YP.rotationDegrees(t * 2 + i * 40));
            ps.scale(0.22F, 0.22F, 0.22F);
            d.item(st, ItemDisplayContext.FIXED, ps, light, be.getLevel(), seed + 10 + i);
            ps.popPose();
            // la cantidad, encima
            int n = e.getValue()[0];
            if (n > 1) {
                ps.pushPose();
                ps.translate(0.0 + col * 0.13, 0.32 + fila * 0.16, 0.3);
                ps.mulPose(Draw.camRot());
                ps.scale(0.012F * Draw.camFlipX(), -0.012F, 0.012F);
                String s = "x" + n;
                d.text(ps, s, -Draw.font().width(s) / 2F, 0, 0xFFFFE6A0, 0x66000000, 0xF000F0);
                ps.popPose();
            }
            i++;
        }
        ps.popPose();
    }

    /** Un chorro: dos planos cruzados con la textura de líquido, del color de lo que se sirve, que ondula. */
    static void chorro(PoseStack ps, Draw d, int light, int color, float x, float z, float arriba, float abajo, float t, float alfa) {
        int r = (color >> 16) & 255, g = (color >> 8) & 255, b = color & 255, a = (int) (220 * alfa);
        VB vb = d.translucent(CHORRO);
        for (int k = 0; k < 2; k++) {
            ps.pushPose();
            ps.translate(x, 0, z);
            ps.mulPose(Axis.YP.rotationDegrees(45 + k * 90));
            PoseStack.Pose p = ps.last();
            float w = 0.025F, off = (t * 0.15F) % 1F;
            float sw = (float) Math.sin(t * 0.9) * 0.006F;
            vb.v(p, -w + sw, arriba, 0, r, g, b, a, 0, off, OverlayTexture.NO_OVERLAY, light, 0, 0, 1);
            vb.v(p, w + sw, arriba, 0, r, g, b, a, 1, off, OverlayTexture.NO_OVERLAY, light, 0, 0, 1);
            vb.v(p, w, abajo, 0, r, g, b, a, 1, off + 1, OverlayTexture.NO_OVERLAY, light, 0, 0, 1);
            vb.v(p, -w, abajo, 0, r, g, b, a, 0, off + 1, OverlayTexture.NO_OVERLAY, light, 0, 0, 1);
            ps.popPose();
        }
    }
}
