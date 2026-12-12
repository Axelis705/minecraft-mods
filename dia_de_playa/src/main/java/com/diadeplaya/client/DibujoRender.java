package com.diadeplaya.client;

import com.diadeplaya.bloque.ArenaDibujada;
import com.diadeplaya.bloque.DibujoBE;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
//#if MC >= 26.1
//$$ import net.minecraft.client.renderer.SubmitNodeCollector;
//$$ import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
//$$ import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
//$$ import net.minecraft.client.renderer.rendertype.RenderTypes;
//$$ import net.minecraft.client.renderer.state.level.CameraRenderState;
//$$ import net.minecraft.client.renderer.texture.TextureAtlas;
//$$ import net.minecraft.world.phys.Vec3;
//#else
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.inventory.InventoryMenu;
//#endif

/**
 * (Cliente) La cara de arriba de la arena con dibujo, pixel por pixel: lo liso a la altura de siempre y los surcos hundidos un pixel, más
 * oscuros y con sus paredes (así se ve la raya de verdad, sin parpadeos). El resto del bloque es el modelo normal de la arena.
 */
//#if MC >= 26.1
//$$ public class DibujoRender implements BlockEntityRenderer<DibujoBE, DibujoRender.Estado> {
//$$     public static class Estado extends BlockEntityRenderState {
//$$         int[] px;
//$$         final int[][] vec = new int[4][];
//$$         boolean roja;
//$$         int luz;
//$$     }
//$$
//$$     @Override
//$$     public Estado createRenderState() {
//$$         return new Estado();
//$$     }
//$$
//$$     @Override
//$$     public void extractRenderState(DibujoBE be, Estado st, float pt, Vec3 cam, ModelFeatureRenderer.CrumblingOverlay c) {
//$$         BlockEntityRenderer.super.extractRenderState(be, st, pt, cam, c);
//$$         Level l = be.getLevel();
//$$         st.px = be.pixeles();
//$$         st.roja = be.getBlockState().getBlock() instanceof ArenaDibujada && be.getBlockState().getValue(ArenaDibujada.ROJA);
//$$         st.luz = l == null ? 0xF000F0 : luz(l, be.getBlockPos().above());
//$$         for (int k = 0; k < 4; k++) {
//$$             st.vec[k] = l == null ? null : vecino(l, be.getBlockPos(), k);
//$$         }
//$$     }
//$$
//$$     @Override
//$$     public void submit(Estado st, PoseStack ps, SubmitNodeCollector out, CameraRenderState cam) {
//$$         if (st.px == null) {
//$$             return;
//$$         }
//$$         TextureAtlas atlas = bloques();
//$$         if (atlas == null) {
//$$             return;
//$$         }
//$$         TextureAtlasSprite s = atlas.getSprite(com.diadeplaya.plat.Ids.rl("minecraft", st.roja ? "block/red_sand" : "block/sand"));
//$$         int[] px = st.px;
//$$         int[][] vec = st.vec;
//$$         int luz = st.luz;
//$$         out.submitCustomGeometry(ps, RenderTypes.entitySolid(TextureAtlas.LOCATION_BLOCKS), (pose, vc) -> dibujar(px, vec, s, luz, (x, y, z, u, v, t, nx, ny, nz) ->
//$$                 vc.addVertex(pose, x, y, z).setColor(t, t, t, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(luz).setNormal(pose, nx, ny, nz)));
//$$     }
//$$
//$$     @Override
//$$     public int getViewDistance() {
//$$         return 128;
//$$     }
//$$
//$$     /** El atlas de los bloques (en 26.x el administrador de atlas los guarda por su nombre, no por su textura: se busca por la textura). */
//$$     static TextureAtlas bloques() {
//$$         TextureAtlas[] r = new TextureAtlas[1];
//$$         Minecraft.getInstance().getAtlasManager().forEach((id, at) -> {
//$$             if (at.location().equals(TextureAtlas.LOCATION_BLOCKS)) {
//$$                 r[0] = at;
//$$             }
//$$         });
//$$         return r[0];
//$$     }
//#else
public class DibujoRender implements BlockEntityRenderer<DibujoBE> {
    public DibujoRender(BlockEntityRendererProvider.Context c) {
    }

    @Override
    public void render(DibujoBE be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        Level l = be.getLevel();
        if (l == null) {
            return;
        }
        BlockPos pos = be.getBlockPos();
        boolean roja = be.getBlockState().getBlock() instanceof ArenaDibujada && be.getBlockState().getValue(ArenaDibujada.ROJA);
        TextureAtlasSprite s = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(com.diadeplaya.plat.Ids.rl("minecraft", roja ? "block/red_sand" : "block/sand"));
        int[][] vec = new int[4][];
        for (int k = 0; k < 4; k++) {
            vec[k] = vecino(l, pos, k);
        }
        int luz = luz(l, pos.above());
        // Con el mismo tipo de dibujo que la arena del mundo (sombreado de terreno y mipmaps): con el de entidades la luz sale un poco
        // más clara (las entidades leen el mapa de luz exacto y el terreno lo mezcla) y se notaba el cuadro del bloque dibujado.
        VertexConsumer vc = buf.getBuffer(RenderType.solid());
        PoseStack.Pose pose = ps.last();
        dibujar(be.pixeles(), vec, s, luz, (x, y, z, u, v, t, nx, ny, nz) -> {
            int c = Math.round(t * sombra(nx, ny));
            vc.vertex(pose.pose(), x, y, z).color(c, c, c, 255).uv(u, v).uv2(luz).normal(pose.normal(), nx, ny, nz).endVertex();
        });
    }

    /** Lo oscuro de cada cara como lo hace Minecraft con los bloques (el terreno no se ilumina por la normal). */
    static float sombra(float nx, float ny) {
        return ny > 0.5F ? 1F : nx != 0 ? 0.6F : 0.8F;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
//#endif

    /** Un vértice ya con su textura, tono (0-255) y normal. */
    interface Punto {
        void p(float x, float y, float z, float u, float v, int tono, float nx, float ny, float nz);
    }

    /** Hundido de los surcos (un pixel) y qué tan oscuros se ven su fondo y sus paredes. */
    static final float HONDO = 1 / 16F;
    static final int TONO_LISO = 255, TONO_FONDO = 178, TONO_PARED = 150;
    private static final Direction[] LADOS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    /** La luz de arriba de la arena (la del bloque mismo es oscura: es un bloque sólido). */
    static int luz(Level l, BlockPos p) {
        return l.getBrightness(LightLayer.BLOCK, p) << 4 | l.getBrightness(LightLayer.SKY, p) << 20;
    }

    /** Los pixeles del bloque de al lado (norte, este, sur, oeste), si también tiene dibujo: así los surcos siguen sin pared en medio. */
    static int[] vecino(Level l, BlockPos pos, int k) {
        return l.getBlockEntity(pos.relative(LADOS[k])) instanceof DibujoBE nb && l.getBlockState(pos.relative(LADOS[k]).above()).isAir()
                ? nb.pixeles() : null;
    }

    static boolean bit(int[] px, int i, int j) {
        int b = j * 16 + i;
        return (px[b >> 5] >>> (b & 31) & 1) != 0;
    }

    /** ¿Hay surco en ese pixel (aunque sea del bloque de al lado)? Fuera de todo dibujo: no. */
    static boolean surco(int[] px, int[][] vec, int i, int j) {
        if (i >= 0 && j >= 0 && i < 16 && j < 16) {
            return bit(px, i, j);
        }
        if (j < 0) {
            return vec[0] != null && i >= 0 && i < 16 && bit(vec[0], i, 15);
        }
        if (i > 15) {
            return vec[1] != null && j >= 0 && j < 16 && bit(vec[1], 0, j);
        }
        if (j > 15) {
            return vec[2] != null && i >= 0 && i < 16 && bit(vec[2], i, 0);
        }
        return vec[3] != null && j >= 0 && j < 16 && bit(vec[3], 15, j);
    }

    /** La cara de arriba: tiras de pixeles iguales (lisos arriba, surcos un pixel abajo) y las paredes de los surcos. */
    static void dibujar(int[] px, int[][] vec, TextureAtlasSprite s, int luz, Punto out) {
        float su0 = s.getU0(), su1 = s.getU1(), sv0 = s.getV0(), sv1 = s.getV1();
        for (int j = 0; j < 16; j++) {
            int i = 0;
            while (i < 16) {
                boolean hondo = bit(px, i, j);
                int i1 = i + 1;
                while (i1 < 16 && bit(px, i1, j) == hondo) {
                    i1++;
                }
                float y = hondo ? 1 - HONDO : 1, x0 = i / 16F, x1 = i1 / 16F, z0 = j / 16F, z1 = (j + 1) / 16F;
                float u0 = su0 + (su1 - su0) * x0, u1 = su0 + (su1 - su0) * x1, v0 = sv0 + (sv1 - sv0) * z0, v1 = sv0 + (sv1 - sv0) * z1;
                int t = hondo ? TONO_FONDO : TONO_LISO;
                out.p(x0, y, z0, u0, v0, t, 0, 1, 0);
                out.p(x0, y, z1, u0, v1, t, 0, 1, 0);
                out.p(x1, y, z1, u1, v1, t, 0, 1, 0);
                out.p(x1, y, z0, u1, v0, t, 0, 1, 0);
                i = i1;
            }
        }
        // las paredes: donde un surco toca arena lisa
        float y0 = 1 - HONDO, y1 = 1;
        for (int j = 0; j < 16; j++) {
            for (int i = 0; i < 16; i++) {
                if (!bit(px, i, j)) {
                    continue;
                }
                float x0 = i / 16F, x1 = (i + 1) / 16F, z0 = j / 16F, z1 = (j + 1) / 16F;
                float u0 = su0 + (su1 - su0) * x0, u1 = su0 + (su1 - su0) * x1, v0 = sv0 + (sv1 - sv0) * z0, v1 = sv0 + (sv1 - sv0) * z1;
                int t = TONO_PARED;
                if (!surco(px, vec, i - 1, j)) { // pared del oeste, mira al este
                    out.p(x0, y1, z1, u0, v1, t, 1, 0, 0);
                    out.p(x0, y0, z1, u1, v1, t, 1, 0, 0);
                    out.p(x0, y0, z0, u1, v0, t, 1, 0, 0);
                    out.p(x0, y1, z0, u0, v0, t, 1, 0, 0);
                }
                if (!surco(px, vec, i + 1, j)) { // pared del este, mira al oeste
                    out.p(x1, y1, z0, u0, v0, t, -1, 0, 0);
                    out.p(x1, y0, z0, u1, v0, t, -1, 0, 0);
                    out.p(x1, y0, z1, u1, v1, t, -1, 0, 0);
                    out.p(x1, y1, z1, u0, v1, t, -1, 0, 0);
                }
                if (!surco(px, vec, i, j - 1)) { // pared del norte, mira al sur
                    out.p(x0, y1, z0, u0, v0, t, 0, 0, 1);
                    out.p(x0, y0, z0, u0, v1, t, 0, 0, 1);
                    out.p(x1, y0, z0, u1, v1, t, 0, 0, 1);
                    out.p(x1, y1, z0, u1, v0, t, 0, 0, 1);
                }
                if (!surco(px, vec, i, j + 1)) { // pared del sur, mira al norte
                    out.p(x1, y1, z1, u1, v0, t, 0, 0, -1);
                    out.p(x1, y0, z1, u1, v1, t, 0, 0, -1);
                    out.p(x0, y0, z1, u0, v1, t, 0, 0, -1);
                    out.p(x0, y1, z1, u0, v0, t, 0, 0, -1);
                }
            }
        }
    }
}
