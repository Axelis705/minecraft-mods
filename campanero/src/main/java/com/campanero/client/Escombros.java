package com.campanero.client;

import com.campanero.Campanero;
import com.campanero.CampaneroMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.model.data.ModelData;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * (Cliente, solo se ve) El piso siente los golpes: las losas brincan y caen en su lugar, y salen volando pedazos. También las esquirlas de
 * su campana: la física de cada pedazo la calculó Blender ({@code mallas/esquirlas.fisica}).
 */
public final class Escombros {
    private static final class Uno {
        BlockState b;
        double x, y, z, vx, vy, vz, piso;
        float espera, edad, tam, gx, gy, vgx, vgy;
        boolean enSuLugar, losa;
        float hacia, ladeo, dura;
    }

    private static final List<Uno> VIVOS = new ArrayList<>();
    private static final RandomSource R = RandomSource.create();
    private static final int MAX = 620;

    private Escombros() {
    }

    private static void poner(double x, double piso, double z, float espera, float fuerza) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || VIVOS.size() >= MAX) {
            return;
        }
        BlockPos p = BlockPos.containing(x, piso - 0.5, z);
        BlockState b = mc.level.getBlockState(p);
        if (b.isAir() || b.getRenderShape() != RenderShape.MODEL || !b.isCollisionShapeFullBlock(mc.level, p) || !mc.level.getBlockState(p.above()).isAir()) {
            return;
        }
        boolean brinca = R.nextFloat() < 0.62F;
        Uno u = new Uno();
        u.b = deEpoca(b);
        u.espera = espera;
        u.enSuLugar = brinca;
        u.piso = p.getY() + 1;
        if (brinca) {
            u.x = p.getX() + 0.5;
            u.z = p.getZ() + 0.5;
            u.y = p.getY() + 0.5;
            u.vy = (0.20 + R.nextDouble() * 0.16) * fuerza;
            u.tam = 0.985F;
            u.vgx = (R.nextFloat() - 0.5F) * 5;
            u.vgy = (R.nextFloat() - 0.5F) * 5;
        } else {
            u.x = x;
            u.z = z;
            u.y = piso + 0.1;
            u.vx = (R.nextDouble() - 0.5) * 0.34;
            u.vz = (R.nextDouble() - 0.5) * 0.34;
            u.vy = (0.34 + R.nextDouble() * 0.34) * fuerza;
            u.tam = 0.16F + R.nextFloat() * R.nextFloat() * 0.42F;
            u.vgx = (R.nextFloat() - 0.5F) * 50;
            u.vgy = (R.nextFloat() - 0.5F) * 50;
        }
        VIVOS.add(u);
    }

    private static final BlockState[][] PIEDRAS = {
            {Blocks.SMOOTH_SANDSTONE.defaultBlockState(), Blocks.SMOOTH_SANDSTONE.defaultBlockState(), Blocks.CUT_SANDSTONE.defaultBlockState(), Blocks.CALCITE.defaultBlockState(), Blocks.RAW_GOLD_BLOCK.defaultBlockState()},
            {Blocks.GRAY_CONCRETE.defaultBlockState(), Blocks.BLACK_CONCRETE.defaultBlockState(), Blocks.BLACK_CONCRETE.defaultBlockState(), Blocks.CYAN_CONCRETE.defaultBlockState(), Blocks.MAGENTA_CONCRETE.defaultBlockState()},
            {Blocks.BLACKSTONE.defaultBlockState(), Blocks.DEEPSLATE.defaultBlockState(), Blocks.BASALT.defaultBlockState(), Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.GILDED_BLACKSTONE.defaultBlockState()}};

    /** Los pedazos son del piso que se ve: mármol en el pasado, vidrio negro en el futuro, piedra quemada en la caída. */
    private static BlockState deEpoca(BlockState b) {
        if (!Mundo.vestida()) {
            return b;
        }
        BlockState[] l = PIEDRAS[Mundo.epocaActual() - 1];
        return l[R.nextInt(l.length)];
    }

    /** Una losa que se levanta de canto hacia ese lado, se queda parada y al rato vuelve a acostarse. */
    private static void levantar(Vec3 p, double hacia, float espera, float tam, float ladeo) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || VIVOS.size() >= MAX) {
            return;
        }
        BlockPos q = BlockPos.containing(p.x, p.y - 0.5, p.z);
        BlockState b = mc.level.getBlockState(q);
        if (b.isAir() || b.getRenderShape() != RenderShape.MODEL || !mc.level.getBlockState(q.above()).isAir()) {
            return;
        }
        Uno u = new Uno();
        u.b = deEpoca(b);
        u.losa = true;
        u.x = p.x;
        u.z = p.z;
        u.piso = q.getY() + 1;
        u.espera = espera;
        u.hacia = (float) Math.toDegrees(hacia);
        u.ladeo = ladeo;
        u.tam = tam;
        u.dura = 90 + R.nextFloat() * 60;
        u.gy = (R.nextFloat() - 0.5F) * 40;
        VIVOS.add(u);
    }

    /** La corona de losas alrededor de un golpe grande. */
    private static void corona(Vec3 c, float r) {
        int n = (int) (r * 2.1F);
        double a0 = R.nextDouble() * 6;
        for (int i = 0; i < n; i++) {
            double a = a0 + (i + R.nextDouble() * 0.6) / n * Math.PI * 2, d = r * (0.62 + R.nextDouble() * 0.20);
            levantar(c.add(Math.cos(a) * d, 0, Math.sin(a) * d), Math.atan2(Math.cos(a), Math.sin(a)), (float) d * 0.4F, 0.9F + R.nextFloat() * 0.9F, 24 + R.nextFloat() * 34);
        }
    }

    /** La arena partida de lado a lado: losas paradas en las dos orillas de la herida. */
    static void partir(Vec3 o, Vec3 f, float largo) {
        Vec3 l = new Vec3(-f.z, 0, f.x);
        for (float d = 1; d < largo; d += 1.15F) {
            for (int s = -1; s <= 1; s += 2) {
                if (R.nextFloat() < 0.72F) {
                    Vec3 p = o.add(f.scale(d + R.nextDouble())).add(l.scale(s * (1.5 + R.nextDouble() * 0.9)));
                    levantar(p, Math.atan2(l.x * s, l.z * s), d * 0.03F, 0.9F + R.nextFloat() * 1.1F, 26 + R.nextFloat() * 38);
                }
            }
        }
        for (int i = 0; i < largo * 3; i++) {
            double d = R.nextDouble() * largo, x = R.nextGaussian() * 1.5;
            poner(o.x + f.x * d + l.x * x, o.y, o.z + f.z * d + l.z * x, (float) d * 0.03F, 1.35F);
        }
    }

    /** La luz de un pedazo: nunca a oscuras (la época que se ve alumbra más que la noche de verdad). */
    private static int luz(double x, double y, double z) {
        int l = LevelRenderer.getLightColor(Minecraft.getInstance().level, BlockPos.containing(x, y, z));
        return Mundo.vestida() ? Math.max(l & 0xFFFF, 12 << 4) | Math.max(l >> 16 & 0xFFFF, 6 << 4) << 16 : l;
    }

    static void circulo(Vec3 c, float r) {
        Destrozo.circulo(c, r, Math.min(1, 0.55F + r * 0.07F));
        if (r >= 4.5F) {
            corona(c, r);
        }
        int n = (int) Math.min(150, r * r * 1.5F);
        for (int i = 0; i < n; i++) {
            double a = R.nextDouble() * Math.PI * 2, d = Math.sqrt(R.nextDouble()) * r;
            poner(c.x + Math.cos(a) * d, c.y, c.z + Math.sin(a) * d, (float) (d * 0.9), (float) (1.15 - d / r * 0.5));
        }
    }

    static void linea(Vec3 o, Vec3 f, float largo) {
        Destrozo.linea(o, f, largo, 2.6, 0.95F);
        for (int i = 0; i < largo * 2.4F; i++) {
            double d = R.nextDouble() * largo, l = R.nextGaussian() * 0.8;
            poner(o.x + f.x * d - f.z * l, o.y, o.z + f.z * d + f.x * l, (float) d * 0.35F, 0.95F);
        }
    }

    private static double antes = -1;

    static void dibujar(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || mc.level == null) {
            return;
        }
        double ahora = mc.level.getGameTime() + (double) e.getPartialTick();
        float dt = antes < 0 ? 0 : (float) Mth.clamp(ahora - antes, 0, 3);
        antes = ahora;
        PoseStack ps = e.getPoseStack();
        Vec3 cam = e.getCamera().getPosition();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        if (!VIVOS.isEmpty()) {
            VIVOS.removeIf(u -> {
                if (u.espera > 0) {
                    u.espera -= dt;
                    return false;
                }
                u.edad += dt;
                if (u.losa) {
                    return u.edad > u.dura;
                }
                u.vy -= 0.045 * dt;
                u.x += u.vx * dt;
                u.y += u.vy * dt;
                u.z += u.vz * dt;
                u.gx += u.vgx * dt;
                u.gy += u.vgy * dt;
                if (u.enSuLugar) {
                    return u.y <= u.piso - 0.5 && u.vy < 0;
                }
                if (u.y < u.piso + u.tam * 0.5 && u.vy < 0) {
                    u.y = u.piso + u.tam * 0.5;
                    u.vy *= -0.35;
                    u.vx *= 0.6;
                    u.vz *= 0.6;
                    u.vgx *= 0.4F;
                    u.vgy *= 0.4F;
                }
                return u.edad > 44;
            });
            for (Uno u : VIVOS) {
                if (u.espera > 0) {
                    continue;
                }
                if (u.losa) {
                    // sale de un tirón, se pasa tantito y se queda; al final se hunde despacio
                    float k = Math.min(1, u.edad / 5), sube = 1 + 1.7F * (float) Math.pow(k - 1, 3) + 0.7F * (k - 1) * (k - 1), baja = Mth.clamp((u.dura - u.edad) / 26, 0, 1);
                    float g = sube * baja * baja * (3 - 2 * baja);
                    ps.pushPose();
                    ps.translate(u.x - cam.x, u.piso - 0.5 * u.tam - 0.05 + 0.42 * u.tam * g - cam.y, u.z - cam.z);
                    ps.mulPose(Axis.YP.rotationDegrees(u.hacia));
                    ps.mulPose(Axis.XP.rotationDegrees(u.ladeo * g));
                    ps.mulPose(Axis.YP.rotationDegrees(u.gy));
                    ps.scale(u.tam, u.tam * 0.8F, u.tam);
                    ps.translate(-0.5, -0.5, -0.5);
                    mc.getBlockRenderer().renderSingleBlock(u.b, ps, buf, luz(u.x, u.piso + 0.2, u.z), OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.solid());
                    ps.popPose();
                    continue;
                }
                float q = u.enSuLugar ? u.tam : u.tam * Mth.clamp((44 - u.edad) / 10, 0, 1);
                ps.pushPose();
                ps.translate(u.x - cam.x, u.y - cam.y, u.z - cam.z);
                ps.mulPose(Axis.XP.rotationDegrees(u.gx));
                ps.mulPose(Axis.YP.rotationDegrees(u.gy));
                ps.scale(q, q, q);
                ps.translate(-0.5, -0.5, -0.5);
                int luz = luz(u.x, Math.max(u.y, u.piso) + 0.2, u.z);
                mc.getBlockRenderer().renderSingleBlock(u.b, ps, buf, luz, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.solid());
                ps.popPose();
            }
            buf.endBatch();
        }
        for (var x : mc.level.entitiesForRendering()) {
            if (x instanceof Campanero j && Trucos.muerte(j, e.getPartialTick()) >= 140) {
                esquirlas(j, e.getPartialTick(), ps, cam, buf);
            }
        }
    }

    // ------------------------------------------------------------------ las esquirlas de su campana

    private static float[] fisica;
    private static int cuadros, piezas;
    private static Matrix4f[] m;

    private static void leer() {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Minecraft.getInstance().getResourceManager()
                .open(new ResourceLocation(CampaneroMod.MODID, "mallas/esquirlas.fisica"))))) {
            cuadros = in.readUnsignedShort();
            piezas = in.readUnsignedShort();
            fisica = new float[cuadros * piezas * 7];
            for (int i = 0; i < fisica.length; i++) {
                fisica[i] = in.readFloat();
            }
            m = new Matrix4f[piezas];
            for (int i = 0; i < piezas; i++) {
                m[i] = new Matrix4f();
            }
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** Explotan y caen de verdad; luego el tiempo se arrepiente: se levantan despacio, giran hacia el cielo y se vuelven polvo de oro. */
    private static void esquirlas(Campanero j, float pt, PoseStack ps, Vec3 cam, MultiBufferSource buf) {
        if (fisica == null) {
            leer();
        }
        float t = (Trucos.muerte(j, pt) - 140) / 20F;                                 // segundos desde que revienta
        float lenta = t < 0.10F ? t : t < 1.0F ? 0.10F + (t - 0.10F) * 0.28F : 0.352F + (t - 1.0F) * 1.05F;   // un instante casi detenido
        float q = Math.min(cuadros - 1.001F, lenta * 30);
        int a = (int) q;
        float k = q - a, sube = Mth.clamp((t - 2.9F) / 2.6F, 0, 1);
        sube = sube * sube * (3 - 2 * sube);
        Vec3 p = j.getPosition(pt).subtract(cam);
        ps.pushPose();
        ps.translate(p.x, p.y, p.z);
        Malla.Luces l = SucesoRenderer.luces(ps, LevelRenderer.getLightColor(j.level(), j.blockPosition().above(2)));
        Matrix4f base = new Matrix4f(ps.last().pose()).rotateY((float) Math.toRadians(180F - j.yBodyRot)).scale(-ModClient.ESCALA, -ModClient.ESCALA, ModClient.ESCALA).translate(0, -1.5F, 0);
        Quaternionf qa = new Quaternionf(), qb = new Quaternionf();
        for (int i = 0; i < piezas; i++) {
            int o = (a * piezas + i) * 7, n = o + piezas * 7;
            float x = Mth.lerp(k, fisica[o], fisica[n]), y = Mth.lerp(k, fisica[o + 1], fisica[n + 1]), z = Mth.lerp(k, fisica[o + 2], fisica[n + 2]);
            qa.set(fisica[o + 3], fisica[o + 4], fisica[o + 5], fisica[o + 6]);
            qb.set(fisica[n + 3], fisica[n + 4], fisica[n + 5], fisica[n + 6]);
            qa.slerp(qb, k);
            float s = Mth.clamp(sube * 1.5F - (i % 7) * 0.07F, 0, 1), g = s * (1.6F + (i % 5) * 0.3F), c = Mth.cos(g), w = Mth.sin(g), ce = 1 - 0.45F * s;
            m[i].set(base).translate((x * c - z * w) * ce, y - s * s * (4.2F + (i % 6) * 0.7F), (x * w + z * c) * ce).rotate(qa).rotateY(g * 2).scale(1 - 0.3F * s).translate(0, -1.5F, 0);
        }
        l.fuego = 1.4F + 2.5F * Math.max(0, 1 - t) + 1.5F * sube;
        l.deshecho = Mth.clamp((t - 4.1F) / 1.5F, 0, 1);
        if (l.deshecho < 0.98F) {
            Malla.de("esquirlas").dibujar(m, l, buf);
            if (sube > 0.02F && R.nextFloat() < 0.8F) {
                int i = R.nextInt(piezas);
                org.joml.Vector3f v = new org.joml.Vector3f();
                new Matrix4f(ps.last().pose()).invert().mul(m[i]).transformPosition(v.set(0, 1.5F, 0));
                Chispas.soltar(j.getPosition(pt).add(v.x, v.y, v.z), 2, 0.12, 0.02, 0.05, -0.003F, 40, 0.13F, 0xFFD890);
            }
        }
        ps.popPose();
    }
}
