package com.axeliscocktails.client.render;

import com.axeliscocktails.bar.EstanteBE;
import com.axeliscocktails.bar.Orientado;
import com.axeliscore.plat.client.CoreBER;
import com.axeliscore.plat.client.Draw;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;

/** (Cliente) Las tres botellas del estante, paradas sobre la repisa. */
public class EstanteRenderer extends CoreBER<EstanteBE> {
    public EstanteRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    protected void draw(EstanteBE be, float partial, PoseStack ps, Draw d, int light, int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        Direction f = be.getBlockState().hasProperty(Orientado.FRENTE) ? be.getBlockState().getValue(Orientado.FRENTE) : Direction.NORTH;
        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(-f.toYRot() + 180));
        for (int i = 0; i < 3; i++) {
            if (be.botellas[i].isEmpty()) {
                continue;
            }
            ps.pushPose();
            // repisa a 4 px de alto, botellas a lo largo (de izquierda a derecha viéndolo de frente)
            ps.translate((i - 1) * 0.31, 4 / 16.0 + 0.5 * 0.74, -0.18);
            ps.scale(0.74F, 0.74F, 0.74F);
            ps.mulPose(Axis.YP.rotationDegrees(180 + (i - 1) * 12));
            d.item(be.botellas[i], ItemDisplayContext.FIXED, ps, light, be.getLevel(), i);
            ps.popPose();
        }
        ps.popPose();
    }
}
