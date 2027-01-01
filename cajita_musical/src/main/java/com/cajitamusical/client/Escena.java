package com.cajitamusical.client;

import com.cajitamusical.CajitaMusical;
import com.cajitamusical.Ilusion;
import com.cajitamusical.Tiempos;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.model.data.ModelData;
import org.joml.Quaternionf;

/** Dibuja los bloques que están cambiando y los faroles; y la manera de tener "seres" que solo se dibujan (con sombra en los shaders). */
final class Escena {
    private Escena() {
    }

    interface Dibujo {
        void en(PoseStack ps, MultiBufferSource buf, int luz, boolean sombra);
    }

    private static int id = -81000;

    static Ilusion ser(ClientLevel l, Dibujo d) {
        Ilusion e = new Ilusion(CajitaMusical.ILUSION.get(), l);
        e.setId(id--);
        e.dibujo = d;
        l.putNonPlayerEntity(e.getId(), e);
        return e;
    }

    static final class Pintor extends EntityRenderer<Ilusion> {
        Pintor(EntityRendererProvider.Context c) {
            super(c);
        }

        @Override
        public void render(Ilusion e, float giro, float pt, PoseStack ps, MultiBufferSource buf, int luz) {
            if (e.dibujo instanceof Dibujo d) {
                d.en(ps, buf, LevelRenderer.getLightColor(e.level(), BlockPos.containing(e.getX(), e.getY() + 0.7, e.getZ())), enSombra());
            }
        }

        @Override
        public ResourceLocation getTextureLocation(Ilusion e) {
            return Malla.MATERIALES;
        }
    }

    static boolean enSombra() {
        return com.axeliscore.shaders.client.Sombreado.enSombra;
    }

    /** Un bloque suelto, con su textura, su luz y sus sombritas, dibujado igual que el terreno (así no se nota el cambio). */
    static void bloque(BlockState s, BlockPos p, net.minecraft.world.level.BlockAndTintGetter l, PoseStack ps, MultiBufferSource buf) {
        var br = Minecraft.getInstance().getBlockRenderer();
        RandomSource r = RandomSource.create(s.getSeed(p));
        for (RenderType t : br.getBlockModel(s).getRenderTypes(s, r, ModelData.EMPTY)) {
            br.renderBatched(s, p, l, ps, buf.getBuffer(t), false, RandomSource.create(s.getSeed(p)), ModelData.EMPTY, t);
        }
    }

    /** El mundo visto por un bloque que se levanta: lo de alrededor no le tapa la luz (si no, sus lados se verían negros). */
    private static final class Suelto implements net.minecraft.world.level.BlockAndTintGetter {
        ClientLevel l;
        BlockPos p;

        private boolean tapa(BlockPos q) {
            return q.getY() <= p.getY() && !q.equals(p);
        }

        @Override
        public float getShade(net.minecraft.core.Direction d, boolean s) {
            return l.getShade(d, s);
        }

        @Override
        public net.minecraft.world.level.lighting.LevelLightEngine getLightEngine() {
            return l.getLightEngine();
        }

        @Override
        public int getBrightness(net.minecraft.world.level.LightLayer c, BlockPos q) {
            return l.getBrightness(c, tapa(q) ? new BlockPos(q.getX(), p.getY() + 1, q.getZ()) : q);
        }

        @Override
        public int getBlockTint(BlockPos q, net.minecraft.world.level.ColorResolver r) {
            return l.getBlockTint(q, r);
        }

        @Override
        public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(BlockPos q) {
            return null;
        }

        @Override
        public BlockState getBlockState(BlockPos q) {
            return tapa(q) ? Blocks.AIR.defaultBlockState() : l.getBlockState(q);
        }

        @Override
        public net.minecraft.world.level.material.FluidState getFluidState(BlockPos q) {
            return l.getFluidState(q);
        }

        @Override
        public int getHeight() {
            return l.getHeight();
        }

        @Override
        public int getMinBuildHeight() {
            return l.getMinBuildHeight();
        }
    }

    private static final Suelto SUELTO = new Suelto();

    static void suelto(BlockState s, BlockPos p, ClientLevel l, PoseStack ps, MultiBufferSource buf) {
        SUELTO.l = l;
        SUELTO.p = p;
        bloque(s, p, SUELTO, ps, buf);
    }

    private static final BlockState CAPA = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1);

    /** Se pasa un poquito y regresa, como un resorte suave. */
    private static float rebote(float k) {
        k = Math.max(0, Math.min(1, k));
        float q = k - 1;
        return 1 + 2.2F * q * q * q + 1.2F * q * q;
    }

    static void piezas(Cuento c, PoseStack ps, MultiBufferSource buf, Vec3 cam) {
        for (Pieza p : c.activas) {
            double dx = p.pos.getX() + 0.5 - cam.x, dz = p.pos.getZ() + 0.5 - cam.z;
            if (p.estado == 2 || dx * dx + dz * dz > 110 * 110) {
                continue;
            }
            float k = c.lleva(p) / p.dura;
            ps.pushPose();
            ps.translate(p.pos.getX() - cam.x, p.pos.getY() - cam.y, p.pos.getZ() - cam.z);
            // (ya puesto el bloque, se queda quieta encima un momento: el juego tarda unos cuadros en preparar el de verdad)
            una(c, p, Mth.clamp(k, 0, 1), ps, buf);
            ps.popPose();
        }
    }

    private static void una(Cuento c, Pieza p, float k, PoseStack ps, MultiBufferSource buf) {
        switch (p.tipo) {
            case Pieza.BRINCO -> {
                // sube y baja; la nieve se va adelgazando encima del pasto
                // (junto a la cajita brincan menos: ahí están arrodillados)
                float cerca = (float) Math.min(1, 0.2 + 0.2 * Math.hypot(p.pos.getX() - c.caja.getX(), p.pos.getZ() - c.caja.getZ()));
                float alto = cerca * (0.16F + 0.12F * p.azar) * (float) Math.sin(Math.PI * Tiempos.suave(0, 1, k)), nieve = 0.125F * (1 - Tiempos.suave(0.05F, 0.85F, k));
                float e = 1.002F;
                ps.translate(0.5, alto - nieve + 0.002, 0.5);
                ps.scale(e, 1, e);
                ps.translate(-0.5, 0, -0.5);
                suelto(p.despues, p.pos, c.nivel, ps, buf);
                if (nieve > 0.003F) {
                    ps.translate(0, 1, 0);
                    // se derrite de las orillas hacia el centro
                    float ancho = 1 - Tiempos.suave(0.22F, 0.85F, k);
                    ps.translate(0.5, 0, 0.5);
                    ps.scale(ancho, nieve / 0.125F, ancho);
                    ps.translate(-0.5, 0, -0.5);
                    bloque(CAPA, p.pos.above(), c.nivel, ps, buf);
                }
            }
            case Pieza.CAMINO -> {
                float y = 0.30F * (float) Math.sin(Math.PI * Tiempos.suave(0, 1, k)), e = 0.55F + 0.452F * Tiempos.suave(0, 0.5F, k);
                ps.translate(0.5, y + 0.002, 0.5);
                ps.mulPose(new Quaternionf().rotationXYZ((p.azar - 0.5F) * 0.7F * (1 - Tiempos.suave(0, 0.9F, k)), 0, (0.5F - p.azar) * 0.6F * (1 - Tiempos.suave(0, 0.9F, k))));
                ps.scale(e, 1, e);
                ps.translate(-0.5, 0, -0.5);
                suelto(p.despues, p.pos, c.nivel, ps, buf);
            }
            case Pieza.BROTE -> {
                float e = rebote(k) * Math.min(1, k * 4);
                if (e <= 0.01F) {
                    return;
                }
                Vec3 o = p.despues.getOffset(c.nivel, p.pos);
                ps.translate(0.5 + o.x, 0, 0.5 + o.z);
                ps.mulPose(new Quaternionf().rotationY((1 - Tiempos.suave(0, 1, k)) * (p.azar - 0.5F) * 2.4F));
                ps.scale(e, e, e);
                ps.translate(-0.5 - o.x, 0, -0.5 - o.z);
                bloque(p.despues, p.pos, c.nivel, ps, buf);
            }
            case Pieza.HOJA -> {
                float e = rebote(k) * 0.999F;
                if (e <= 0.02F) {
                    return;
                }
                ps.translate(0.5, 0.5, 0.5);
                ps.scale(e, e, e);
                ps.translate(-0.5, -0.5, -0.5);
                bloque(p.despues, p.pos, c.nivel, ps, buf);
            }
            case Pieza.TRONCO -> {
                // la corteza nueva crece desde adentro
                float e = 0.90F + 0.104F * Tiempos.suave(0, 1, k);
                ps.translate(0.5, 0.5, 0.5);
                ps.scale(e, 1.001F, e);
                ps.translate(-0.5, -0.5, -0.5);
                bloque(p.despues, p.pos, c.nivel, ps, buf);
            }
            case Pieza.AGUA -> {
                if (k >= 1) {
                    return;
                }
                // el hielo se hunde y se achica
                float e = 1 - Tiempos.suave(0.1F, 1, k);
                if (e < 0.03F) {
                    return;
                }
                ps.translate(0.5, -0.10 * (1 - e), 0.5);
                ps.scale(e, 0.99F, e);
                ps.translate(-0.5, 0, -0.5);
                bloque(p.antes, p.pos, c.nivel, ps, buf);
            }
            case Pieza.VUELA -> {
                float e = Tiempos.suave(0, 1, k), q = 1 - e, tam = Math.min(1, k * 3) * (0.35F + 0.649F * e);
                Vec3 d = p.desde.subtract(Vec3.atLowerCornerOf(p.pos));
                double g = q * 1.5;
                double x = d.x * Math.cos(g) - d.z * Math.sin(g), z = d.x * Math.sin(g) + d.z * Math.cos(g);
                ps.translate(x * q + 0.5, d.y * q + 0.9 * Math.sin(Math.PI * e) + 0.5, z * q + 0.5);
                ps.mulPose(new Quaternionf().rotationXYZ((p.azar - 0.5F) * 6 * q, (0.5F - p.azar) * 5 * q, (p.azar - 0.3F) * 4 * q));
                ps.scale(tam, tam, tam);
                ps.translate(-0.5, -0.5, -0.5);
                suelto(p.despues, p.pos, c.nivel, ps, buf);
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ los faroles

    static void faroles(Cuento c, PoseStack ps, MultiBufferSource buf, Vec3 cam) {
        for (Cuento.Farol f : c.faroles) {
            float k = Float.isNaN(f.sale) ? 0 : Tiempos.suave(0, 1.1F, c.t - f.sale) * c.todo();
            if (k <= 0) {
                continue;
            }
            float l = Float.isNaN(f.prende) ? 0 : Tiempos.suave(0, 1.1F, c.t - f.prende);
            ps.pushPose();
            ps.translate(f.pos.getX() + 0.5 - cam.x, f.pos.getY() - cam.y - 2.4 * (1 - k), f.pos.getZ() + 0.5 - cam.z);
            // el brazo del farol apunta hacia el camino
            Vec3 h = new Vec3(c.r.getStepX(), 0, c.r.getStepZ()).scale(-f.lado);
            ps.mulPose(new Quaternionf().rotationY((float) Math.atan2(-h.z, h.x) + 3.2F * (1 - k)));
            int luz = LevelRenderer.getLightColor(c.nivel, f.pos.above(1));
            Malla m = new Malla(buf.getBuffer(Malla.tipo()), ps, luz);
            m.cubo(Malla.HIERRO, -2.2F, 0, -2.2F, 2.2F, 1.2F, 2.2F);
            m.cubo(Malla.ORO, -1.5F, 1.2F, -1.5F, 1.5F, 1.8F, 1.5F);
            m.cubo(Malla.HIERRO, -0.8F, 1.8F, -0.8F, 0.8F, 37, 0.8F);
            m.cubo(Malla.ORO, -1.1F, 20, -1.1F, 1.1F, 20.8F, 1.1F);
            m.cubo(Malla.HIERRO, -0.6F, 35.2F, -0.6F, 7.4F, 36.4F, 0.6F);
            m.cubo(Malla.HIERRO, 0.6F, 33.2F, -0.4F, 2.0F, 35.2F, 0.4F);
            m.cubo(Malla.HIERRO, 2.0F, 34.2F, -0.4F, 3.4F, 35.2F, 0.4F);
            m.cubo(Malla.ORO, -1.0F, 37, -1.0F, 1.0F, 38.4F, 1.0F);
            // la linterna, colgada, se mece apenas
            ps.pushPose();
            ps.translate(6.2F / 16, 35.2F / 16, 0);
            ps.mulPose(new Quaternionf().rotationX(0.05F * (float) Math.sin(c.t * 1.3 + f.s)));
            m.cubo(Malla.HIERRO, -0.2F, -1.4F, -0.2F, 0.2F, 0, 0.2F);
            m.cubo(Malla.HIERRO, -1.9F, -2.3F, -1.9F, 1.9F, -1.4F, 1.9F);
            m.cubo(Malla.ORO, -1.2F, -1.4F, -1.2F, 1.2F, -0.9F, 1.2F);
            m.cubo(Malla.HIERRO, -1.8F, -8.2F, -1.8F, 1.8F, -7.4F, 1.8F);
            for (int i = 0; i < 4; i++) {
                float x = (i & 1) == 0 ? -1.75F : 1.35F, z = (i & 2) == 0 ? -1.75F : 1.35F;
                m.cubo(Malla.HIERRO, x, -7.4F, z, x + 0.4F, -2.3F, z + 0.4F);
            }
            int lb = Math.round(15 * l);
            m.luz = net.minecraft.client.renderer.LightTexture.pack(Math.max(lb, net.minecraft.client.renderer.LightTexture.block(luz)), Math.max(lb, net.minecraft.client.renderer.LightTexture.sky(luz)));
            float a = 0.55F + 0.45F * l;
            m.color(a, a * (0.92F + 0.04F * l), a * (0.9F - 0.1F * l)).lleno(Malla.FAROLITO, -1.45F, -7.4F, -1.45F, 1.45F, -2.3F, 1.45F);
            ps.popPose();
            ps.popPose();
        }
    }

    /** Dónde queda la luz de ese farol. */
    static Vec3 foco(Cuento c, Cuento.Farol f) {
        return Vec3.atLowerCornerOf(f.pos).add(0.5 - c.r.getStepX() * f.lado * 0.39, 1.9, 0.5 - c.r.getStepZ() * f.lado * 0.39);
    }

    /** La manchita suave bajo los pies: se desvanece cuando hay sombra de sol (nunca se apaga de golpe). */
    static void sombra(PoseStack ps, MultiBufferSource buf, float ancho, float fuerza, int luz) {
        if (fuerza <= 0.01F || enSombra()) {
            return;
        }
        VertexConsumer v = buf.getBuffer(RenderType.entityTranslucent(CajitaMusical.rl("textures/entity/sombra.png")));
        float[][] q = {{-1, -1}, {-1, 1}, {1, 1}, {1, -1}};
        for (float[] p : q) {
            v.vertex(ps.last().pose(), p[0] * ancho, 0.012F, p[1] * ancho).color(0F, 0F, 0F, fuerza).uv((p[0] + 1) / 2, (p[1] + 1) / 2).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(luz)
                    .normal(ps.last().normal(), 0, 1, 0).endVertex();
        }
    }

    static RenderType capa(BlockState s) {
        return ItemBlockRenderTypes.getChunkRenderType(s);
    }
}
