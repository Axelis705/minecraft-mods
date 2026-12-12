package com.dulcessuenos.client;

import com.dulcessuenos.Config;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.entity.BedBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
//#if MC >= 26.1
//$$ import net.minecraft.client.renderer.SubmitNodeCollector;
//$$ import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
//$$ import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
//$$ import net.minecraft.client.renderer.rendertype.RenderTypes;
//$$ import net.minecraft.client.renderer.state.level.CameraRenderState;
//$$ import net.minecraft.client.renderer.texture.TextureAtlas;
//$$ import net.minecraft.world.phys.Vec3;
//#else
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BedRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.inventory.InventoryMenu;
//#endif

import java.util.List;

/**
 * (Cliente) Las camas de Minecraft con un poquito de volumen: una almohada esponjada, la cobija (de lana del color de la cama) que cuelga
 * un poco por los lados y por los pies, con el doblez blanco de la sábana y la cobija doblada a los pies. Se dibuja encima de la cama de
 * siempre (en 1.20.1, el mismo dibujante de Minecraft más estas piezas; en 26.x la cama ya es un modelo de bloque y esto se suma). Cuando
 * la cama está revuelta, no: ya tiene sus sábanas hechas bola.
 */
//#if MC >= 26.1
//$$ public class CamaBonita implements BlockEntityRenderer<BedBlockEntity, CamaBonita.Estado> {
//$$     public static class Estado extends BlockEntityRenderState {
//$$         DyeColor color;
//$$         Direction facing;
//$$         boolean cabeza;
//$$     }
//$$
//$$     @Override
//$$     public Estado createRenderState() {
//$$         return new Estado();
//$$     }
//$$
//$$     @Override
//$$     public void extractRenderState(BedBlockEntity be, Estado st, float pt, Vec3 cam, ModelFeatureRenderer.CrumblingOverlay c) {
//$$         BlockEntityRenderer.super.extractRenderState(be, st, pt, cam, c);
//$$         BlockState bs = be.getBlockState();
//$$         Level l = be.getLevel();
//$$         st.color = null;
//$$         if (!Config.camas3d || l == null || !(bs.getBlock() instanceof BedBlock b) || revuelta(l, be.getBlockPos())) {
//$$             return;
//$$         }
//$$         st.color = b.getColor();
//$$         st.facing = bs.getValue(BedBlock.FACING);
//$$         st.cabeza = bs.getValue(BedBlock.PART) == BedPart.HEAD;
//$$     }
//$$
//$$     @Override
//$$     public void submit(Estado st, PoseStack ps, SubmitNodeCollector out, CameraRenderState cam) {
//$$         if (st.color == null) {
//$$             return;
//$$         }
//$$         TextureAtlasSprite blanca = lana(DyeColor.WHITE), color = lana(st.color);
//$$         int luz = st.lightCoords;
//$$         ps.pushPose();
//$$         girar(ps, st.facing);
//$$         List<Pieza> piezas = st.cabeza ? CABEZA : PIES;
//$$         out.submitCustomGeometry(ps, RenderTypes.entitySolid(TextureAtlas.LOCATION_BLOCKS), (pose, vc) -> {
//$$             for (Pieza p : piezas) {
//$$                 caja(p.blanca() ? blanca : color, p, (x, y, z, u, v, t, nx, ny, nz) ->
//$$                         vc.addVertex(pose, x, y, z).setColor(t, t, t, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(luz)
//$$                                 .setNormal(pose, nx, ny, nz));
//$$             }
//$$         });
//$$         ps.popPose();
//$$     }
//$$
//$$     private static TextureAtlasSprite lana(DyeColor c) {
//$$         return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(TextureAtlas.LOCATION_BLOCKS)
//$$                 .getSprite(com.dulcessuenos.plat.Ids.rl("minecraft", "block/" + c.getName() + "_wool"));
//$$     }
//#else
public class CamaBonita extends BedRenderer {
    public CamaBonita(BlockEntityRendererProvider.Context c) {
        super(c);
    }

    private static TextureAtlasSprite lana(DyeColor c) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(com.dulcessuenos.plat.Ids.rl("minecraft", "block/" + c.getName() + "_wool"));
    }

    @Override
    public void render(BedBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        super.render(be, pt, ps, buf, light, overlay);
        Level l = be.getLevel();
        if (!Config.camas3d || l == null) {
            return; // (la cama en el inventario, igual que siempre)
        }
        BlockState st = be.getBlockState();
        if (!(st.getBlock() instanceof BedBlock b) || revuelta(l, be.getBlockPos())) {
            return;
        }
        TextureAtlasSprite blanca = lana(DyeColor.WHITE), color = lana(b.getColor());
        VertexConsumer vc = buf.getBuffer(RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS));
        ps.pushPose();
        girar(ps, st.getValue(BedBlock.FACING));
        PoseStack.Pose pose = ps.last();
        for (Pieza p : st.getValue(BedBlock.PART) == BedPart.HEAD ? CABEZA : PIES) {
            caja(p.blanca() ? blanca : color, p, (x, y, z, u, v, t, nx, ny, nz) -> vc.vertex(pose.pose(), x, y, z).color(t, t, t, 255).uv(u, v)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex());
        }
        ps.popPose();
    }
//#endif

    /** Una pieza, en bloques, con la cama mirando hacia +z (x: de lado a lado; z: de los pies hacia la cabecera). */
    record Pieza(float x0, float y0, float z0, float x1, float y1, float z1, boolean blanca, float tono) {
    }

    /** Arriba del colchón (9 px) y hasta dónde cuelga la cobija (5.5 px). */
    static final float M = 9 / 16F, CUELGA = 5.5F / 16F, G = 0.03F;

    /** La mitad de la cabecera: la almohada (con un bulto encima) y la cobija hasta ella, con el doblez de la sábana. */
    static final List<Pieza> CABEZA = List.of(
            new Pieza(0.12F, M, 0.55F, 0.88F, M + 0.12F, 0.93F, true, 1F),
            new Pieza(0.17F, M + 0.12F, 0.60F, 0.83F, M + 0.18F, 0.88F, true, 0.97F),
            new Pieza(-G, M, 0F, 1 + G, M + G, 0.44F, false, 1F),
            new Pieza(-G, M + G, 0.38F, 1 + G, M + G + 0.025F, 0.47F, true, 0.96F),
            new Pieza(-G, CUELGA, 0F, 0F, M + G, 0.47F, false, 0.93F),
            new Pieza(1F, CUELGA, 0F, 1 + G, M + G, 0.47F, false, 0.93F));

    /** La mitad de los pies: la cobija encima, colgando por los lados y por los pies, y doblada a los pies. */
    static final List<Pieza> PIES = List.of(
            new Pieza(-G, M, 0F, 1 + G, M + G, 1F, false, 1F),
            new Pieza(-G, CUELGA, -G, 0F, M + G, 1F, false, 0.93F),
            new Pieza(1F, CUELGA, -G, 1 + G, M + G, 1F, false, 0.93F),
            new Pieza(0F, CUELGA, -G, 1F, M + G, 0F, false, 0.93F),
            new Pieza(0.01F, M + G, 0.05F, 0.99F, M + G + 0.07F, 0.34F, false, 0.88F),
            new Pieza(0.03F, M + G + 0.07F, 0.09F, 0.97F, M + G + 0.095F, 0.30F, false, 0.88F));

    /** ¿La cama está revuelta? (sus sábanas hechas bola son bloques de exhibición encima) */
    static boolean revuelta(Level l, net.minecraft.core.BlockPos pos) {
        return !l.getEntitiesOfClass(Display.BlockDisplay.class, new AABB(pos).inflate(1.0, 0.5, 1.0)).isEmpty();
    }

    /** Gira la pose para que +z apunte a la cabecera (la cama mira hacia {@code f}). */
    static void girar(PoseStack ps, Direction f) {
        ps.translate(0.5, 0, 0.5);
        ps.mulPose(Axis.YP.rotation((float) Math.atan2(f.getStepX(), f.getStepZ())));
        ps.translate(-0.5, 0, -0.5);
    }

    /** Un vértice ya con su textura, tono (0-255) y normal. */
    interface Punto {
        void p(float x, float y, float z, float u, float v, int tono, float nx, float ny, float nz);
    }

    /** Las seis caras de una pieza, con la textura de la lana a su tamaño (un pixel de lana por pixel de cama). */
    static void caja(TextureAtlasSprite s, Pieza p, Punto out) {
        int t = (int) (255 * p.tono());
        float x0 = p.x0(), y0 = p.y0(), z0 = p.z0(), x1 = p.x1(), y1 = p.y1(), z1 = p.z1();
        // arriba y abajo (u: x, v: z)
        cara(s, t, out, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, x1 - x0, z1 - z0);
        cara(s, t, out, 0, -1, 0, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, x1 - x0, z1 - z0);
        // los lados largos (u: z, v: y)
        cara(s, t, out, -1, 0, 0, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, z1 - z0, y1 - y0);
        cara(s, t, out, 1, 0, 0, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, z1 - z0, y1 - y0);
        // los extremos (u: x, v: y)
        cara(s, t, out, 0, 0, -1, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1 - x0, y1 - y0);
        cara(s, t, out, 0, 0, 1, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x1 - x0, y1 - y0);
    }

    /** Una cara (cuatro esquinas en orden), con la parte de la textura que le toca según su tamaño. */
    private static void cara(TextureAtlasSprite s, int t, Punto out, float nx, float ny, float nz, float ax, float ay, float az, float bx, float by,
            float bz, float cx, float cy, float cz, float dx, float dy, float dz, float ancho, float alto) {
        float u0 = s.getU0(), v0 = s.getV0();
        float u1 = u0 + (s.getU1() - s.getU0()) * Math.min(1F, ancho), v1 = v0 + (s.getV1() - s.getV0()) * Math.min(1F, alto);
        out.p(ax, ay, az, u0, v0, t, nx, ny, nz);
        out.p(bx, by, bz, u0, v1, t, nx, ny, nz);
        out.p(cx, cy, cz, u1, v1, t, nx, ny, nz);
        out.p(dx, dy, dz, u1, v0, t, nx, ny, nz);
    }
}
