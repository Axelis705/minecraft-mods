package com.coleccionista.client;

import com.coleccionista.bloque.deco.BatienteBE;
import com.coleccionista.bloque.deco.DecoBatiente;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraftforge.client.model.data.ModelData;

/**
 * (Cliente) Dibuja la puerta de cuarto girando sobre su bisagra: los modelos de la puerta cerrada (las dos mitades) girados hasta 90 grados
 * alrededor de la esquina de la bisagra. Abierta del todo queda justo donde Minecraft pone la puerta abierta (y donde choca).
 */
public class BatienteRenderer implements BlockEntityRenderer<BatienteBE> {
    private final BlockRenderDispatcher bloques;
    private final RandomSource azar = RandomSource.create();

    public BatienteRenderer(BlockEntityRendererProvider.Context c) {
        this.bloques = c.getBlockRenderDispatcher();
    }

    /** Rápido al principio y frena al final (como una puerta que se empuja). */
    private static float suave(float t) {
        t = Mth.clamp(t, 0F, 1F);
        return 1F - (1F - t) * (1F - t) * (1F - t);
    }

    @Override
    public void render(BatienteBE be, float pt, PoseStack ps, MultiBufferSource buf, int luz, int overlay) {
        BlockState s = be.getBlockState();
        Level l = be.getLevel();
        // (quieta, la dibuja el chunk con su modelo: aquí no se hace nada)
        if (!(s.getBlock() instanceof DecoBatiente) || l == null || !s.getValue(DecoBatiente.ANIMA)) {
            return;
        }
        float t = suave(be.avance(pt));
        Direction f = s.getValue(DoorBlock.FACING);
        boolean izq = s.getValue(DoorBlock.HINGE) == DoorHingeSide.LEFT;
        // la puerta cerrada ocupa la orilla de atrás del bloque (3 px); la bisagra está en la esquina de esa orilla del lado de la bisagra
        Direction atras = f.getOpposite(), lado = izq ? f.getCounterClockWise() : f.getClockWise();
        float px = 0.5F + atras.getStepX() * (6.5F / 16F) + lado.getStepX() * (6.5F / 16F);
        float pz = 0.5F + atras.getStepZ() * (6.5F / 16F) + lado.getStepZ() * (6.5F / 16F);
        BlockState abajo = s.setValue(DoorBlock.OPEN, false).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DecoBatiente.ANIMA, false);
        BlockState arriba = abajo.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
        BlockPos p = be.getBlockPos();
        RenderType rt = RenderType.cutout();
        VertexConsumer vc = buf.getBuffer(rt);
        ps.pushPose();
        if (t > 0F) {
            ps.translate(px, 0, pz);
            ps.mulPose(Axis.YP.rotationDegrees((izq ? 90F : -90F) * t));
            ps.translate(-px, 0, -pz);
        }
        bloques.getModelRenderer().tesselateBlock(l, bloques.getBlockModel(abajo), abajo, p, ps, vc, false, azar, abajo.getSeed(p), overlay,
                ModelData.EMPTY, rt);
        ps.translate(0, 1, 0);
        bloques.getModelRenderer().tesselateBlock(l, bloques.getBlockModel(arriba), arriba, p.above(), ps, vc, false, azar,
                arriba.getSeed(p.above()), overlay, ModelData.EMPTY, rt);
        ps.popPose();
    }

    @Override
    public int getViewDistance() {
        return 48;
    }
}
