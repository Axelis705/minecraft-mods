package com.axeliscocktails.client.render;

import com.axeliscocktails.bar.Orientado;
import com.axeliscocktails.proceso.AlambiqueBE;
import com.axeliscocktails.proceso.AlambiqueBlock;
import com.axeliscore.plat.client.CoreBER;
import com.axeliscore.plat.client.Draw;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * (Cliente) El alambique trabajando: con fuego abajo sale vapor del capitel; mientras se destila, gotea por el serpentín a una botellita
 * que se ve en la salida y burbujea. Lo que tiene cargado se ve en la repisa de atrás.
 */
public class AlambiqueRenderer extends CoreBER<AlambiqueBE> {
    public AlambiqueRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    protected void draw(AlambiqueBE be, float partial, PoseStack ps, Draw d, int light, int overlay) {
        Level l = be.getLevel();
        if (l == null) {
            return;
        }
        long now = l.getGameTime();
        Direction f = be.getBlockState().hasProperty(Orientado.FRENTE) ? be.getBlockState().getValue(Orientado.FRENTE) : Direction.NORTH;
        boolean fuego = AlambiqueBlock.fuego(l, be.getBlockPos());
        boolean destila = now < be.destilandoHasta;
        double bx = be.getBlockPos().getX() + 0.5, by = be.getBlockPos().getY(), bz = be.getBlockPos().getZ() + 0.5;
        // la salida (pico) mira al frente
        double sx = bx + f.getStepX() * 0.45, sz = bz + f.getStepZ() * 0.45;
        if (fuego && l.getRandom().nextFloat() < (destila ? 0.12F : 0.025F) && !net.minecraft.client.Minecraft.getInstance().isPaused()) {
            // vapor chiquito saliendo de la tapa (la nube grande tapaba todo)
            l.addParticle(ParticleTypes.SMOKE, bx + (l.getRandom().nextFloat() - 0.5) * 0.2, by + 1.0, bz + (l.getRandom().nextFloat() - 0.5) * 0.2, 0,
                    0.02, 0);
        }
        if (destila && l.getRandom().nextFloat() < 0.2F && !net.minecraft.client.Minecraft.getInstance().isPaused()) {
            l.addParticle(ParticleTypes.DRIPPING_HONEY, sx, by + 0.78, sz, 0, 0, 0);
            l.addParticle(ParticleTypes.BUBBLE_POP, bx + (l.getRandom().nextFloat() - 0.5) * 0.4, by + 0.62, bz + (l.getRandom().nextFloat() - 0.5) * 0.4, 0,
                    0.01, 0);
        }
        // lo cargado, en fila atrás
        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(-f.toYRot() + 180));
        int i = 0;
        for (ItemStack st : be.carga) {
            if (i >= 4) {
                break;
            }
            ps.pushPose();
            ps.translate(-0.3 + i * 0.2, 0.18, 0.42);
            ps.scale(0.3F, 0.3F, 0.3F);
            d.item(st, ItemDisplayContext.FIXED, ps, light, l, i);
            ps.popPose();
            i++;
        }
        ps.popPose();
    }
}
