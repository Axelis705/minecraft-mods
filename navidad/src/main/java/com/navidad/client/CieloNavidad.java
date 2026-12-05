package com.navidad.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.navidad.Ciclo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import org.joml.Matrix4f;
import java.util.ArrayList;
import java.util.List;

/**
 * El cielo de Navidad: la <b>aurora boreal</b> (cortinas de luz verde, azul y violeta que ondulan, con rayitas que suben y bajan), la
 * <b>estrella de Navidad</b> y <b>estrellas fugaces</b>. En Nochebuena se ve con toda su fuerza; en los biomas fríos, de noche, una aurora
 * suave. Se dibuja justo después del cielo (las montañas y las casas la tapan), sumando luz.
 */
public final class CieloNavidad {
    private static final ResourceLocation ESTRELLA = new ResourceLocation("axelis_core", "textures/fx/destello.png");
    private static final ResourceLocation LUZ = new ResourceLocation("axelis_core", "textures/fx/luz.png");
    private static final float R = 100F;

    /** Qué tan fuerte se ve ahora (0..1), suavizado. Público para la prueba con fotos. */
    public static float aurora, estrella;
    /** Para la prueba: forzar la aurora (−1 = como en el juego). */
    public static float forzar = -1;
    /** Cuántos cuadros dibujó (para la prueba). */
    public static int cuadrosDibujados;

    private static final List<float[]> FUGACES = new ArrayList<>();
    private static int siguienteFugaz = 200;

    private CieloNavidad() {
    }

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener(CieloNavidad::tick);
        MinecraftForge.EVENT_BUS.addListener(CieloNavidad::dibujar);
    }

    // ------------------------------------------------------------------ cuánto se ve

    private static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        float quiereA = 0, quiereE = 0;
        if (mc.level.dimension() == Level.OVERWORLD) {
            long h = mc.level.getDayTime() % 24000L;
            float noche = Mth.clamp((h - 12300) / 1200F, 0, 1) * Mth.clamp((23600 - h) / 1200F, 0, 1);
            float lluvia = 1 - mc.level.getRainLevel(1F) * 0.75F;
            boolean nb = Ciclo.cliente.nochebuena();
            BlockPos pos = mc.player.blockPosition();
            boolean frio = mc.level.getBiome(pos).value().coldEnoughToSnow(pos);
            quiereA = noche * lluvia * (nb ? 1F : frio ? 0.45F : 0F);
            quiereE = nb ? noche * lluvia : 0;
        }
        if (forzar >= 0) {
            quiereA = forzar;
            quiereE = forzar;
        }
        aurora += (quiereA - aurora) * 0.02F;
        estrella += (quiereE - estrella) * 0.03F;
        if (Math.abs(quiereA - aurora) < 0.002F) {
            aurora = quiereA;
        }
        // estrellas fugaces en Nochebuena
        for (int i = FUGACES.size() - 1; i >= 0; i--) {
            float[] f = FUGACES.get(i);
            f[5] += 1;
            if (f[5] > f[6]) {
                FUGACES.remove(i);
            }
        }
        if (estrella > 0.3F && --siguienteFugaz <= 0) {
            siguienteFugaz = 140 + mc.level.random.nextInt(260);
            float az = mc.level.random.nextFloat() * Mth.TWO_PI, el = 0.55F + mc.level.random.nextFloat() * 0.5F;
            float dir = mc.level.random.nextBoolean() ? 1 : -1;
            // {azimut, elevación, dirección, largo, velocidad, edad, vida}
            FUGACES.add(new float[]{az, el, dir, 0.18F + mc.level.random.nextFloat() * 0.12F, 0.022F + mc.level.random.nextFloat() * 0.012F, 0,
                    22 + mc.level.random.nextInt(10)});
        }
    }

    // ------------------------------------------------------------------ dibujo

    private static void dibujar(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || aurora <= 0.003F && estrella <= 0.003F && FUGACES.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        float t = (mc.level.getGameTime() + e.getPartialTick()) / 20F;
        Matrix4f m = e.getPoseStack().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        cuadrosDibujados = 0;
        if (aurora > 0.003F) {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferBuilder b = Tesselator.getInstance().getBuilder();
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            // tres cortinas: verde-azul al norte, verde-violeta al este y una lejana al oeste
            cortina(b, m, t, 0, Mth.PI, 2.2F, 0.30F, 0.42F, new float[]{0.25F, 1F, 0.55F}, new float[]{0.35F, 0.55F, 1F}, aurora);
            cortina(b, m, t, 1, Mth.PI * 0.62F, 1.5F, 0.40F, 0.36F, new float[]{0.3F, 1F, 0.6F}, new float[]{0.75F, 0.3F, 1F}, aurora * 0.85F);
            cortina(b, m, t, 2, Mth.PI * 1.45F, 1.3F, 0.24F, 0.30F, new float[]{0.2F, 0.85F, 1F}, new float[]{1F, 0.35F, 0.7F}, aurora * 0.6F);
            BufferUploader.drawWithShader(b.end());
        }
        if (estrella > 0.003F) {
            estrellaNavidad(m, t);
        }
        if (!FUGACES.isEmpty()) {
            fugaces(m, e.getPartialTick());
        }
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    /** Un punto del cielo (azimut y elevación en radianes) a la distancia del cielo. */
    private static float[] punto(float az, float el) {
        float c = Mth.cos(el);
        return new float[]{R * c * Mth.sin(az), R * Mth.sin(el), R * c * Mth.cos(az)};
    }

    private static void v(BufferBuilder b, Matrix4f m, float[] p, float r, float g, float bl, float a) {
        b.vertex(m, p[0], p[1], p[2]).color(r, g, bl, Mth.clamp(a, 0, 1)).endVertex();
    }

    /**
     * Una cortina de aurora: una banda que da vuelta por el cielo y ondula. Abajo una orilla brillante (verde) que se va apagando hacia
     * arriba (al color de arriba), con rayitas verticales que laten.
     */
    private static void cortina(BufferBuilder b, Matrix4f m, float t, int k, float centro, float ancho, float base, float alto, float[] abajo,
            float[] arriba, float fuerza) {
        int n = 120;
        float[][] col = new float[n + 1][];
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n;
            float az = centro + (u - 0.5F) * ancho + 0.12F * Mth.sin(u * 6.5F + t * 0.23F + k * 1.7F) + 0.05F * Mth.sin(u * 15F - t * 0.41F + k);
            float el = base + 0.035F * Mth.sin(u * 4.5F + t * 0.31F + k * 2.3F) + 0.015F * Mth.sin(u * 11F - t * 0.7F);
            float rayas = 0.45F + 0.55F * (0.5F + 0.5F * Mth.sin(u * 61F + t * 1.3F + k * 3)) * (0.5F + 0.5F * Mth.sin(u * 27F - t * 0.8F + k));
            float orilla = (float) Math.pow(Math.max(0, Mth.sin(u * Mth.PI)), 0.7);
            float latido = 0.8F + 0.2F * Mth.sin(t * 0.5F + k * 2 + u * 3);
            float a = fuerza * 0.62F * rayas * orilla * latido;
            float h = alto * (0.8F + 0.35F * (0.5F + 0.5F * Mth.sin(u * 9F + t * 0.5F + k)));
            // {az, el, alto, alfa}
            col[i] = new float[]{az, el, h, a};
        }
        for (int i = 0; i < n; i++) {
            float[] c0 = col[i], c1 = col[i + 1];
            // flequillo de abajo (se desvanece hacia abajo, suaviza la orilla)
            float[] p0 = punto(c0[0], c0[1] - 0.025F), p1 = punto(c1[0], c1[1] - 0.025F);
            float[] q0 = punto(c0[0], c0[1]), q1 = punto(c1[0], c1[1]);
            v(b, m, p0, abajo[0], abajo[1], abajo[2], 0);
            v(b, m, p1, abajo[0], abajo[1], abajo[2], 0);
            v(b, m, q1, abajo[0], abajo[1], abajo[2], c1[3]);
            v(b, m, q0, abajo[0], abajo[1], abajo[2], c0[3]);
            // abajo → la mitad (verde brillante que pasa al color de arriba)
            float[] r0 = punto(c0[0], c0[1] + c0[2] * 0.3F), r1 = punto(c1[0], c1[1] + c1[2] * 0.3F);
            float mr = (abajo[0] + arriba[0]) * 0.5F, mg = (abajo[1] + arriba[1]) * 0.5F, mb = (abajo[2] + arriba[2]) * 0.5F;
            v(b, m, q0, abajo[0], abajo[1], abajo[2], c0[3]);
            v(b, m, q1, abajo[0], abajo[1], abajo[2], c1[3]);
            v(b, m, r1, mr, mg, mb, c1[3] * 0.6F);
            v(b, m, r0, mr, mg, mb, c0[3] * 0.6F);
            // la mitad → arriba (se apaga)
            float[] s0 = punto(c0[0], c0[1] + c0[2]), s1 = punto(c1[0], c1[1] + c1[2]);
            v(b, m, r0, mr, mg, mb, c0[3] * 0.6F);
            v(b, m, r1, mr, mg, mb, c1[3] * 0.6F);
            v(b, m, s1, arriba[0], arriba[1], arriba[2], 0);
            v(b, m, s0, arriba[0], arriba[1], arriba[2], 0);
            cuadrosDibujados += 3;
        }
    }

    /** La estrella de Navidad: un destello de cuatro puntas dorado al sureste, con un halo que late. */
    private static void estrellaNavidad(Matrix4f m, float t) {
        float az = Mth.PI * 0.25F, el = 0.62F;
        float[] c = punto(az, el);
        // dos vectores para el cuadro, perpendiculares a la dirección (a la cámara)
        float cx = c[0] / R, cy = c[1] / R, cz = c[2] / R;
        float ux = Mth.cos(az), uz = -Mth.sin(az);
        // arriba = dirección × derecha
        float vx = cy * uz, vy = cz * ux - cx * uz, vz = -cy * ux;
        float lat = 0.85F + 0.15F * Mth.sin(t * 2.1F);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        for (int capa = 0; capa < 3; capa++) {
            RenderSystem.setShaderTexture(0, capa == 0 ? LUZ : ESTRELLA);
            // halo grande, destello de cuatro puntas y otro más largo (las puntas de la estrella de Belén)
            float tam = (capa == 0 ? 26F : capa == 1 ? 20F : 34F) * lat;
            float[] col = capa == 0 ? new float[]{1F, 0.82F, 0.4F} : capa == 1 ? new float[]{1F, 0.97F, 0.85F} : new float[]{1F, 0.9F, 0.7F};
            float a = estrella * (capa == 0 ? 0.5F : capa == 1 ? 1F : 0.45F);
            BufferBuilder b = Tesselator.getInstance().getBuilder();
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            float[][] esq = {{-1, -1, 0, 1}, {1, -1, 1, 1}, {1, 1, 1, 0}, {-1, 1, 0, 0}};
            for (float[] q : esq) {
                b.vertex(m, c[0] + (ux * q[0] + vx * q[1]) * tam, c[1] + vy * q[1] * tam, c[2] + (uz * q[0] + vz * q[1]) * tam)
                        .uv(q[2], q[3]).color(col[0], col[1], col[2], a).endVertex();
            }
            BufferUploader.drawWithShader(b.end());
        }
    }

    /** Estrellas fugaces: una rayita brillante que cruza y deja cola. */
    private static void fugaces(Matrix4f m, float pt) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (float[] f : FUGACES) {
            float edad = f[5] + pt, vida = f[6];
            float a = Mth.clamp(Math.min(edad / 4F, (vida - edad) / 6F), 0, 1) * Math.max(estrella, 0.3F);
            float az = f[0] + f[2] * f[4] * edad, el = f[1] - f[4] * 0.45F * edad;
            float az2 = az - f[2] * f[3], el2 = el + f[3] * 0.45F;
            float[] p = punto(az, el), q = punto(az2, el2);
            float w = 0.35F;
            v(b, m, new float[]{p[0], p[1] - w, p[2]}, 1, 1, 1, a);
            v(b, m, new float[]{p[0], p[1] + w, p[2]}, 1, 1, 1, a);
            v(b, m, new float[]{q[0], q[1] + w * 0.2F, q[2]}, 0.6F, 0.8F, 1, 0);
            v(b, m, new float[]{q[0], q[1] - w * 0.2F, q[2]}, 0.6F, 0.8F, 1, 0);
        }
        BufferUploader.drawWithShader(b.end());
    }
}
