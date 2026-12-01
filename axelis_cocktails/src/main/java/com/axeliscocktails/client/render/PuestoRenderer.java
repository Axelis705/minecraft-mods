package com.axeliscocktails.client.render;

import com.axeliscocktails.bar.PuestoBE;
import com.axeliscore.plat.client.CoreBER;
import com.axeliscore.plat.client.Draw;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemDisplayContext;

/** (Cliente) La botella o copa puesta en la mesa, con su modelo 3D y girada hacia donde la dejaron. */
public class PuestoRenderer extends CoreBER<PuestoBE> {
    public PuestoRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    protected void draw(PuestoBE be, float partial, PoseStack ps, Draw d, int light, int overlay) {
        if (be.objeto.isEmpty() || be.getLevel() == null) {
            return;
        }
        ps.pushPose();
        ps.translate(0.5, 0.5, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(be.giro));
        d.item(be.objeto, ItemDisplayContext.FIXED, ps, light, be.getLevel(), (int) be.getBlockPos().asLong());
        ps.popPose();
    }
}
